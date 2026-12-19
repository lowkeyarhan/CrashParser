package com.inito.crashParser.modules.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

/**
 * Step 2 of ingestion: processes queued batches in the background.
 * <p>
 * {@link IngestionService} only saves the file and creates the batch row.
 * This worker then does the slow work on a separate thread, so the user
 * uploading the file does not have to wait for it to finish.
 * <p>
 * It runs on a single thread (see {@code AsyncConfig}), so batches are
 * always processed one at a time, in the order they were uploaded.
 */
@Component // @Component tells Spring to create and manage this class for us
public class IngestionWorker {

    private static final Logger log = LoggerFactory.getLogger(IngestionWorker.class);

    // Used to load the batch row and save its status changes.
    private final IngestionRepo repo;

    public IngestionWorker(IngestionRepo repo) {
        this.repo = repo;
    }

    /**
     * Processes one batch, start to finish.
     * <p>
     * Lives on the "importExecutor" background thread because of @Async.
     * The batch id is passed (not the file or the entity) because by the
     * time this runs, the original HTTP request is long gone — everything
     * needed is re-read from the database and the disk.
     */
    @Async("importExecutor")
    public void process(UUID batchId) {
        // Step 1: load the batch row that IngestionService created.
        ImportBatch batch = repo.findById(batchId).orElse(null);
        if (batch == null) {
            log.warn("Import batch {} not found, nothing to process", batchId);
            return;
        }

        // Step 2: mark it PROCESSING so anyone polling the API can see
        // that work has started (and when it started).
        batch.setStatus(ImportStatus.PROCESSING);
        batch.setStartedAt(Instant.now());
        repo.save(batch);
        log.info("Processing import #{} ({})", batch.getSequenceNumber(), batch.getFilename());

        // Step 3: do the actual work.
        // If anything throws, this one batch is marked FAILED — the
        // exception is caught here so it can never kill the worker thread
        // or block the batches queued behind it.
        try {
            processReports(batch);
            batch.setStatus(ImportStatus.COMPLETED);
        } catch (Exception e) {
            log.error("Import #{} failed", batch.getSequenceNumber(), e);
            batch.setStatus(ImportStatus.FAILED);
            batch.setErrorMessage(e.toString());
        }

        // Step 4: stamp the finish time and save the final state.
        // (Runs for both COMPLETED and FAILED — it is when processing ended.)
        batch.setCompletedAt(Instant.now());
        repo.save(batch);
    }

    /**
     * The real per-file work: parse the stored file and process every report in it.
     * <p>
     * shortcut: the parsing pipeline (parse -> validate -> dedup -> grouping)
     * is the next stage — for now this only checks the uploaded file is there.
     */
    private void processReports(ImportBatch batch) {
        Path path = Path.of(batch.getStoragePath());
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("Uploaded file not found: " + path);
        }
    }
}
