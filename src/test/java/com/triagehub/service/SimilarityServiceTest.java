package com.triagehub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.triagehub.dto.SimilarIncidentDTO;
import com.triagehub.model.Incident;
import com.triagehub.repository.IncidentRepository;

@ExtendWith(MockitoExtension.class)
class SimilarityServiceTest {

    @Mock
    private IncidentRepository incidentRepository;

    private SimilarityService similarityService;

    @BeforeEach
    void setUp() {
        similarityService = new SimilarityService(incidentRepository);
    }

    @Test
    void shouldFindTop3SimilarIncidents() {
        Incident target = Incident.builder()
                .id("inc_target")
                .number("INC009999")
                .shortDescription("PostgreSQL database connection pool exhausted")
                .description("Production checkout service cannot obtain connection to database")
                .state("New")
                .build();

        Incident past1 = Incident.builder()
                .id("inc_past_1")
                .number("INC001111")
                .shortDescription("PostgreSQL connection pool exhausted during batch job")
                .category("Database")
                .priority("P1")
                .assignmentGroup("DBA Support")
                .state("Resolved")
                .build();

        Incident past2 = Incident.builder()
                .id("inc_past_2")
                .number("INC002222")
                .shortDescription("Slow query on database checkout table")
                .category("Database")
                .priority("P2")
                .assignmentGroup("DBA Support")
                .state("Resolved")
                .build();

        Incident past3 = Incident.builder()
                .id("inc_past_3")
                .number("INC003333")
                .shortDescription("Office printer out of toner")
                .category("Hardware")
                .priority("P4")
                .assignmentGroup("Hardware Infrastructure")
                .state("Resolved")
                .build();

        when(incidentRepository.findResolvedExcludingCurrent("inc_target"))
                .thenReturn(List.of(past1, past2, past3));

        List<SimilarIncidentDTO> result = similarityService.findTop3Similar(target);

        assertNotNull(result);
        assertEquals(3, result.size());
        // First match should be the connection pool exhausted ticket
        assertEquals("INC001111", result.get(0).getNumber());
        assertTrue(result.get(0).getSimilarityScore() > result.get(1).getSimilarityScore());
        assertTrue(result.get(1).getSimilarityScore() > result.get(2).getSimilarityScore());
    }
}
