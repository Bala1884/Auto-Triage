package com.triagehub.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.triagehub.dto.AccuracyMetricsDTO;
import com.triagehub.repository.ReviewerFeedbackRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MetricsService {

    private final ReviewerFeedbackRepository feedbackRepository;

    @Transactional(readOnly = true)
    public AccuracyMetricsDTO getAccuracyMetrics() {
        long totalApproved = feedbackRepository.countByStatus("APPROVED");
        long totalEdited = feedbackRepository.countByStatus("EDITED");
        long totalRejected = feedbackRepository.countByStatus("REJECTED");
        long totalReviewed = totalApproved + totalEdited + totalRejected;

        double overallApprovalRate = totalReviewed > 0 ? (double) totalApproved / totalReviewed : 0.0;

        // Source comparison: Rule vs AI
        double ruleApprovalRate = 0.0;
        double aiApprovalRate = 0.0;
        List<Object[]> sourceStats = feedbackRepository.getSourceApprovalStats();
        for (Object[] row : sourceStats) {
            String source = (String) row[0];
            long total = ((Number) row[1]).longValue();
            long approved = ((Number) row[2]).longValue();
            double rate = total > 0 ? (double) approved / total : 0.0;
            if ("RULE".equalsIgnoreCase(source)) {
                ruleApprovalRate = rate;
            } else if ("AI".equalsIgnoreCase(source)) {
                aiApprovalRate = rate;
            }
        }

        // Category breakdown
        List<AccuracyMetricsDTO.CategoryMetric> categoryMetrics = new ArrayList<>();
        List<Object[]> catStats = feedbackRepository.getCategoryApprovalStats();
        for (Object[] row : catStats) {
            String cat = (String) row[0];
            long total = ((Number) row[1]).longValue();
            long approved = ((Number) row[2]).longValue();
            double rate = total > 0 ? (double) approved / total : 0.0;
            categoryMetrics.add(AccuracyMetricsDTO.CategoryMetric.builder()
                    .category(cat)
                    .total(total)
                    .approved(approved)
                    .approvalRate(Math.round(rate * 1000.0) / 1000.0)
                    .build());
        }

        // Monthly trends
        List<AccuracyMetricsDTO.MonthlyTrendMetric> monthlyTrends = new ArrayList<>();
        List<Object[]> trendStats = feedbackRepository.getMonthlyTrendStats();
        for (Object[] row : trendStats) {
            String period = (String) row[0];
            long total = ((Number) row[1]).longValue();
            long approved = ((Number) row[2]).longValue();
            double rate = total > 0 ? (double) approved / total : 0.0;
            monthlyTrends.add(AccuracyMetricsDTO.MonthlyTrendMetric.builder()
                    .period(period != null ? period : "Unknown")
                    .approvalRate(Math.round(rate * 1000.0) / 1000.0)
                    .total(total)
                    .build());
        }

        return AccuracyMetricsDTO.builder()
                .totalReviewed(totalReviewed)
                .totalApproved(totalApproved)
                .totalEdited(totalEdited)
                .totalRejected(totalRejected)
                .overallApprovalRate(Math.round(overallApprovalRate * 1000.0) / 1000.0)
                .ruleApprovalRate(Math.round(ruleApprovalRate * 1000.0) / 1000.0)
                .aiApprovalRate(Math.round(aiApprovalRate * 1000.0) / 1000.0)
                .categoryBreakdown(categoryMetrics)
                .monthlyTrend(monthlyTrends)
                .build();
    }
}
