package com.inito.crashParser.modules.ingestion;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

/**
 * Step 1 of ingestion: receives an uploaded file in the HTTP request.
 * <p>
 * Its only job is to save the file on disk, create an {@link ImportBatch}
 * record in the database (status QUEUED), and hand the batch to the
 * {@link IngestionWorker} so the file can be processed in the background.
 * It does NOT parse the file — that happens later, in the worker.
 */
@Service // @Service tells Spring to create and manage this class for us
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    // The things this service needs. Spring fills them in automatically
    // through the constructor below — we never create them with "new".
    private final IngestionRepo repo;     // talks to the IMPORT_BATCHES table
    private final IngestionWorker worker; // does the slow background processing
    private final Path uploadDir;         // folder on disk where uploads are saved

    public IngestionService(IngestionRepo repo, IngestionWorker worker,
                            @Value("${app.upload-dir:uploads}") Path uploadDir) {
        this.repo = repo;
        this.worker = worker;
        this.uploadDir = uploadDir; // read from application.yaml (app.upload-dir)
    }

    /**
     * Accepts one uploaded file and queues it for processing.
     * <p>
     * "synchronized" means only one thread can run this method at a time,
     * so two uploads happening at the same moment cannot be given the
     * same sequence number.
     *
     * @return the saved batch (its id is what the caller tracks progress by)
     */
    public synchronized ImportBatch upload(MultipartFile file) {
        // Step 1: basic check — an empty upload is useless, reject it early.
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        // Step 2: save the file on disk so it survives after the HTTP
        // request ends (the background worker reads it later).
        String safeName = safeFileName(file);
        Path storedFile = storeFile(file, safeName);

        // Step 3: create the ImportBatch row in the database as QUEUED.
        ImportBatch batch = createQueuedBatch(safeName, storedFile);

        // Step 4: hand the batch to the background worker and return.
        // The caller gets the batch immediately — it does not wait for
        // processing to finish.
        log.info("Queued import #{} ({}) at {}", batch.getSequenceNumber(),
                batch.getFilename(), storedFile);
        worker.process(batch.getId());
        return batch;
    }

    // Saves the uploaded file into uploadDir and returns where it was saved.
    private Path storeFile(MultipartFile file, String safeName) {
        // Prefix a random UUID so two uploads with the same name
        // (e.g. two "week1.txt" files) never overwrite each other.
        Path stored = uploadDir.resolve(UUID.randomUUID() + "-" + safeName).toAbsolutePath();

        try {
            Files.createDirectories(uploadDir); // creates the folder if it does not exist yet
            file.transferTo(stored);            // writes the upload bytes to that path
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded file", e);
        }
        return stored;
    }

    // Builds the ImportBatch row for this upload and saves it to the database.
    private ImportBatch createQueuedBatch(String safeName, Path storedFile) {
        ImportBatch batch = new ImportBatch();
        batch.setFilename(safeName);                                   // name the user uploaded
        batch.setSequenceNumber(repo.findMaxSequenceNumber() + 1);     // next number in line: 1, 2, 3...
        batch.setStatus(ImportStatus.QUEUED);                          // waiting to be processed
        batch.setStoragePath(storedFile.toString());                   // where the worker can find the file
        batch.setUploadedAt(Instant.now());                            // when the user uploaded it

        // saveAndFlush writes the row now (and gives the batch its database id).
        return repo.saveAndFlush(batch);
    }

    // Just the plain file name of the upload, without any folder path —
    // e.g. "reports-week1.txt" (also drops a fake path like "../../etc/passwd").
    private String safeFileName(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "upload.txt" : file.getOriginalFilename();
        return Path.of(original).getFileName().toString();
    }
}
