package com.inito.crashParser.modules.reports;

import com.inito.crashParser.modules.ingestion.ImportBatch;
import com.inito.crashParser.modules.issues.Issue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * A single accepted crash report belonging to one issue and one import batch.
 * Stores the report metadata, stack trace and normalised grouping fingerprint.
 */
@Getter
@Setter
@Entity
@Table(name = "crash_reports", indexes = {
        @Index(name = "idx_crash_report_fingerprint", columnList = "fingerprint"),
        @Index(name = "idx_crash_report_issue_id", columnList = "issue_id"),
        @Index(name = "idx_crash_report_import_batch_id", columnList = "import_batch_id")
})
public class CrashReport {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, unique = true, length = 100)
    private String reportId;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issue_id", nullable = false)
    private Issue issue;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "import_batch_id", nullable = false)
    private ImportBatch importBatch;

    @NotNull
    @Column(nullable = false)
    private Instant timestamp;

    @NotBlank
    @Size(max = 50)
    @Column(nullable = false, length = 50)
    private String release;

    @Size(max = 100)
    @Column(length = 100)
    private String userId;

    @NotBlank
    @Size(max = 255)
    @Column(nullable = false, length = 255)
    private String device;

    @Column(nullable = false)
    private boolean crashed;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String stackTrace;

    @Size(max = 255)
    @Column(length = 255)
    private String fingerprint;
}
