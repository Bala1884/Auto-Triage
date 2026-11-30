package com.triagehub.service;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.triagehub.config.ServiceNowProperties;
import com.triagehub.dto.ServiceNowChangeResponse;
import com.triagehub.dto.ServiceNowIncidentResponse;
import com.triagehub.dto.ServiceNowWorkNoteRequest;

import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceNowClient {

    private final ServiceNowProperties properties;
    private final RestTemplate restTemplate;

    private static final DateTimeFormatter SN_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Pulls incidents incrementally from ServiceNow Table API using sys_updated_on watermark and pagination.
     * Protected by Resilience4j exponential backoff retry (FR-4).
     */
    @Retry(name = "serviceNowRetry", fallbackMethod = "fetchIncidentsFallback")
    public List<ServiceNowIncidentResponse.ServiceNowIncidentRecord> fetchIncidents(OffsetDateTime lastWatermark, int offset, int limit) {
        String baseUrl = properties.getBaseUrl() + "/api/now/table/incident";
        String query = buildWatermarkQuery(lastWatermark);

        String url = String.format("%s?sysparm_query=%s&sysparm_offset=%d&sysparm_limit=%d",
                baseUrl, query, offset, limit);

        log.info("Fetching incidents from ServiceNow: offset={}, limit={}, query={}", offset, limit, query);

        HttpEntity<Void> request = new HttpEntity<>(createAuthHeaders());
        ResponseEntity<ServiceNowIncidentResponse> response = restTemplate.exchange(
                url, HttpMethod.GET, request, ServiceNowIncidentResponse.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().getResult() != null) {
            return response.getBody().getResult();
        }
        return Collections.emptyList();
    }

    /**
     * Pulls change requests incrementally from ServiceNow Table API (FR-5).
     */
    @Retry(name = "serviceNowRetry", fallbackMethod = "fetchChangesFallback")
    public List<ServiceNowChangeResponse.ServiceNowChangeRecord> fetchChangeRequests(OffsetDateTime lastWatermark, int offset, int limit) {
        String baseUrl = properties.getBaseUrl() + "/api/now/table/change_request";
        String query = buildWatermarkQuery(lastWatermark);

        String url = String.format("%s?sysparm_query=%s&sysparm_offset=%d&sysparm_limit=%d",
                baseUrl, query, offset, limit);

        log.info("Fetching change requests from ServiceNow: offset={}, limit={}, query={}", offset, limit, query);

        HttpEntity<Void> request = new HttpEntity<>(createAuthHeaders());
        ResponseEntity<ServiceNowChangeResponse> response = restTemplate.exchange(
                url, HttpMethod.GET, request, ServiceNowChangeResponse.class);

        if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null && response.getBody().getResult() != null) {
            return response.getBody().getResult();
        }
        return Collections.emptyList();
    }

    /**
     * Posts approved triage decision as an immutable Work Note back to ServiceNow (FR-11).
     */
    @Retry(name = "serviceNowRetry")
    public boolean postWorkNote(String sysId, String workNoteText) {
        String url = properties.getBaseUrl() + "/api/now/table/incident/" + sysId;
        log.info("Posting triage work note to ServiceNow incident {}: '{}'", sysId, workNoteText);

        HttpHeaders headers = createAuthHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ServiceNowWorkNoteRequest payload = ServiceNowWorkNoteRequest.builder()
                .workNotes(workNoteText)
                .build();

        HttpEntity<ServiceNowWorkNoteRequest> request = new HttpEntity<>(payload, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.PATCH, request, String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Successfully posted work note to ServiceNow for sys_id {}", sysId);
                return true;
            }
        } catch (Exception e) {
            // Some ServiceNow instances respond to POST/PUT instead of PATCH
            try {
                ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.PUT, request, String.class);
                return response.getStatusCode().is2xxSuccessful();
            } catch (Exception ex2) {
                log.error("Failed to post work note to ServiceNow: {}", ex2.getMessage());
                throw ex2;
            }
        }
        return false;
    }

    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        String credentials = properties.getUsername() + ":" + properties.getPassword();
        String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
        headers.set("Authorization", "Basic " + encoded);
        return headers;
    }

    private String buildWatermarkQuery(OffsetDateTime watermark) {
        if (watermark == null) {
            return "ORDERBYsys_updated_on";
        }
        String formatted = watermark.format(SN_DATE_FORMAT);
        return "sys_updated_on>" + formatted + "^ORDERBYsys_updated_on";
    }

    // Resilience4j Fallback Methods
    public List<ServiceNowIncidentResponse.ServiceNowIncidentRecord> fetchIncidentsFallback(OffsetDateTime watermark, int offset, int limit, Throwable t) {
        log.error("Resilience4j Fallback: Failed to fetch incidents from ServiceNow after retries. Cause: {}", t.getMessage());
        throw new RuntimeException("ServiceNow API currently unavailable: " + t.getMessage(), t);
    }

    public List<ServiceNowChangeResponse.ServiceNowChangeRecord> fetchChangesFallback(OffsetDateTime watermark, int offset, int limit, Throwable t) {
        log.error("Resilience4j Fallback: Failed to fetch change requests from ServiceNow after retries. Cause: {}", t.getMessage());
        throw new RuntimeException("ServiceNow API currently unavailable: " + t.getMessage(), t);
    }
}
