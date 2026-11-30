package com.triagehub.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.triagehub.config.JiraProperties;
import com.triagehub.model.Incident;
import com.triagehub.repository.IncidentRepository;
import com.triagehub.service.JiraIntegrationService;

class JiraIntegrationWireMockTest {

    private static WireMockServer wireMockServer;
    private IncidentRepository incidentRepository;
    private JiraIntegrationService jiraService;

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMockServer.start();
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @BeforeEach
    void setUp() {
        wireMockServer.resetAll();

        JiraProperties properties = new JiraProperties();
        properties.setBaseUrl(wireMockServer.baseUrl());
        properties.setUsername("jira_user");
        properties.setApiToken("jira_token");
        properties.setProjectKey("ITSM");
        properties.setRecurringThreshold(3);
        properties.setWindowMinutes(60);

        incidentRepository = mock(IncidentRepository.class);

        var httpClient = java.net.http.HttpClient.newBuilder()
                .version(java.net.http.HttpClient.Version.HTTP_1_1)
                .build();
        RestTemplate restTemplate = new RestTemplate(new org.springframework.http.client.JdkClientHttpRequestFactory(httpClient));

        jiraService = new JiraIntegrationService(properties, incidentRepository, restTemplate);
    }

    @Test
    void shouldCreateJiraBugWhenRecurringThresholdIsReached() {
        Incident incident = Incident.builder()
                .id("inc_rec_001")
                .number("INC0010045")
                .shortDescription("PostgreSQL database connection pool exhausted")
                .priority("P1")
                .category("Database")
                .assignmentGroup("DBA Support")
                .build();

        when(incidentRepository.countRecurringIncidents(anyString(), any(OffsetDateTime.class)))
                .thenReturn(4L); // Exceeds threshold of 3!

        wireMockServer.stubFor(post(urlEqualTo("/rest/api/2/issue"))
                .willReturn(aResponse()
                        .withStatus(201)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\": \"10045\", \"key\": \"ITSM-1045\"}")));

        String jiraKey = jiraService.checkAndCreateRecurringBug(incident);

        assertNotNull(jiraKey);
        assertEquals("ITSM-1045", jiraKey);

        wireMockServer.verify(postRequestedFor(urlEqualTo("/rest/api/2/issue"))
                .withRequestBody(containing("Recurring Issue"))
                .withRequestBody(containing("ITSM")));
    }

    @Test
    void shouldNotCreateJiraBugWhenBelowThreshold() {
        Incident incident = Incident.builder()
                .id("inc_single")
                .number("INC0010046")
                .shortDescription("Single isolated minor warning")
                .build();

        when(incidentRepository.countRecurringIncidents(anyString(), any(OffsetDateTime.class)))
                .thenReturn(1L); // Below threshold of 3

        String jiraKey = jiraService.checkAndCreateRecurringBug(incident);

        assertNull(jiraKey);
        wireMockServer.verify(0, postRequestedFor(anyUrl()));
    }
}
