package com.triagehub.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.triagehub.config.ServiceNowProperties;
import com.triagehub.dto.ServiceNowIncidentResponse;
import com.triagehub.service.ServiceNowClient;

class ServiceNowClientWireMockTest {

    private static WireMockServer wireMockServer;
    private ServiceNowClient client;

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

        ServiceNowProperties props = new ServiceNowProperties();
        props.setBaseUrl(wireMockServer.baseUrl());
        props.setUsername("mock_user");
        props.setPassword("mock_pass");

        var httpClient = java.net.http.HttpClient.newBuilder()
                .version(java.net.http.HttpClient.Version.HTTP_1_1)
                .build();
        RestTemplate restTemplate = new RestTemplate(new org.springframework.http.client.JdkClientHttpRequestFactory(httpClient));
        client = new ServiceNowClient(props, restTemplate);
    }

    @Test
    void shouldFetchIncidentsSuccessfullyFromMockServiceNow() {
        String mockResponseJson = """
                {
                  "result": [
                    {
                      "sys_id": "mock_sys_123",
                      "number": "INC0019999",
                      "short_description": "Network packet loss on core gateway",
                      "description": "Ping drop 40%",
                      "priority": "2",
                      "category": "Network",
                      "state": "New",
                      "sys_created_on": "2026-11-30 08:00:00",
                      "sys_updated_on": "2026-11-30 08:05:00"
                    }
                  ]
                }
                """;

        wireMockServer.stubFor(get(urlPathEqualTo("/api/now/table/incident"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(mockResponseJson)));

        List<ServiceNowIncidentResponse.ServiceNowIncidentRecord> records =
                client.fetchIncidents(null, 0, 10);

        assertNotNull(records);
        assertEquals(1, records.size());
        assertEquals("INC0019999", records.get(0).getNumber());
        assertEquals("Network packet loss on core gateway", records.get(0).getShortDescription());
    }

    @Test
    void shouldPostWorkNoteToMockServiceNow() {
        wireMockServer.stubFor(patch(urlEqualTo("/api/now/table/incident/mock_sys_123"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"result\": {\"sys_id\": \"mock_sys_123\"}}")));

        boolean success = client.postWorkNote("mock_sys_123", "[Auto-Triage Hub] Approved by reviewer");

        assertTrue(success);
        wireMockServer.verify(patchRequestedFor(urlEqualTo("/api/now/table/incident/mock_sys_123"))
                .withRequestBody(containing("Approved by reviewer")));
    }
}
