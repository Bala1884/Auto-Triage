package com.triagehub.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.triagehub.config.ServiceNowProperties;
import com.triagehub.dto.ServiceNowChangeResponse;
import com.triagehub.dto.ServiceNowIncidentResponse;
import com.triagehub.dto.SyncResultDTO;
import com.triagehub.model.ChangeRequest;
import com.triagehub.model.Incident;
import com.triagehub.model.SyncJobAudit;
import com.triagehub.repository.ChangeRequestRepository;
import com.triagehub.repository.IncidentRepository;
import com.triagehub.repository.SyncJobAuditRepository;
import com.triagehub.repository.TriageSuggestionRepository;
import com.triagehub.service.triage.TriageOrchestrator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataSyncScheduler {

    private final ServiceNowClient serviceNowClient;
    private final IncidentRepository incidentRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final SyncJobAuditRepository auditRepository;
    private final TriageOrchestrator triageOrchestrator;
    private final NotificationService notificationService;
    private final JiraIntegrationService jiraIntegrationService;
    private final ServiceNowProperties properties;

    private static final DateTimeFormatter SN_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Scheduled incremental sync job. Default: every 5 minutes.
     */
    @Scheduled(cron = "${servicenow.sync.cron:0 */5 * * * *}")
    public void runScheduledSync() {
        if (!properties.getSync().isEnabled()) {
            log.info("ServiceNow sync is currently disabled by configuration.");
            return;
        }
        log.info("Starting scheduled ServiceNow incremental synchronization...");
        syncIncidents();
        syncChangeRequests();
    }

    /**
     * Executes incident sync with idempotency and audit tracking.
     */
    @Transactional
    public SyncResultDTO syncIncidents() {
        OffsetDateTime startTime = OffsetDateTime.now();
        OffsetDateTime watermark = auditRepository
                .findTopByJobTypeAndStatusOrderByEndedAtDesc("INCIDENT", "SUCCESS")
                .map(SyncJobAudit::getEndedAt)
                .orElse(null);

        int totalSynced = 0;
        int pageSize = properties.getSync().getPageSize();
        int offset = 0;
        String status = "SUCCESS";
        String errorDetails = null;

        try {
            boolean hasMore = true;
            while (hasMore) {
                List<ServiceNowIncidentResponse.ServiceNowIncidentRecord> records =
                        serviceNowClient.fetchIncidents(watermark, offset, pageSize);

                if (records.isEmpty()) {
                    hasMore = false;
                    break;
                }

                for (var record : records) {
                    boolean isNew = !incidentRepository.existsById(record.getSysId());
                    Incident incident = upsertIncident(record);
                    totalSynced++;

                    // If new incident, trigger automated triage and alerts
                    if (isNew) {
                        try {
                            triageOrchestrator.triageIncident(incident);
                        } catch (Exception te) {
                            log.error("Error triaging incident {}: {}", incident.getNumber(), te.getMessage());
                        }

                        // Notification for P1/P2
                        notificationService.sendP1P2AlertIfNeeded(incident);

                        // Jira recurring issue check
                        jiraIntegrationService.checkAndCreateRecurringBug(incident);
                    }
                }

                if (records.size() < pageSize) {
                    hasMore = false;
                } else {
                    offset += pageSize;
                }
            }

        } catch (Exception e) {
            status = "FAILED";
            errorDetails = e.getMessage();
            log.error("Incident sync failed: {}", e.getMessage());
        } finally {
            OffsetDateTime endTime = OffsetDateTime.now();
            SyncJobAudit audit = SyncJobAudit.builder()
                    .jobType("INCIDENT")
                    .status(status)
                    .recordsSynced(totalSynced)
                    .errorDetails(errorDetails)
                    .startedAt(startTime)
                    .endedAt(endTime)
                    .build();
            auditRepository.save(audit);
        }

        return SyncResultDTO.builder()
                .jobType("INCIDENT")
                .status(status)
                .recordsSynced(totalSynced)
                .durationMs(java.time.Duration.between(startTime, OffsetDateTime.now()).toMillis())
                .errorDetails(errorDetails)
                .watermark(startTime)
                .build();
    }

    /**
     * Executes change requests sync (FR-5).
     */
    @Transactional
    public SyncResultDTO syncChangeRequests() {
        OffsetDateTime startTime = OffsetDateTime.now();
        OffsetDateTime watermark = auditRepository
                .findTopByJobTypeAndStatusOrderByEndedAtDesc("CHANGE", "SUCCESS")
                .map(SyncJobAudit::getEndedAt)
                .orElse(null);

        int totalSynced = 0;
        int pageSize = properties.getSync().getPageSize();
        int offset = 0;
        String status = "SUCCESS";
        String errorDetails = null;

        try {
            boolean hasMore = true;
            while (hasMore) {
                List<ServiceNowChangeResponse.ServiceNowChangeRecord> records =
                        serviceNowClient.fetchChangeRequests(watermark, offset, pageSize);

                if (records.isEmpty()) {
                    hasMore = false;
                    break;
                }

                for (var record : records) {
                    upsertChangeRequest(record);
                    totalSynced++;
                }

                if (records.size() < pageSize) {
                    hasMore = false;
                } else {
                    offset += pageSize;
                }
            }

        } catch (Exception e) {
            status = "FAILED";
            errorDetails = e.getMessage();
            log.error("Change requests sync failed: {}", e.getMessage());
        } finally {
            OffsetDateTime endTime = OffsetDateTime.now();
            SyncJobAudit audit = SyncJobAudit.builder()
                    .jobType("CHANGE")
                    .status(status)
                    .recordsSynced(totalSynced)
                    .errorDetails(errorDetails)
                    .startedAt(startTime)
                    .endedAt(endTime)
                    .build();
            auditRepository.save(audit);
        }

        return SyncResultDTO.builder()
                .jobType("CHANGE")
                .status(status)
                .recordsSynced(totalSynced)
                .durationMs(java.time.Duration.between(startTime, OffsetDateTime.now()).toMillis())
                .errorDetails(errorDetails)
                .watermark(startTime)
                .build();
    }

    /**
     * Idempotent upsert of incident (FR-3).
     */
    private Incident upsertIncident(ServiceNowIncidentResponse.ServiceNowIncidentRecord record) {
        String group = parseAssignmentGroup(record.getAssignmentGroup());
        OffsetDateTime createdAt = parseDateTime(record.getSysCreatedOn());
        OffsetDateTime updatedAt = parseDateTime(record.getSysUpdatedOn());

        Incident incident = incidentRepository.findById(record.getSysId()).orElse(null);
        if (incident == null) {
            incident = Incident.builder()
                    .id(record.getSysId())
                    .number(record.getNumber())
                    .shortDescription(record.getShortDescription() != null ? record.getShortDescription() : "Untitled Incident")
                    .description(record.getDescription())
                    .priority(mapPriority(record.getPriority()))
                    .category(record.getCategory() != null ? record.getCategory() : "Software")
                    .assignmentGroup(group)
                    .state(record.getState() != null ? record.getState() : "New")
                    .sysCreatedAt(createdAt != null ? createdAt : OffsetDateTime.now())
                    .sysUpdatedAt(updatedAt != null ? updatedAt : OffsetDateTime.now())
                    .syncedAt(OffsetDateTime.now())
                    .build();
        } else {
            incident.setShortDescription(record.getShortDescription() != null ? record.getShortDescription() : incident.getShortDescription());
            incident.setDescription(record.getDescription() != null ? record.getDescription() : incident.getDescription());
            incident.setPriority(mapPriority(record.getPriority()));
            incident.setCategory(record.getCategory() != null ? record.getCategory() : incident.getCategory());
            incident.setAssignmentGroup(group != null ? group : incident.getAssignmentGroup());
            incident.setState(record.getState() != null ? record.getState() : incident.getState());
            incident.setSysUpdatedAt(updatedAt != null ? updatedAt : OffsetDateTime.now());
            incident.setSyncedAt(OffsetDateTime.now());
        }

        return incidentRepository.save(incident);
    }

    private void upsertChangeRequest(ServiceNowChangeResponse.ServiceNowChangeRecord record) {
        OffsetDateTime updatedAt = parseDateTime(record.getSysUpdatedOn());
        OffsetDateTime startDate = parseDateTime(record.getStartDate());
        OffsetDateTime endDate = parseDateTime(record.getEndDate());

        ChangeRequest change = changeRequestRepository.findById(record.getSysId()).orElse(null);
        if (change == null) {
            change = ChangeRequest.builder()
                    .id(record.getSysId())
                    .number(record.getNumber())
                    .shortDescription(record.getShortDescription() != null ? record.getShortDescription() : "Untitled Change")
                    .description(record.getDescription())
                    .type(record.getType() != null ? record.getType() : "Standard")
                    .risk(record.getRisk() != null ? record.getRisk() : "Low")
                    .state(record.getState() != null ? record.getState() : "Draft")
                    .startDate(startDate)
                    .endDate(endDate)
                    .sysUpdatedAt(updatedAt != null ? updatedAt : OffsetDateTime.now())
                    .syncedAt(OffsetDateTime.now())
                    .build();
        } else {
            change.setShortDescription(record.getShortDescription());
            change.setDescription(record.getDescription());
            change.setType(record.getType());
            change.setRisk(record.getRisk());
            change.setState(record.getState());
            change.setStartDate(startDate);
            change.setEndDate(endDate);
            change.setSysUpdatedAt(updatedAt != null ? updatedAt : OffsetDateTime.now());
            change.setSyncedAt(OffsetDateTime.now());
        }

        changeRequestRepository.save(change);
    }

    private String parseAssignmentGroup(Object groupObj) {
        if (groupObj == null) return "Core Backend";
        if (groupObj instanceof String str) return str;
        if (groupObj instanceof Map<?, ?> map) {
            Object val = map.get("display_value");
            if (val != null) return val.toString();
        }
        return "Core Backend";
    }

    private String mapPriority(String prio) {
        if (prio == null) return "P3";
        return switch (prio.trim().toLowerCase()) {
            case "1", "1 - critical", "critical", "p1" -> "P1";
            case "2", "2 - high", "high", "p2" -> "P2";
            case "4", "4 - low", "low", "p4" -> "P4";
            default -> "P3";
        };
    }

    private OffsetDateTime parseDateTime(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            LocalDateTime local = LocalDateTime.parse(dateStr.trim(), SN_DATE_FORMAT);
            return local.atOffset(ZoneOffset.UTC);
        } catch (Exception e) {
            try {
                return OffsetDateTime.parse(dateStr.trim());
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
