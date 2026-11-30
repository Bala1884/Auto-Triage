package com.triagehub.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.AccuracyMetricsDTO;
import com.triagehub.service.MetricsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/metrics")
@RequiredArgsConstructor
@Tag(name = "Metrics & Accuracy", description = "Endpoints for triage accuracy reports and KPIs")
public class MetricsController {

    private final MetricsService metricsService;

    @Operation(summary = "Fetch triage accuracy metrics, approval rates, category breakdowns, and monthly trends")
    @GetMapping("/accuracy")
    public ResponseEntity<AccuracyMetricsDTO> getAccuracyMetrics() {
        AccuracyMetricsDTO metrics = metricsService.getAccuracyMetrics();
        return ResponseEntity.ok(metrics);
    }
}
