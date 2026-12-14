package com.triagehub.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.triagehub.model.TriageSuggestion;

@Repository
public interface TriageSuggestionRepository extends JpaRepository<TriageSuggestion, Long> {

    List<TriageSuggestion> findByIncidentIdOrderByCreatedAtDesc(String incidentId);

    @Query("SELECT s FROM TriageSuggestion s WHERE s.incident.id = :incidentId ORDER BY s.createdAt DESC LIMIT 1")
    Optional<TriageSuggestion> findLatestByIncidentId(@Param("incidentId") String incidentId);

    @Query("SELECT s FROM TriageSuggestion s WHERE s.incident.id = :incidentId AND s.source = :source ORDER BY s.createdAt DESC LIMIT 1")
    Optional<TriageSuggestion> findLatestByIncidentIdAndSource(@Param("incidentId") String incidentId, @Param("source") String source);
}
