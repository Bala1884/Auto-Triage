package com.triagehub.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.triagehub.model.AgentRunLog;

@Repository
public interface AgentRunLogRepository extends JpaRepository<AgentRunLog, Long> {
    List<AgentRunLog> findByIncidentIdOrderByCreatedAtDesc(String incidentId);
    long countByStatus(String status);
}
