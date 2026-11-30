package com.triagehub.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "incidents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Incident {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id; // ServiceNow sys_id

    @Column(name = "number", length = 32, nullable = false, unique = true)
    private String number;

    @Column(name = "short_description", nullable = false, columnDefinition = "TEXT")
    private String shortDescription;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "priority", length = 16, nullable = false)
    private String priority;

    @Column(name = "category", length = 64)
    private String category;

    @Column(name = "assignment_group", length = 128)
    private String assignmentGroup;

    @Column(name = "state", length = 32, nullable = false)
    private String state;

    @Column(name = "sys_created_at", nullable = false)
    private OffsetDateTime sysCreatedAt;

    @Column(name = "sys_updated_at", nullable = false)
    private OffsetDateTime sysUpdatedAt;

    @Column(name = "synced_at")
    @Builder.Default
    private OffsetDateTime syncedAt = OffsetDateTime.now();

    @OneToMany(mappedBy = "incident", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<TriageSuggestion> suggestions = new ArrayList<>();

    @OneToMany(mappedBy = "incident", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReviewerFeedback> feedbacks = new ArrayList<>();
}
