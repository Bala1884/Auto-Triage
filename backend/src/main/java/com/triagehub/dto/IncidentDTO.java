package com.triagehub.dto;

import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentDTO {
    private String id;
    private String number;
    private String shortDescription;
    private String description;
    private String priority;
    private String category;
    private String assignmentGroup;
    private String state;
    private OffsetDateTime sysCreatedAt;
    private OffsetDateTime sysUpdatedAt;
    private OffsetDateTime syncedAt;
    private boolean hasSuggestion;
    private String triageStatus;
    private Double highestConfidence;
}
