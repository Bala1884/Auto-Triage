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
public class ReviewResultDTO {
    private Long feedbackId;
    private String incidentId;
    private Long suggestionId;
    private String status;
    private String rejectionReason;
    private String finalCategory;
    private String finalPriority;
    private String finalAssignmentGroup;
    private String reviewedBy;
    private OffsetDateTime reviewedAt;
    private String writeBackStatus;
    private String serviceNowWorkNote;
}
