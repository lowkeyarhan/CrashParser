package com.inito.crashParser.modules.ingestion.dto;

import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;

@Getter
public class ImportBatchResponse {

    private final UUID id;
    private final String filename;
    private final long sequenceNumber;
    private final ImportStatus status;
    private final int totalReports;
    private final int addedReports;
    private final int duplicateReports;
    private final int invalidReports;
    private final Instant uploadedAt;
    private final Instant startedAt;
    private final Instant completedAt;
    private final String errorMessage;

    // Copies the batch fields that are safe to send in an API response.
    public ImportBatchResponse(ImportBatch batch) {
        this.id = batch.getId();
        this.filename = batch.getFilename();
        this.sequenceNumber = batch.getSequenceNumber();
        this.status = batch.getStatus();
        this.totalReports = batch.getTotalReports();
        this.addedReports = batch.getAddedReports();
        this.duplicateReports = batch.getDuplicateReports();
        this.invalidReports = batch.getInvalidReports();
        this.uploadedAt = batch.getUploadedAt();
        this.startedAt = batch.getStartedAt();
        this.completedAt = batch.getCompletedAt();
        this.errorMessage = batch.getErrorMessage();
    }
}
