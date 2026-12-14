package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.triagehub.controller.TriageReviewController;
import com.triagehub.dto.ReviewDecisionRequest;
import com.triagehub.dto.ReviewResultDTO;
import com.triagehub.model.Incident;
import com.triagehub.model.ReviewerFeedback;
import com.triagehub.model.TriageSuggestion;
import com.triagehub.repository.IncidentRepository;
import com.triagehub.repository.ReviewerFeedbackRepository;
import com.triagehub.repository.TriageSuggestionRepository;

@ExtendWith(MockitoExtension.class)
class ReviewWorkflowTest {

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private TriageSuggestionRepository suggestionRepository;

    @Mock
    private ReviewerFeedbackRepository feedbackRepository;

    @Mock
    private ServiceNowClient serviceNowClient;

    private TriageReviewController reviewController;

    @BeforeEach
    void setUp() {
        reviewController = new TriageReviewController(
                incidentRepository, suggestionRepository, feedbackRepository, serviceNowClient);
    }

    @Test
    void shouldBlockRejectionWhenReasonIsMissing() {
        ReviewDecisionRequest request = ReviewDecisionRequest.builder()
                .incidentId("inc_1")
                .status("REJECTED")
                .rejectionReason("") // Blank!
                .finalCategory("Network")
                .finalPriority("P2")
                .finalAssignmentGroup("Network Operations")
                .reviewedBy("reviewer@company.com")
                .build();

        ResponseEntity<?> response = reviewController.submitReview(request, null);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().toString().contains("mandatory"));
        verifyNoInteractions(feedbackRepository);
        verifyNoInteractions(serviceNowClient);
    }

    @Test
    void shouldApproveSuggestionAndPostWorkNoteToServiceNow() {
        Incident incident = Incident.builder()
                .id("inc_1")
                .number("INC001001")
                .state("New")
                .build();

        TriageSuggestion suggestion = TriageSuggestion.builder()
                .id(10L)
                .incident(incident)
                .suggestedCategory("Database")
                .suggestedPriority("P1")
                .suggestedAssignmentGroup("DBA Support")
                .confidenceScore(BigDecimal.valueOf(0.92))
                .source("AI")
                .reasoning("High connection pool saturation")
                .build();

        when(incidentRepository.findById("inc_1")).thenReturn(Optional.of(incident));
        when(suggestionRepository.findById(10L)).thenReturn(Optional.of(suggestion));
        when(feedbackRepository.save(any(ReviewerFeedback.class))).thenAnswer(i -> {
            ReviewerFeedback fb = i.getArgument(0);
            fb.setId(101L);
            return fb;
        });
        when(serviceNowClient.postWorkNote(eq("inc_1"), anyString())).thenReturn(true);

        ReviewDecisionRequest request = ReviewDecisionRequest.builder()
                .incidentId("inc_1")
                .suggestionId(10L)
                .status("APPROVED")
                .finalCategory("Database")
                .finalPriority("P1")
                .finalAssignmentGroup("DBA Support")
                .reviewedBy("lead.reviewer@company.com")
                .build();

        ResponseEntity<?> response = reviewController.submitReview(request, null);

        assertEquals(200, response.getStatusCode().value());
        ReviewResultDTO result = (ReviewResultDTO) response.getBody();
        assertNotNull(result);
        assertEquals("APPROVED", result.getStatus());
        assertEquals("SUCCESS", result.getWriteBackStatus());

        // Verify Work note was dispatched to ServiceNow (FR-11)
        ArgumentCaptor<String> noteCaptor = ArgumentCaptor.forClass(String.class);
        verify(serviceNowClient, times(1)).postWorkNote(eq("inc_1"), noteCaptor.capture());
        assertTrue(noteCaptor.getValue().contains("[Auto-Triage Hub]"));
        assertTrue(noteCaptor.getValue().contains("lead.reviewer@company.com"));

        // Verify incident state updated
        assertEquals("In Progress", incident.getState());
    }
}
