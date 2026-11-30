package com.triagehub.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccuracyMetricsDTO {
    private long totalReviewed;
    private long totalApproved;
    private long totalEdited;
    private long totalRejected;
    private double overallApprovalRate;
    private double ruleApprovalRate;
    private double aiApprovalRate;
    private List<CategoryMetric> categoryBreakdown;
    private List<MonthlyTrendMetric> monthlyTrend;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryMetric {
        private String category;
        private long total;
        private long approved;
        private double approvalRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyTrendMetric {
        private String period; // e.g., '2026-10'
        private double approvalRate;
        private long total;
    }
}
