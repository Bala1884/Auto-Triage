package com.triagehub.repository;

import java.time.OffsetDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.triagehub.model.ChangeRequest;

@Repository
public interface ChangeRequestRepository extends JpaRepository<ChangeRequest, String> {

    @Query("SELECT c FROM ChangeRequest c WHERE " +
           "(:type IS NULL OR c.type = :type) AND " +
           "(:state IS NULL OR c.state = :state) AND " +
           "(:search IS NULL OR LOWER(c.shortDescription) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(c.number) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<ChangeRequest> findWithFilters(
            @Param("type") String type,
            @Param("state") String state,
            @Param("search") String search,
            Pageable pageable);

    @Query("SELECT MAX(c.sysUpdatedAt) FROM ChangeRequest c")
    OffsetDateTime findLatestUpdatedAt();
}
