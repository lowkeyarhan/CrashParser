package com.inito.crashParser.modules.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class IngestionWorker {

    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    private final IngestionRepo repo;

    public IngestionWorker(IngestionRepo repo) {
        this.repo = repo;
    }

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

        try {
            processReports(batch);
            batch.setStatus(ImportStatus.COMPLETED);
        } catch (Exception e) {
            log.error("Import #{} failed", batch.getSequenceNumber(), e);
            batch.setStatus(ImportStatus.FAILED);
            batch.setErrorMessage(e.toString());
        }

        batch.setCompletedAt(Instant.now());
        repo.save(batch);
    }

    private void processReports(ImportBatch batch) {
        Path path = Path.of(batch.getStoragePath());
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("Uploaded file not found: " + path);
        }
    }
}
