package com.inito.crashParser.modules.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
 * One uploaded weekly file and its processing state.
 * Records per-file added/duplicate/invalid counts and any failure reason.
 */
@Getter
@Setter
@Entity
@Table(name = "import_batches")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String filename;

    @PositiveOrZero
    @Column(nullable = false, unique = true)
    private long sequenceNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ImportStatus status = ImportStatus.QUEUED;

    @PositiveOrZero
    @Column(nullable = false)
    private int totalReports = 0;

    @PositiveOrZero
    @Column(nullable = false)
    private int addedReports = 0;

    @PositiveOrZero
    @Column(nullable = false)
    private int duplicateReports = 0;

    @PositiveOrZero
    @Column(nullable = false)
    private int invalidReports = 0;

    @NotBlank
    @Size(max = 500)
    @Column(nullable = false, length = 500)
    private String storagePath;

    @Column(nullable = false, updatable = false)
    private Instant uploadedAt;

    private Instant startedAt;

    private Instant completedAt;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;
}
