package com.triagehub.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.triagehub.model.ReviewerFeedback;

@Repository
public interface ReviewerFeedbackRepository extends JpaRepository<ReviewerFeedback, Long> {

    Optional<ReviewerFeedback> findTopByIncidentIdOrderByReviewedAtDesc(String incidentId);

    long countByStatus(String status);

    @Query("SELECT f.finalCategory, COUNT(f), " +
           "SUM(CASE WHEN f.status = 'APPROVED' THEN 1 ELSE 0 END) " +
           "FROM ReviewerFeedback f GROUP BY f.finalCategory")
    List<Object[]> getCategoryApprovalStats();

    @Query("SELECT s.source, COUNT(f), " +
           "SUM(CASE WHEN f.status = 'APPROVED' THEN 1 ELSE 0 END) " +
           "FROM ReviewerFeedback f JOIN f.suggestion s GROUP BY s.source")
    List<Object[]> getSourceApprovalStats();

    @Query("SELECT SUBSTRING(CAST(f.reviewedAt AS string), 1, 7) AS period, " +
           "COUNT(f) AS total, " +
           "SUM(CASE WHEN f.status = 'APPROVED' THEN 1 ELSE 0 END) AS approved " +
           "FROM ReviewerFeedback f GROUP BY SUBSTRING(CAST(f.reviewedAt AS string), 1, 7) " +
           "ORDER BY period ASC")
    List<Object[]> getMonthlyTrendStats();
}
