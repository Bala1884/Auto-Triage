package com.triagehub.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.triagehub.model.Incident;

@Repository
public interface IncidentRepository extends JpaRepository<Incident, String> {

    @Query("SELECT i FROM Incident i WHERE " +
           "(:priority IS NULL OR i.priority = :priority) AND " +
           "(:state IS NULL OR i.state = :state) AND " +
           "(:group IS NULL OR i.assignmentGroup = :group) AND " +
           "(:search IS NULL OR LOWER(i.shortDescription) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(COALESCE(i.description, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(i.number) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Incident> findWithFilters(
            @Param("priority") String priority,
            @Param("state") String state,
            @Param("group") String group,
            @Param("search") String search,
            Pageable pageable);

    @Query("SELECT i FROM Incident i WHERE i.state IN ('Resolved', 'Closed') AND i.id != :currentId")
    List<Incident> findResolvedExcludingCurrent(@Param("currentId") String currentId);

    @Query("SELECT COUNT(i) FROM Incident i WHERE " +
           "LOWER(i.shortDescription) LIKE LOWER(CONCAT('%', :keyword, '%')) AND " +
           "i.sysCreatedAt >= :since")
    long countRecurringIncidents(@Param("keyword") String keyword, @Param("since") OffsetDateTime since);

    @Query("SELECT MAX(i.sysUpdatedAt) FROM Incident i")
    OffsetDateTime findLatestUpdatedAt();
}
