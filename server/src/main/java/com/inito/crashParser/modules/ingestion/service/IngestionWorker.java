package com.inito.crashParser.modules.ingestion.service;

import com.inito.crashParser.modules.ingestion.IngestionRepo;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.issues.service.IssueGroupingService;
import com.inito.crashParser.modules.issues.service.IssueStatusService;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.dto.ReportProcessingResultDTO;
import com.inito.crashParser.modules.reports.service.DeduplicationService;
import com.inito.crashParser.modules.reports.service.ReportParserService;
import com.inito.crashParser.modules.reports.service.ReportValidationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
public class IngestionWorker {

    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    @Autowired
    private IngestionRepo repo;

    @Autowired
    private ReportParserService parserService;

    @Autowired
    private ReportValidationService validationService;

    @Autowired
    private DeduplicationService deduplicationService;

    @Autowired
    private IssueGroupingService groupingService;

    @Autowired
    private IssueStatusService statusService;

    // Processes one queued batch in the background and marks it completed or
    // failed.
    @Async("importExecutor")
    public void process(UUID batchId) {
        Optional<ImportBatch> found = repo.findById(batchId);
        if (found.isEmpty()) {
            log.warn("Import batch {} not found, nothing to process", batchId);
            return;
        }
        ImportBatch batch = found.get();

        batch.setStatus(ImportStatus.PROCESSING);
        batch.setStartedAt(Instant.now());
        repo.save(batch);
        log.info("Processing import #{} ({})", batch.getSequenceNumber(), batch.getFilename());

        ReportProcessingResultDTO result = new ReportProcessingResultDTO();
        try {
            processReports(batch, result);

            Optional<ImportBatch> previous = repo.findTopByStatusAndSequenceNumberLessThanOrderBySequenceNumberDesc(
                    ImportStatus.COMPLETED, batch.getSequenceNumber());
            Long previousSequence = previous.isPresent() ? previous.get().getSequenceNumber() : null;
            statusService.updateAllStatuses(batch, previousSequence);

            batch.setStatus(ImportStatus.COMPLETED);
        } catch (Exception e) {
            log.error("Import #{} failed", batch.getSequenceNumber(), e);
            batch.setStatus(ImportStatus.FAILED);
            batch.setErrorMessage("Import processing failed. Check the server logs for details.");
        }

        batch.setTotalReports(result.getTotalReports());
        batch.setAddedReports(result.getValidReportsCount());
        batch.setDuplicateReports(result.getDuplicateReports());
        batch.setInvalidReports(result.getInvalidReports());
        batch.setCompletedAt(Instant.now());
        repo.save(batch);
        deleteStoredFile(batch.getStoragePath());
    }

    // Removes the uploaded .txt file once the batch is finished, success or failure.
    private void deleteStoredFile(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(storagePath));
        } catch (IOException e) {
            log.warn("Could not delete stored file {}", storagePath, e);
        }
    }

    // Parses, validates and de-duplicates the reports in one uploaded file.
    private void processReports(ImportBatch batch, ReportProcessingResultDTO result) throws IOException {
        List<ParsedCrashReportDTO> parsedReports = parserService.parse(Path.of(batch.getStoragePath()));

        result.setTotalReports(parsedReports.size());

        Set<String> seenInCurrentFile = new HashSet<>();
        for (ParsedCrashReportDTO report : parsedReports) {
            if (!validationService.isValid(report)) {
                result.setInvalidReports(result.getInvalidReports() + 1);
            } else if (deduplicationService.isDuplicate(report.getReportId(), seenInCurrentFile)) {
                result.setDuplicateReports(result.getDuplicateReports() + 1);
            } else {
                seenInCurrentFile.add(report.getReportId());
                result.getValidReports().add(report);
                result.setValidReportsCount(result.getValidReports().size());
                groupingService.group(report, batch);
            }
        }
    }
}
