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
 * Accepts an uploaded file, saves it on disk and creates a QUEUED ImportBatch.
 * Hands the batch to IngestionWorker for background processing.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final IngestionRepo repo;
    private final IngestionWorker worker;
    private final Path uploadDir;

    // Spring injects the repo, worker and upload folder.
    // We never create these ourselves with "new".
    public IngestionService(IngestionRepo repo, IngestionWorker worker,
            @Value("${app.upload-dir:uploads}") Path uploadDir) {
        this.repo = repo;
        this.worker = worker;
        this.uploadDir = uploadDir;
    }

    /**
     * Saves the uploaded file and creates its ImportBatch as QUEUED.
     * Synchronized so concurrent uploads never get the same sequence number.
     */
    public synchronized ImportBatch upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }

        String safeName = safeFileName(file);
        Path storedFile = storeFile(file, safeName);
        ImportBatch batch = createQueuedBatch(safeName, storedFile);

        log.info("Queued import #{} ({}) at {}", batch.getSequenceNumber(),
                batch.getFilename(), storedFile);
        worker.process(batch.getId());
        return batch;
    }

    /**
     * Writes the upload into uploadDir under a UUID-prefixed name.
     * Returns the path where the file was saved.
     */
    private Path storeFile(MultipartFile file, String safeName) {
        Path stored = uploadDir.resolve(UUID.randomUUID() + "-" + safeName).toAbsolutePath();

        try {
            Files.createDirectories(uploadDir);
            file.transferTo(stored);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded file", e);
        }
        return stored;
    }

    /**
     * Builds the ImportBatch row with the next sequence number.
     * Saves it immediately so it gets its database id.
     */
    private ImportBatch createQueuedBatch(String safeName, Path storedFile) {
        ImportBatch batch = new ImportBatch();
        batch.setFilename(safeName);
        batch.setSequenceNumber(repo.findMaxSequenceNumber() + 1);
        batch.setStatus(ImportStatus.QUEUED);
        batch.setStoragePath(storedFile.toString());
        batch.setUploadedAt(Instant.now());
        return repo.saveAndFlush(batch);
    }

    /**
     * Returns only the plain file name, dropping any folder path.
     * Falls back to "upload.txt" when the upload has no name.
     */
    private String safeFileName(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "upload.txt" : file.getOriginalFilename();
        return Path.of(original).getFileName().toString();
    }
}
