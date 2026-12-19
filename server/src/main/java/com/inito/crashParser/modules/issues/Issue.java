package com.inito.crashParser.modules.issues;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * One underlying bug that many crash reports are grouped into.
 * Tracks cumulative counts, first/last sighting and lifecycle status across
 * imports.
 */
@Getter
@Setter
@Entity
@Table(name = "issues", indexes = @Index(name = "idx_issue_fingerprint", columnList = "fingerprint"))
public class Issue {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String title;

    @Size(max = 255)
    @Column(length = 255)
    private String fingerprint;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssueStatus status;

    @PositiveOrZero
    @Column(nullable = false)
    private long totalReports = 0;

    @NotNull
    @Column(nullable = false)
    private Instant firstSeen;

    @NotNull
    @Column(nullable = false)
    private Instant lastSeen;

    @PositiveOrZero
    @Column(nullable = false)
    private long firstSeenBatchSequence;

    @PositiveOrZero
    @Column(nullable = false)
    private long lastSeenBatchSequence;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;
}
