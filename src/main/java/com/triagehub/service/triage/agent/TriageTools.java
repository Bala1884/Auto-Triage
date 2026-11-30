package com.triagehub.service.triage.agent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triagehub.dto.SimilarIncidentDTO;
import com.triagehub.service.SimilarityService;

import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TriageTools {

    private final SimilarityService similarityService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Tool 1: findSimilarIncidents
     */
    @Tool("Find top similar historical incidents based on ticket description and keywords")
    public String findSimilarIncidents(String query) {
        log.info("AI Tool invoked: findSimilarIncidents with query: '{}'", query);
        List<SimilarIncidentDTO> similar = similarityService.findSimilarByQuery(query);
        try {
            return objectMapper.writeValueAsString(similar);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize similar incidents", e);
            return "[]";
        }
    }

    /**
     * Tool 2: getAssignmentGroupHistory
     */
    @Tool("Get historical assignment group resolution statistics and recommended team for a given category")
    public String getAssignmentGroupHistory(String category) {
        log.info("AI Tool invoked: getAssignmentGroupHistory for category: '{}'", category);
        if (category == null) {
            category = "Software";
        }
        String cat = category.trim().toLowerCase(Locale.ROOT);

        Map<String, Object> history = switch (cat) {
            case "database" -> Map.of(
                    "category", "Database",
                    "primaryGroup", "DBA Support",
                    "resolutionRate", "94%",
                    "recentIncidentsHandled", 42
            );
            case "network" -> Map.of(
                    "category", "Network",
                    "primaryGroup", "Network Operations",
                    "resolutionRate", "91%",
                    "recentIncidentsHandled", 36
            );
            case "hardware" -> Map.of(
                    "category", "Hardware",
                    "primaryGroup", "Hardware Infrastructure",
                    "resolutionRate", "89%",
                    "recentIncidentsHandled", 20
            );
            default -> Map.of(
                    "category", "Software",
                    "primaryGroup", "Core Backend",
                    "secondaryGroup", "Frontend Engineering",
                    "resolutionRate", "88%",
                    "recentIncidentsHandled", 54
            );
        };

        try {
            return objectMapper.writeValueAsString(history);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    /**
     * Tool 3: suggestPriority
     */
    @Tool("Suggest ITIL priority (P1, P2, P3, P4) based on business impact and urgency levels (High, Medium, Low)")
    public String suggestPriority(String impact, String urgency) {
        log.info("AI Tool invoked: suggestPriority with impact: '{}', urgency: '{}'", impact, urgency);
        String imp = impact != null ? impact.toLowerCase(Locale.ROOT) : "medium";
        String urg = urgency != null ? urgency.toLowerCase(Locale.ROOT) : "medium";

        String priority = "P3";
        if (imp.contains("high") && urg.contains("high")) {
            priority = "P1";
        } else if (imp.contains("high") || urg.contains("high")) {
            priority = "P2";
        } else if (imp.contains("low") && urg.contains("low")) {
            priority = "P4";
        }

        return String.format("{\"recommendedPriority\": \"%s\", \"impact\": \"%s\", \"urgency\": \"%s\"}", priority, impact, urgency);
    }
}
