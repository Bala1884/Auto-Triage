package com.triagehub.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.triagehub.model.SyncJobAudit;

@Repository
public interface SyncJobAuditRepository extends JpaRepository<SyncJobAudit, Long> {
    Optional<SyncJobAudit> findTopByJobTypeAndStatusOrderByEndedAtDesc(String jobType, String status);
    List<SyncJobAudit> findTop10ByOrderByStartedAtDesc();
}
