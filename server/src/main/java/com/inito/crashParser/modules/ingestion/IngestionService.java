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

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final IngestionRepo repo;
    private final IngestionWorker worker;
    private final Path uploadDir;

    public IngestionService(IngestionRepo repo, IngestionWorker worker,
            @Value("${app.upload-dir:uploads}") Path uploadDir) {
        this.repo = repo;
        this.worker = worker;
        this.uploadDir = uploadDir;
    }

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

    private ImportBatch createQueuedBatch(String safeName, Path storedFile) {
        ImportBatch batch = new ImportBatch();
        batch.setFilename(safeName);
        batch.setSequenceNumber(repo.findMaxSequenceNumber() + 1);
        batch.setStatus(ImportStatus.QUEUED);
        batch.setStoragePath(storedFile.toString());
        batch.setUploadedAt(Instant.now());
        return repo.saveAndFlush(batch);
    }

    private String safeFileName(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "upload.txt" : file.getOriginalFilename();
        return Path.of(original).getFileName().toString();
    }
}
