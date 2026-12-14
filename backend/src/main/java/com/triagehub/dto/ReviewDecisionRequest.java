package com.triagehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDecisionRequest {

    @NotBlank(message = "incidentId is required")
    private String incidentId;

    private Long suggestionId;

    @NotBlank(message = "status is required (APPROVED, REJECTED, EDITED)")
    private String status; // 'APPROVED', 'REJECTED', 'EDITED'

    private String rejectionReason;

    @NotBlank(message = "finalCategory is required")
    private String finalCategory;

    @NotBlank(message = "finalPriority is required")
    private String finalPriority;

    @NotBlank(message = "finalAssignmentGroup is required")
    private String finalAssignmentGroup;

    @NotBlank(message = "reviewedBy is required")
    private String reviewedBy;

    public boolean isRejectionValid() {
        if ("REJECTED".equalsIgnoreCase(status)) {
            return rejectionReason != null && !rejectionReason.trim().isEmpty();
        }
        return true;
    }
}
