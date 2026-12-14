package com.triagehub.controller;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.IncidentDTO;
import com.triagehub.dto.IncidentDetailDTO;
import com.triagehub.dto.ReviewResultDTO;
import com.triagehub.dto.SimilarIncidentDTO;
import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.Incident;
import com.triagehub.model.ReviewerFeedback;
import com.triagehub.model.TriageSuggestion;
import com.triagehub.repository.IncidentRepository;
import com.triagehub.repository.ReviewerFeedbackRepository;
import com.triagehub.repository.TriageSuggestionRepository;
import com.triagehub.service.SimilarityService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/incidents")
@RequiredArgsConstructor
@Tag(name = "Incidents", description = "Endpoints for fetching and inspecting incidents")
public class IncidentController {

    private final IncidentRepository incidentRepository;
    private final TriageSuggestionRepository suggestionRepository;
    private final ReviewerFeedbackRepository feedbackRepository;
    private final SimilarityService similarityService;

    @Operation(summary = "Fetch paginated incident list with optional filters and keyword search")
    @GetMapping
    public ResponseEntity<Page<IncidentDTO>> getIncidents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String group,
            @RequestParam(required = false) String search) {

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "sysUpdatedAt"));
        Page<Incident> incidents = incidentRepository.findWithFilters(priority, state, group, search, pageRequest);

        Page<IncidentDTO> dtos = incidents.map(this::toIncidentDTO);
        return ResponseEntity.ok(dtos);
    }

    @Operation(summary = "Fetch incident detail with triage suggestions and top 3 similar past incidents")
    @GetMapping("/{id}")
    public ResponseEntity<IncidentDetailDTO> getIncidentById(@PathVariable String id) {
        Incident incident = incidentRepository.findById(id).orElse(null);
        if (incident == null) {
            return ResponseEntity.notFound().build();
        }

        List<TriageSuggestion> suggestions = suggestionRepository.findByIncidentIdOrderByCreatedAtDesc(id);
        List<TriageSuggestionDTO> suggestionDTOs = suggestions.stream()
                .map(s -> TriageSuggestionDTO.builder()
                        .id(s.getId())
                        .incidentId(id)
                        .suggestedCategory(s.getSuggestedCategory())
                        .suggestedPriority(s.getSuggestedPriority())
                        .suggestedAssignmentGroup(s.getSuggestedAssignmentGroup())
                        .confidenceScore(s.getConfidenceScore())
                        .source(s.getSource())
                        .reasoning(s.getReasoning())
                        .createdAt(s.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<SimilarIncidentDTO> similar = similarityService.findTop3Similar(incident);

        ReviewResultDTO feedbackDto = feedbackRepository.findTopByIncidentIdOrderByReviewedAtDesc(id)
                .map(this::toReviewResultDTO)
                .orElse(null);

        IncidentDetailDTO detail = IncidentDetailDTO.builder()
                .incident(toIncidentDTO(incident))
                .suggestions(suggestionDTOs)
                .similarIncidents(similar)
                .latestFeedback(feedbackDto)
                .build();

        return ResponseEntity.ok(detail);
    }

    private IncidentDTO toIncidentDTO(Incident incident) {
        List<TriageSuggestion> suggestions = suggestionRepository.findByIncidentIdOrderByCreatedAtDesc(incident.getId());
        boolean hasSuggestion = !suggestions.isEmpty();
        Double highestConf = suggestions.stream()
                .map(s -> s.getConfidenceScore().doubleValue())
                .max(Double::compareTo)
                .orElse(null);

        ReviewerFeedback feedback = feedbackRepository.findTopByIncidentIdOrderByReviewedAtDesc(incident.getId()).orElse(null);
        String triageStatus = feedback != null ? feedback.getStatus() : (hasSuggestion ? "PENDING_REVIEW" : "UNTRIAGED");

        return IncidentDTO.builder()
                .id(incident.getId())
                .number(incident.getNumber())
                .shortDescription(incident.getShortDescription())
                .description(incident.getDescription())
                .priority(incident.getPriority())
                .category(incident.getCategory())
                .assignmentGroup(incident.getAssignmentGroup())
                .state(incident.getState())
                .sysCreatedAt(incident.getSysCreatedAt())
                .sysUpdatedAt(incident.getSysUpdatedAt())
                .syncedAt(incident.getSyncedAt())
                .hasSuggestion(hasSuggestion)
                .triageStatus(triageStatus)
                .highestConfidence(highestConf)
                .build();
    }

    private ReviewResultDTO toReviewResultDTO(ReviewerFeedback fb) {
        return ReviewResultDTO.builder()
                .feedbackId(fb.getId())
                .incidentId(fb.getIncident().getId())
                .suggestionId(fb.getSuggestion() != null ? fb.getSuggestion().getId() : null)
                .status(fb.getStatus())
                .rejectionReason(fb.getRejectionReason())
                .finalCategory(fb.getFinalCategory())
                .finalPriority(fb.getFinalPriority())
                .finalAssignmentGroup(fb.getFinalAssignmentGroup())
                .reviewedBy(fb.getReviewedBy())
                .reviewedAt(fb.getReviewedAt())
                .writeBackStatus("SUCCESS")
                .build();
    }
}
