package com.inito.crashParser.modules.ingestion.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.inito.crashParser.modules.ingestion.IngestionRepo;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    @Autowired
    private IngestionRepo repo;

    @Autowired
    private IngestionWorker worker;

    @Value("${app.upload-dir:uploads}")
    private Path uploadDir;

    // Saves the uploaded file, creates a queued batch and starts the worker.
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

    // Writes the uploaded file into the upload folder and returns its path.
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

    // Creates and saves the ImportBatch row for this upload.
    private ImportBatch createQueuedBatch(String safeName, Path storedFile) {
        ImportBatch batch = new ImportBatch();
        batch.setFilename(safeName);
        batch.setSequenceNumber(repo.findMaxSequenceNumber() + 1);
        batch.setStatus(ImportStatus.QUEUED);
        batch.setStoragePath(storedFile.toString());
        batch.setUploadedAt(Instant.now());
        return repo.saveAndFlush(batch);
    }

    // Returns only the plain file name from the upload, without any folder path.
    private String safeFileName(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "upload.txt" : file.getOriginalFilename();
        return Path.of(original).getFileName().toString();
    }
}
