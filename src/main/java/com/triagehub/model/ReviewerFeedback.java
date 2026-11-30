package com.triagehub.model;

import java.time.OffsetDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "reviewer_feedback")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewerFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "suggestion_id")
    private TriageSuggestion suggestion;

    @Column(name = "status", length = 16, nullable = false)
    private String status; // 'APPROVED', 'REJECTED', 'EDITED'

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "final_category", length = 64, nullable = false)
    private String finalCategory;

    @Column(name = "final_priority", length = 16, nullable = false)
    private String finalPriority;

    @Column(name = "final_assignment_group", length = 128, nullable = false)
    private String finalAssignmentGroup;

    @Column(name = "reviewed_by", length = 64, nullable = false)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    @Builder.Default
    private OffsetDateTime reviewedAt = OffsetDateTime.now();
}
