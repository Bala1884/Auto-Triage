package com.triagehub.controller;

import java.time.OffsetDateTime;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.ReviewDecisionRequest;
import com.triagehub.dto.ReviewResultDTO;
import com.triagehub.model.Incident;
import com.triagehub.model.ReviewerFeedback;
import com.triagehub.model.TriageSuggestion;
import com.triagehub.repository.IncidentRepository;
import com.triagehub.repository.ReviewerFeedbackRepository;
import com.triagehub.repository.TriageSuggestionRepository;
import com.triagehub.service.ServiceNowClient;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/triage")
@RequiredArgsConstructor
@Tag(name = "Triage Review", description = "Endpoints for reviewer feedback, approvals, and ServiceNow write-back")
public class TriageReviewController {

    private final IncidentRepository incidentRepository;
    private final TriageSuggestionRepository suggestionRepository;
    private final ReviewerFeedbackRepository feedbackRepository;
    private final ServiceNowClient serviceNowClient;

    @Operation(summary = "Submit reviewer decision (Approve, Edit, Reject) with mandatory rejection validation and write-back")
    @PostMapping("/review")
    @Transactional
    public ResponseEntity<?> submitReview(
            @Valid @RequestBody ReviewDecisionRequest request,
            org.springframework.security.core.Authentication authentication) {

        // Enforce FR-10: Reason is mandatory on rejection
        if ("REJECTED".equalsIgnoreCase(request.getStatus())) {
            if (request.getRejectionReason() == null || request.getRejectionReason().trim().isEmpty()) {
                log.warn("Blocked review rejection: Rejection reason is mandatory.");
                return ResponseEntity.badRequest().body("Rejection reason is mandatory when status is REJECTED.");
            }
        }

        // Determine authenticated reviewer identity
        String reviewerIdentity = (authentication != null && authentication.isAuthenticated() && !"anonymousUser".equals(authentication.getPrincipal()))
                ? authentication.getName() + "@company.com"
                : (request.getReviewedBy() != null && !request.getReviewedBy().isBlank() ? request.getReviewedBy() : "authenticated.reviewer@company.com");

        Incident incident = incidentRepository.findById(request.getIncidentId()).orElse(null);
        if (incident == null) {
            return ResponseEntity.notFound().build();
        }

        TriageSuggestion suggestion = null;
        if (request.getSuggestionId() != null) {
            suggestion = suggestionRepository.findById(request.getSuggestionId()).orElse(null);
        }

        // Persist decision into reviewer_feedback (FR-12)
        ReviewerFeedback feedback = ReviewerFeedback.builder()
                .incident(incident)
                .suggestion(suggestion)
                .status(request.getStatus().toUpperCase())
                .rejectionReason(request.getRejectionReason())
                .finalCategory(request.getFinalCategory())
                .finalPriority(request.getFinalPriority())
                .finalAssignmentGroup(request.getFinalAssignmentGroup())
                .reviewedBy(reviewerIdentity)
                .reviewedAt(OffsetDateTime.now())
                .build();

        feedback = feedbackRepository.save(feedback);

        // Update local incident attributes with final reviewer decision
        incident.setCategory(request.getFinalCategory());
        incident.setPriority(request.getFinalPriority());
        incident.setAssignmentGroup(request.getFinalAssignmentGroup());
        if ("APPROVED".equalsIgnoreCase(request.getStatus())) {
            incident.setState("In Progress");
        }
        incidentRepository.save(incident);

        String writeBackStatus = "NOT_APPLICABLE";
        String workNote = null;

        // FR-11: An approved or edited suggestion shall be posted to the incident as a work note through the API
        if ("APPROVED".equalsIgnoreCase(request.getStatus()) || "EDITED".equalsIgnoreCase(request.getStatus())) {
            workNote = String.format(
                    "[Auto-Triage Hub] Reviewer %s (%s decision): Category=%s, Priority=%s, Group=%s. %s",
                    reviewerIdentity,
                    request.getStatus(),
                    request.getFinalCategory(),
                    request.getFinalPriority(),
                    request.getFinalAssignmentGroup(),
                    suggestion != null ? "Reasoning: " + suggestion.getReasoning() : ""
            );

            try {
                boolean success = serviceNowClient.postWorkNote(incident.getId(), workNote);
                writeBackStatus = success ? "SUCCESS" : "FAILED";
            } catch (Exception e) {
                log.error("Failed to post work note to ServiceNow for incident {}: {}", incident.getNumber(), e.getMessage());
                writeBackStatus = "FAILED";
            }
        }

        ReviewResultDTO result = ReviewResultDTO.builder()
                .feedbackId(feedback.getId())
                .incidentId(incident.getId())
                .suggestionId(suggestion != null ? suggestion.getId() : null)
                .status(feedback.getStatus())
                .rejectionReason(feedback.getRejectionReason())
                .finalCategory(feedback.getFinalCategory())
                .finalPriority(feedback.getFinalPriority())
                .finalAssignmentGroup(feedback.getFinalAssignmentGroup())
                .reviewedBy(feedback.getReviewedBy())
                .reviewedAt(feedback.getReviewedAt())
                .writeBackStatus(writeBackStatus)
                .serviceNowWorkNote(workNote)
                .build();

        return ResponseEntity.ok(result);
    }
}
