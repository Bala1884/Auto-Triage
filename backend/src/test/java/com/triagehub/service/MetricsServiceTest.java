package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.triagehub.dto.AccuracyMetricsDTO;
import com.triagehub.repository.ReviewerFeedbackRepository;

@ExtendWith(MockitoExtension.class)
class MetricsServiceTest {

    @Mock
    private ReviewerFeedbackRepository feedbackRepository;

    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        metricsService = new MetricsService(feedbackRepository);
    }

    @Test
    void shouldComputeApprovalRatesAndBreakdowns() {
        when(feedbackRepository.countByStatus("APPROVED")).thenReturn(80L);
        when(feedbackRepository.countByStatus("EDITED")).thenReturn(10L);
        when(feedbackRepository.countByStatus("REJECTED")).thenReturn(10L);

        when(feedbackRepository.getSourceApprovalStats()).thenReturn(List.of(
                new Object[]{"RULE", 40L, 30L},
                new Object[]{"AI", 60L, 50L}
        ));

        when(feedbackRepository.getCategoryApprovalStats()).thenReturn(List.of(
                new Object[]{"Database", 50L, 45L},
                new Object[]{"Network", 50L, 35L}
        ));

        when(feedbackRepository.getMonthlyTrendStats()).thenReturn(List.of(
                new Object[]{"2026-10", 40L, 32L},
                new Object[]{"2026-11", 60L, 48L}
        ));

        AccuracyMetricsDTO metrics = metricsService.getAccuracyMetrics();

        assertNotNull(metrics);
        assertEquals(100L, metrics.getTotalReviewed());
        assertEquals(80L, metrics.getTotalApproved());
        assertEquals(0.8, metrics.getOverallApprovalRate());

        assertEquals(0.75, metrics.getRuleApprovalRate());
        assertEquals(0.833, metrics.getAiApprovalRate());

        assertEquals(2, metrics.getCategoryBreakdown().size());
        assertEquals(2, metrics.getMonthlyTrend().size());
    }
}
