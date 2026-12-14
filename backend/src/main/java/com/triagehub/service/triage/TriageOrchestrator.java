package com.triagehub.service.triage;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.Incident;
import com.triagehub.model.TriageSuggestion;
import com.triagehub.repository.TriageSuggestionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class TriageOrchestrator {

    private final RuleBasedTriageEngine ruleEngine;
    private final AiAgentTriageEngine aiEngine;
    private final TriageSuggestionRepository suggestionRepository;

    /**
     * Orchestrates Stage A and Stage B triage pipelines for an incident.
     *
     * @param incident the target incident
     * @return list of generated suggestions (Stage A and/or Stage B)
     */
    @Transactional
    public List<TriageSuggestionDTO> triageIncident(Incident incident) {
        List<TriageSuggestionDTO> results = new ArrayList<>();

        // 1. Stage A: Rule-Based Evaluation
        TriageSuggestionDTO ruleSuggestion = ruleEngine.evaluate(incident);
        TriageSuggestion savedRuleEntity = saveSuggestion(incident, ruleSuggestion);
        ruleSuggestion.setId(savedRuleEntity.getId());
        results.add(ruleSuggestion);
        log.info("Stage A (Rule) completed for incident {}: Category={}, Priority={}",
                incident.getNumber(), ruleSuggestion.getSuggestedCategory(), ruleSuggestion.getSuggestedPriority());

        // 2. Stage B: AI Agent Evaluation with Tool Calling & Fallback
        try {
            TriageSuggestionDTO aiSuggestion = aiEngine.evaluate(incident, ruleSuggestion);
            if (aiSuggestion != null) {
                TriageSuggestion savedAiEntity = saveSuggestion(incident, aiSuggestion);
                aiSuggestion.setId(savedAiEntity.getId());
                results.add(aiSuggestion);
                log.info("Stage B (AI) completed for incident {}: Category={}, Priority={}",
                        incident.getNumber(), aiSuggestion.getSuggestedCategory(), aiSuggestion.getSuggestedPriority());
            } else {
                log.info("Stage B (AI) produced no valid result; defaulting to Stage A (Rule) for incident {}", incident.getNumber());
            }
        } catch (Exception e) {
            log.warn("Stage B failed for incident {}. Proceeding with Stage A suggestion. Cause: {}",
                    incident.getNumber(), e.getMessage());
        }

        return results;
    }

    private TriageSuggestion saveSuggestion(Incident incident, TriageSuggestionDTO dto) {
        TriageSuggestion entity = TriageSuggestion.builder()
                .incident(incident)
                .suggestedCategory(dto.getSuggestedCategory())
                .suggestedPriority(dto.getSuggestedPriority())
                .suggestedAssignmentGroup(dto.getSuggestedAssignmentGroup())
                .confidenceScore(dto.getConfidenceScore())
                .source(dto.getSource())
                .reasoning(dto.getReasoning())
                .createdAt(OffsetDateTime.now())
                .build();
        return suggestionRepository.save(entity);
    }
}
