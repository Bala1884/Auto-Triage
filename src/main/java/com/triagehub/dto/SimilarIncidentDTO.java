package com.triagehub.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimilarIncidentDTO {
    private String id;
    private String number;
    private String shortDescription;
    private String category;
    private String priority;
    private String assignmentGroup;
    private String state;
    private Double similarityScore;
}
