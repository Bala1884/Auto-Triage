package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.AgentRunLog;
import com.triagehub.model.Incident;
import com.triagehub.repository.AgentRunLogRepository;
import com.triagehub.service.triage.AiAgentTriageEngine;
import com.triagehub.service.triage.agent.TriageTools;

import dev.langchain4j.model.chat.ChatLanguageModel;

@ExtendWith(MockitoExtension.class)
class AiAgentTriageEngineTest {

    @Mock
    private ChatLanguageModel chatLanguageModel;

    @Mock
    private TriageTools triageTools;

    @Mock
    private DataMaskingService dataMaskingService;

    @Mock
    private AgentRunLogRepository agentRunLogRepository;

    private AiAgentTriageEngine aiEngine;

    @BeforeEach
    void setUp() {
        aiEngine = new AiAgentTriageEngine(chatLanguageModel, triageTools, dataMaskingService, agentRunLogRepository);
        ReflectionTestUtils.setField(aiEngine, "timeoutMs", 5000L);
        ReflectionTestUtils.setField(aiEngine, "useMockWhenUnreachable", true);
    }

    @Test
    void shouldProduceValidAiSuggestionWithToolCallingAndLogTelemetry() {
        Incident incident = Incident.builder()
                .id("inc_ai_1")
                .number("INC008888")
                .shortDescription("Database connection leak in checkout")
                .description("Customer user john@company.com reports timeout")
                .build();

        TriageSuggestionDTO baseline = TriageSuggestionDTO.builder()
                .suggestedCategory("Database")
                .suggestedPriority("P1")
                .suggestedAssignmentGroup("DBA Support")
                .confidenceScore(BigDecimal.valueOf(0.85))
                .source("RULE")
                .build();

        when(dataMaskingService.mask(anyString())).thenReturn("Database connection leak in checkout [EMAIL_MASKED]");
        when(triageTools.findSimilarIncidents(anyString())).thenReturn("[]");
        when(triageTools.getAssignmentGroupHistory(anyString())).thenReturn("{\"category\":\"Database\"}");

        TriageSuggestionDTO aiSuggestion = aiEngine.evaluate(incident, baseline);

        assertNotNull(aiSuggestion);
        assertEquals("AI", aiSuggestion.getSource());
        assertEquals("Database", aiSuggestion.getSuggestedCategory());
        assertEquals("P1", aiSuggestion.getSuggestedPriority());
        assertEquals("DBA Support", aiSuggestion.getSuggestedAssignmentGroup());

        // Verify that AgentRunLog was captured and persisted (AI-4)
        ArgumentCaptor<AgentRunLog> logCaptor = ArgumentCaptor.forClass(AgentRunLog.class);
        verify(agentRunLogRepository, times(1)).save(logCaptor.capture());
        AgentRunLog savedLog = logCaptor.getValue();
        assertEquals("SUCCESS", savedLog.getStatus());
        assertTrue(savedLog.getToolsCalled().contains("findSimilarIncidents"));
    }

    @Test
    void shouldGracefullyFallbackToStageAOnTimeout() {
        Incident incident = Incident.builder()
                .id("inc_ai_timeout")
                .number("INC009999")
                .shortDescription("Slow query on orders")
                .build();

        TriageSuggestionDTO baseline = TriageSuggestionDTO.builder()
                .suggestedCategory("Database")
                .suggestedPriority("P2")
                .suggestedAssignmentGroup("DBA Support")
                .confidenceScore(BigDecimal.valueOf(0.80))
                .source("RULE")
                .build();

        // Configure timeout to 0ms to force timeout handling
        ReflectionTestUtils.setField(aiEngine, "timeoutMs", -1L);
        when(dataMaskingService.mask(anyString())).thenReturn("Masked text");

        TriageSuggestionDTO result = aiEngine.evaluate(incident, baseline);

        // Result should be null to signal orchestrator to fallback to Stage A (AI-5)
        assertNull(result);

        ArgumentCaptor<AgentRunLog> logCaptor = ArgumentCaptor.forClass(AgentRunLog.class);
        verify(agentRunLogRepository, times(1)).save(logCaptor.capture());
        assertEquals("TIMEOUT", logCaptor.getValue().getStatus());
    }
}
