package com.triagehub.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.triagehub.dto.SimilarIncidentDTO;
import com.triagehub.model.Incident;
import com.triagehub.repository.IncidentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SimilarityService {

    private final IncidentRepository incidentRepository;

    private static final Set<String> STOPWORDS = new SetBuilder()
            .add("a", "about", "above", "after", "again", "against", "all", "am", "an", "and", "any", "are", "aren't")
            .add("as", "at", "be", "because", "been", "before", "being", "below", "between", "both", "but", "by")
            .add("can", "could", "did", "do", "does", "doing", "don't", "down", "during", "each", "few", "for", "from")
            .add("further", "had", "has", "have", "having", "he", "her", "here", "hers", "herself", "him", "himself")
            .add("his", "how", "i", "if", "in", "into", "is", "isn't", "it", "its", "itself", "me", "more", "most")
            .add("my", "myself", "no", "nor", "not", "of", "off", "on", "once", "only", "or", "other", "ought", "our")
            .add("ours", "ourselves", "out", "over", "own", "same", "she", "should", "so", "some", "such", "than")
            .add("that", "the", "their", "theirs", "them", "themselves", "then", "there", "these", "they", "this")
            .add("those", "through", "to", "too", "under", "until", "up", "very", "was", "wasn't", "we", "were")
            .add("weren't", "what", "when", "where", "which", "while", "who", "whom", "why", "with", "won't", "would")
            .build();

    /**
     * Finds top 3 similar past resolved incidents for a given target incident.
     */
    public List<SimilarIncidentDTO> findTop3Similar(Incident target) {
        if (target == null) {
            return Collections.emptyList();
        }

        String targetText = (target.getShortDescription() + " " + (target.getDescription() != null ? target.getDescription() : "")).toLowerCase();
        Set<String> targetTokens = tokenize(targetText);

        List<Incident> resolvedIncidents = incidentRepository.findResolvedExcludingCurrent(target.getId());

        return resolvedIncidents.stream()
                .map(candidate -> {
                    String candidateText = (candidate.getShortDescription() + " " + (candidate.getDescription() != null ? candidate.getDescription() : "")).toLowerCase();
                    Set<String> candidateTokens = tokenize(candidateText);
                    double score = calculateJaccardSimilarity(targetTokens, candidateTokens);
                    return SimilarIncidentDTO.builder()
                            .id(candidate.getId())
                            .number(candidate.getNumber())
                            .shortDescription(candidate.getShortDescription())
                            .category(candidate.getCategory())
                            .priority(candidate.getPriority())
                            .assignmentGroup(candidate.getAssignmentGroup())
                            .state(candidate.getState())
                            .similarityScore(Math.round(score * 100.0) / 100.0)
                            .build();
                })
                .sorted((a, b) -> Double.compare(b.getSimilarityScore(), a.getSimilarityScore()))
                .limit(3)
                .collect(Collectors.toList());
    }

    /**
     * Computes similarity directly for query string against historical tickets.
     */
    public List<SimilarIncidentDTO> findSimilarByQuery(String queryText) {
        if (queryText == null || queryText.trim().isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> queryTokens = tokenize(queryText.toLowerCase());

        List<Incident> resolvedIncidents = incidentRepository.findAll();

        return resolvedIncidents.stream()
                .map(candidate -> {
                    String candidateText = (candidate.getShortDescription() + " " + (candidate.getDescription() != null ? candidate.getDescription() : "")).toLowerCase();
                    Set<String> candidateTokens = tokenize(candidateText);
                    double score = calculateJaccardSimilarity(queryTokens, candidateTokens);
                    return SimilarIncidentDTO.builder()
                            .id(candidate.getId())
                            .number(candidate.getNumber())
                            .shortDescription(candidate.getShortDescription())
                            .category(candidate.getCategory())
                            .priority(candidate.getPriority())
                            .assignmentGroup(candidate.getAssignmentGroup())
                            .state(candidate.getState())
                            .similarityScore(Math.round(score * 100.0) / 100.0)
                            .build();
                })
                .sorted((a, b) -> Double.compare(b.getSimilarityScore(), a.getSimilarityScore()))
                .limit(3)
                .collect(Collectors.toList());
    }

    private Set<String> tokenize(String text) {
        return Arrays.stream(text.split("[^a-zA-Z0-9]+"))
                .map(String::trim)
                .filter(token -> token.length() > 2)
                .filter(token -> !STOPWORDS.contains(token))
                .collect(Collectors.toSet());
    }

    private double calculateJaccardSimilarity(Set<String> s1, Set<String> s2) {
        if (s1.isEmpty() || s2.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(s1);
        intersection.retainAll(s2);

        Set<String> union = new HashSet<>(s1);
        union.addAll(s2);

        return (double) intersection.size() / (double) union.size();
    }

    private static class SetBuilder {
        private final Set<String> set = new HashSet<>();
        public SetBuilder add(String... items) {
            Collections.addAll(set, items);
            return this;
        }
        public Set<String> build() {
            return Collections.unmodifiableSet(set);
        }
    }
}
