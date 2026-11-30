package com.triagehub.service;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.triagehub.config.JiraProperties;
import com.triagehub.model.Incident;
import com.triagehub.repository.IncidentRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class JiraIntegrationService {

    private final JiraProperties jiraProperties;
    private final IncidentRepository incidentRepository;
    private final RestTemplate restTemplate;

    // Cache to prevent filing duplicate Jira bugs for the same recurring pattern
    private final Set<String> createdJiraBugs = Collections.newSetFromMap(new ConcurrentHashMap<>());

    /**
     * Checks if the newly ingested incident triggers the recurring issue threshold.
     * If threshold N is reached within the time window, creates a Jira bug.
     *
     * @param incident target incident
     * @return Jira issue key if created, or null
     */
    public String checkAndCreateRecurringBug(Incident incident) {
        if (incident == null || incident.getShortDescription() == null) {
            return null;
        }

        String searchPattern = extractSignificantKeyword(incident.getShortDescription());
        if (searchPattern == null || searchPattern.isEmpty()) {
            return null;
        }

        // Avoid filing duplicate Jira tickets for the same recurring issue
        if (createdJiraBugs.contains(searchPattern.toLowerCase())) {
            log.info("Jira bug already filed for pattern '{}'. Skipping duplicate bug creation.", searchPattern);
            return null;
        }

        OffsetDateTime windowStart = OffsetDateTime.now().minusMinutes(jiraProperties.getWindowMinutes());
        long occurrences = incidentRepository.countRecurringIncidents(searchPattern, windowStart);

        if (occurrences >= jiraProperties.getRecurringThreshold()) {
            log.warn("Recurring incident pattern detected! '{}' occurred {} times in last {} mins (Threshold={}). Filing Jira bug...",
                    searchPattern, occurrences, jiraProperties.getWindowMinutes(), jiraProperties.getRecurringThreshold());

            String jiraKey = createJiraIssue(incident, searchPattern, occurrences);
            if (jiraKey != null) {
                createdJiraBugs.add(searchPattern.toLowerCase());
                return jiraKey;
            }
        }

        return null;
    }

    private String createJiraIssue(Incident incident, String pattern, long occurrences) {
        String url = jiraProperties.getBaseUrl() + "/rest/api/2/issue";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String auth = jiraProperties.getUsername() + ":" + jiraProperties.getApiToken();
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
        headers.set("Authorization", "Basic " + encodedAuth);

        String summary = String.format("[Auto-Triage] Recurring Issue (%d occurrences): %s", occurrences, pattern);
        String description = String.format("""
                Auto-Triage Hub Automated Bug Report
                ---------------------------------------------------
                Detected %d incidents matching '%s' within the last %d minutes.
                
                Sample Incident Details:
                - Incident Number: %s
                - Priority: %s
                - Category: %s
                - Group: %s
                - Short Description: %s
                ---------------------------------------------------
                Please investigate system stability and root cause.
                """,
                occurrences, pattern, jiraProperties.getWindowMinutes(),
                incident.getNumber(), incident.getPriority(), incident.getCategory(),
                incident.getAssignmentGroup(), incident.getShortDescription()
        );

        Map<String, Object> payload = Map.of(
                "fields", Map.of(
                        "project", Map.of("key", jiraProperties.getProjectKey()),
                        "summary", summary,
                        "description", description,
                        "issuetype", Map.of("name", "Bug")
                )
        );

        try {
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);
            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String key = (String) response.getBody().get("key");
                log.info("Successfully created Jira Bug {} for recurring issue '{}'", key, pattern);
                return key != null ? key : "ITSM-CREATED";
            }
        } catch (Exception e) {
            log.error("Failed to create Jira issue via REST API at {}: {}", url, e.getMessage());
        }

        return null;
    }

    private String extractSignificantKeyword(String title) {
        if (title == null) return "";
        // Take the first 3 meaningful words as pattern
        String[] words = title.split("\\s+");
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (String w : words) {
            String clean = w.replaceAll("[^a-zA-Z0-9]", "");
            if (clean.length() > 3) {
                if (count > 0) sb.append(" ");
                sb.append(clean);
                count++;
                if (count >= 2) break;
            }
        }
        return sb.length() > 0 ? sb.toString() : title;
    }
}
