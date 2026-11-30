package com.triagehub.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriageSuggestionDTO {
    private Long id;
    private String incidentId;
    private String suggestedCategory;
    private String suggestedPriority;
    private String suggestedAssignmentGroup;
    private BigDecimal confidenceScore;
    private String source; // 'RULE' or 'AI'
    private String reasoning;
    private OffsetDateTime createdAt;
}
