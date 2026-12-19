package com.inito.crashParser.modules.ingestion.dto;

import com.inito.crashParser.modules.ingestion.ImportBatch;
import com.inito.crashParser.modules.ingestion.ImportStatus;

import java.time.Instant;
import java.util.UUID;

public record ImportBatchResponse(
        UUID id,
        String filename,
        long sequenceNumber,
        ImportStatus status,
        int totalReports,
        int addedReports,
        int duplicateReports,
        int invalidReports,
        Instant uploadedAt,
        Instant startedAt,
        Instant completedAt,
        String errorMessage) {

    public static ImportBatchResponse from(ImportBatch batch) {
        return new ImportBatchResponse(
                batch.getId(),
                batch.getFilename(),
                batch.getSequenceNumber(),
                batch.getStatus(),
                batch.getTotalReports(),
                batch.getAddedReports(),
                batch.getDuplicateReports(),
                batch.getInvalidReports(),
                batch.getUploadedAt(),
                batch.getStartedAt(),
                batch.getCompletedAt(),
                batch.getErrorMessage());
    }
}
