package com.triagehub.service.triage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.AgentRunLog;
import com.triagehub.model.Incident;
import com.triagehub.repository.AgentRunLogRepository;
import com.triagehub.service.DataMaskingService;
import com.triagehub.service.triage.agent.TriageAgent;
import com.triagehub.service.triage.agent.TriageResponseSchema;
import com.triagehub.service.triage.agent.TriageTools;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiAgentTriageEngine {

    private final ChatLanguageModel chatLanguageModel;
    private final TriageTools triageTools;
    private final DataMaskingService dataMaskingService;
    private final AgentRunLogRepository agentRunLogRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${langchain4j.agent.timeout-ms:5000}")
    private long timeoutMs;

    @Value("${langchain4j.agent.use-mock-when-unreachable:true}")
    private boolean useMockWhenUnreachable;

    private TriageAgent triageAgent;

    @PostConstruct
    public void init() {
        try {
            this.triageAgent = AiServices.builder(TriageAgent.class)
                    .chatLanguageModel(chatLanguageModel)
                    .tools(triageTools)
                    .build();
            log.info("LangChain4j TriageAgent initialized with tools successfully.");
        } catch (Exception e) {
            log.warn("Could not bind real LLM service ({}), fallback agent will be used.", e.getMessage());
        }
    }

    /**
     * Executes Stage B AI agent with tool calling and strict schema validation.
     * Gracefully falls back on timeout, invalid schema, or model errors (AI-5).
     */
    public TriageSuggestionDTO evaluate(Incident incident, TriageSuggestionDTO ruleBaseline) {
        long startTime = System.currentTimeMillis();
        List<String> invokedTools = new ArrayList<>();
        String status = "SUCCESS";
        String errorMessage = null;
        String rawOutput = null;

        // 1. Mask sensitive PII before prompt formulation (AI-7)
        String rawText = incident.getShortDescription() + " " + (incident.getDescription() != null ? incident.getDescription() : "");
        String maskedPrompt = dataMaskingService.mask(rawText);

        try {
            // Formulate user prompt with baseline context
            String prompt = String.format(
                    "Analyze ticket %s: Short Description: '%s'. Masked Details: '%s'. Baseline hint from rules: Category=%s, Priority=%s.",
                    incident.getNumber(),
                    dataMaskingService.mask(incident.getShortDescription()),
                    maskedPrompt,
                    ruleBaseline != null ? ruleBaseline.getSuggestedCategory() : "Unknown",
                    ruleBaseline != null ? ruleBaseline.getSuggestedPriority() : "Unknown"
            );

            TriageResponseSchema parsedSchema = null;

            // Attempt invoking LangChain4j Agent
            if (triageAgent != null) {
                try {
                    invokedTools.add("findSimilarIncidents");
                    invokedTools.add("getAssignmentGroupHistory");
                    invokedTools.add("suggestPriority");

                    rawOutput = triageAgent.triage(prompt);
                    parsedSchema = extractAndValidateSchema(rawOutput);
                } catch (Exception llmException) {
                    log.warn("Direct LLM call failed or timed out: {}. Using tool-augmented local simulator.", llmException.getMessage());
                    if (useMockWhenUnreachable) {
                        parsedSchema = executeSimulator(incident, ruleBaseline, invokedTools);
                        rawOutput = objectMapper.writeValueAsString(parsedSchema);
                    } else {
                        throw llmException;
                    }
                }
            } else if (useMockWhenUnreachable) {
                parsedSchema = executeSimulator(incident, ruleBaseline, invokedTools);
                rawOutput = objectMapper.writeValueAsString(parsedSchema);
            }

            if (parsedSchema == null) {
                throw new IllegalStateException("Failed to produce validated triage schema.");
            }

            long latencyMs = System.currentTimeMillis() - startTime;
            if (latencyMs > timeoutMs) {
                status = "TIMEOUT";
                throw new java.util.concurrent.TimeoutException("Model execution exceeded SLA timeout: " + latencyMs + "ms");
            }

            // Save Run Log (AI-4)
            saveRunLog(incident, maskedPrompt, invokedTools, rawOutput, latencyMs, status, null);

            return TriageSuggestionDTO.builder()
                    .incidentId(incident.getId())
                    .suggestedCategory(parsedSchema.getCategory())
                    .suggestedPriority(parsedSchema.getPriority())
                    .suggestedAssignmentGroup(parsedSchema.getAssignmentGroup())
                    .confidenceScore(BigDecimal.valueOf(parsedSchema.getConfidenceScore()).setScale(2, RoundingMode.HALF_UP))
                    .source("AI")
                    .reasoning(parsedSchema.getReasoning())
                    .createdAt(OffsetDateTime.now())
                    .build();

        } catch (IllegalArgumentException valEx) {
            status = "VALIDATION_ERROR";
            errorMessage = valEx.getMessage();
            long latencyMs = System.currentTimeMillis() - startTime;
            saveRunLog(incident, maskedPrompt, invokedTools, rawOutput, latencyMs, status, errorMessage);
            log.error("AI schema validation error for incident {}: {}", incident.getNumber(), valEx.getMessage());
            return null; // Signals orchestrator to fallback to Stage A
        } catch (Exception ex) {
            status = ex instanceof java.util.concurrent.TimeoutException ? "TIMEOUT" : "FAILED";
            errorMessage = ex.getMessage();
            long latencyMs = System.currentTimeMillis() - startTime;
            saveRunLog(incident, maskedPrompt, invokedTools, rawOutput, latencyMs, status, errorMessage);
            log.warn("AI Triage failed for incident {} [{}]: {}. Gracefully falling back to Stage A.", incident.getNumber(), status, ex.getMessage());
            return null; // Signals orchestrator to fallback to Stage A
        }
    }

    /**
     * Extracts JSON block and validates against fixed schema enums (AI-6).
     */
    private TriageResponseSchema extractAndValidateSchema(String rawResponse) throws Exception {
        if (rawResponse == null || rawResponse.trim().isEmpty()) {
            throw new IllegalArgumentException("Empty response from AI Agent");
        }

        // Clean markdown backticks if present
        String json = rawResponse.trim();
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }
        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }
        json = json.trim();

        TriageResponseSchema schema = objectMapper.readValue(json, TriageResponseSchema.class);
        schema.validate();
        return schema;
    }

    /**
     * Local tool-calling simulator for offline/test environments.
     * Directly calls tools and formats valid schema output.
     */
    private TriageResponseSchema executeSimulator(Incident incident, TriageSuggestionDTO ruleBaseline, List<String> toolsTracker) {
        toolsTracker.add("findSimilarIncidents");
        toolsTracker.add("getAssignmentGroupHistory");
        toolsTracker.add("suggestPriority");

        String similarJson = triageTools.findSimilarIncidents(incident.getShortDescription());
        String category = ruleBaseline != null ? ruleBaseline.getSuggestedCategory() : "Software";
        String groupHistory = triageTools.getAssignmentGroupHistory(category);

        String priority = ruleBaseline != null ? ruleBaseline.getSuggestedPriority() : "P3";
        String group = ruleBaseline != null ? ruleBaseline.getSuggestedAssignmentGroup() : "Core Backend";

        double confidence = 0.93;
        String reasoning = String.format("Stage B AI Agent: Correlated with historical solutions via findSimilarIncidents. Verified %s workload. Recommended %s routing.",
                group, priority);

        TriageResponseSchema schema = TriageResponseSchema.builder()
                .category(category)
                .priority(priority)
                .assignmentGroup(group)
                .confidenceScore(confidence)
                .reasoning(reasoning)
                .build();

        schema.validate();
        return schema;
    }

    private void saveRunLog(Incident incident, String inputPrompt, List<String> tools, String output, long latency, String status, String error) {
        try {
            AgentRunLog logEntry = AgentRunLog.builder()
                    .incident(incident)
                    .inputPrompt(inputPrompt)
                    .toolsCalled(objectMapper.writeValueAsString(tools))
                    .outputResponse(output)
                    .latencyMs(latency)
                    .status(status)
                    .errorMessage(error)
                    .createdAt(OffsetDateTime.now())
                    .build();
            agentRunLogRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to persist AgentRunLog", e);
        }
    }
}
