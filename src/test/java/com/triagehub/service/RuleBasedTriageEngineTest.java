package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.triagehub.dto.TriageSuggestionDTO;
import com.triagehub.model.Incident;
import com.triagehub.service.triage.RuleBasedTriageEngine;

class RuleBasedTriageEngineTest {

    private RuleBasedTriageEngine ruleEngine;

    @BeforeEach
    void setUp() {
        ruleEngine = new RuleBasedTriageEngine();
    }

    @Test
    void shouldTriageDatabaseOutageToP1AndDbaSupport() {
        Incident incident = Incident.builder()
                .id("inc_1")
                .number("INC001001")
                .shortDescription("Production PostgreSQL database connection pool exhausted")
                .description("Critical outage in checkout DB replica")
                .build();

        TriageSuggestionDTO suggestion = ruleEngine.evaluate(incident);

        assertNotNull(suggestion);
        assertEquals("Database", suggestion.getSuggestedCategory());
        assertEquals("P1", suggestion.getSuggestedPriority());
        assertEquals("DBA Support", suggestion.getSuggestedAssignmentGroup());
        assertEquals("RULE", suggestion.getSource());
        assertTrue(suggestion.getConfidenceScore().doubleValue() >= 0.80);
    }

    @Test
    void shouldTriageNetworkIssueToNetworkOperations() {
        Incident incident = Incident.builder()
                .id("inc_2")
                .number("INC001002")
                .shortDescription("High latency and packet drop on edge router gateway")
                .description("VPN traffic degraded across corporate subnets")
                .build();

        TriageSuggestionDTO suggestion = ruleEngine.evaluate(incident);

        assertNotNull(suggestion);
        assertEquals("Network", suggestion.getSuggestedCategory());
        assertEquals("P2", suggestion.getSuggestedPriority());
        assertEquals("Network Operations", suggestion.getSuggestedAssignmentGroup());
    }

    @Test
    void shouldTriageFrontendSoftwareBugToFrontendEngineering() {
        Incident incident = Incident.builder()
                .id("inc_3")
                .number("INC001003")
                .shortDescription("Frontend SPA chunk load error after deployment")
                .description("Browser console throwing syntax error on login chunk")
                .build();

        TriageSuggestionDTO suggestion = ruleEngine.evaluate(incident);

        assertNotNull(suggestion);
        assertEquals("Software", suggestion.getSuggestedCategory());
        assertEquals("Frontend Engineering", suggestion.getSuggestedAssignmentGroup());
    }

    @Test
    void shouldTriageHardwarePeripheralToP4AndHardwareInfra() {
        Incident incident = Incident.builder()
                .id("inc_4")
                .number("INC001004")
                .shortDescription("Laptop docking station dual monitor flicker")
                .description("Minor issue with Dell display port connector")
                .build();

        TriageSuggestionDTO suggestion = ruleEngine.evaluate(incident);

        assertNotNull(suggestion);
        assertEquals("Hardware", suggestion.getSuggestedCategory());
        assertEquals("P4", suggestion.getSuggestedPriority());
        assertEquals("Hardware Infrastructure", suggestion.getSuggestedAssignmentGroup());
    }
}
