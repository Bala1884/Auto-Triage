package com.triagehub.service.triage.agent;

import java.util.Set;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriageResponseSchema {

    public static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "Database", "Network", "Software", "Hardware"
    );

    public static final Set<String> ALLOWED_PRIORITIES = Set.of(
            "P1", "P2", "P3", "P4"
    );

    public static final Set<String> ALLOWED_GROUPS = Set.of(
            "DBA Support", "Network Operations", "Core Backend",
            "Frontend Engineering", "Hardware Infrastructure"
    );

    @JsonProperty("category")
    private String category;

    @JsonProperty("priority")
    private String priority;

    @JsonProperty("assignmentGroup")
    private String assignmentGroup;

    @JsonProperty("confidenceScore")
    private Double confidenceScore;

    @JsonProperty("reasoning")
    private String reasoning;

    public void validate() {
        if (category == null || !ALLOWED_CATEGORIES.contains(category)) {
            throw new IllegalArgumentException("Invalid category: " + category + ". Allowed: " + ALLOWED_CATEGORIES);
        }
        if (priority == null || !ALLOWED_PRIORITIES.contains(priority)) {
            throw new IllegalArgumentException("Invalid priority: " + priority + ". Allowed: " + ALLOWED_PRIORITIES);
        }
        if (assignmentGroup == null || !ALLOWED_GROUPS.contains(assignmentGroup)) {
            throw new IllegalArgumentException("Invalid assignmentGroup: " + assignmentGroup + ". Allowed: " + ALLOWED_GROUPS);
        }
        if (confidenceScore == null || confidenceScore < 0.0 || confidenceScore > 1.0) {
            throw new IllegalArgumentException("Confidence score must be between 0.0 and 1.0, got: " + confidenceScore);
        }
        if (reasoning == null || reasoning.trim().isEmpty()) {
            throw new IllegalArgumentException("Reasoning cannot be blank.");
        }
    }
}
