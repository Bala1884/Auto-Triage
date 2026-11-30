package com.triagehub.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.triagehub.dto.SyncResultDTO;
import com.triagehub.model.SyncJobAudit;
import com.triagehub.repository.SyncJobAuditRepository;
import com.triagehub.service.DataSyncScheduler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/sync")
@RequiredArgsConstructor
@Tag(name = "Data Sync", description = "Endpoints for manual sync triggers and audit status")
public class DataSyncController {

    private final DataSyncScheduler dataSyncScheduler;
    private final SyncJobAuditRepository auditRepository;

    @Operation(summary = "Manually trigger immediate incremental sync of ServiceNow incidents")
    @PostMapping("/trigger")
    public ResponseEntity<SyncResultDTO> triggerSync() {
        SyncResultDTO result = dataSyncScheduler.syncIncidents();
        dataSyncScheduler.syncChangeRequests();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Fetch history of recent sync job audits and current status")
    @GetMapping("/status")
    public ResponseEntity<List<SyncJobAudit>> getSyncStatus() {
        List<SyncJobAudit> audits = auditRepository.findTop10ByOrderByStartedAtDesc();
        return ResponseEntity.ok(audits);
    }
}
