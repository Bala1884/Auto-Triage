package com.triagehub.model;

import java.time.OffsetDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "change_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeRequest {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id; // ServiceNow sys_id

    @Column(name = "number", length = 32, nullable = false, unique = true)
    private String number;

    @Column(name = "short_description", nullable = false, columnDefinition = "TEXT")
    private String shortDescription;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "type", length = 32)
    private String type;

    @Column(name = "risk", length = 32)
    private String risk;

    @Column(name = "state", length = 32, nullable = false)
    private String state;

    @Column(name = "start_date")
    private OffsetDateTime startDate;

    @Column(name = "end_date")
    private OffsetDateTime endDate;

    @Column(name = "sys_updated_at", nullable = false)
    private OffsetDateTime sysUpdatedAt;

    @Column(name = "synced_at")
    @Builder.Default
    private OffsetDateTime syncedAt = OffsetDateTime.now();
}
