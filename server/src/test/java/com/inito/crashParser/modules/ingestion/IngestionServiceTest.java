package com.inito.crashParser.modules.ingestion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.ingestion.service.IngestionService;
import com.inito.crashParser.modules.ingestion.service.IngestionWorker;
import com.inito.crashParser.modules.issues.IssueRepository;
import com.inito.crashParser.modules.reports.CrashReportRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IngestionServiceTest {

    @TempDir
    Path uploadDir;

    @Test
    void uploadStoresFileCreatesQueuedBatchWithNextSequenceAndEnqueuesWorker() {
        IngestionRepo repo = mock(IngestionRepo.class);
        IngestionWorker worker = mock(IngestionWorker.class);
        when(repo.findMaxSequenceNumber()).thenReturn(4L);
        when(repo.saveAndFlush(any(ImportBatch.class))).thenAnswer(inv -> {
            ImportBatch b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });

        IngestionService service = new IngestionService();
        ReflectionTestUtils.setField(service, "repo", repo);
        ReflectionTestUtils.setField(service, "worker", worker);
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir);
        MockMultipartFile file = new MockMultipartFile(
                "file", "reports-week1.txt", "text/plain",
                "=== report r_1 ===\n".getBytes(StandardCharsets.UTF_8));

        ImportBatch batch = service.upload(file);

        assertEquals(5L, batch.getSequenceNumber());
        assertEquals(ImportStatus.QUEUED, batch.getStatus());
        assertEquals("reports-week1.txt", batch.getFilename());
        assertNotNull(batch.getUploadedAt());
        assertTrue(Files.exists(Path.of(batch.getStoragePath())));
        verify(worker).process(batch.getId());
    }

    @Test
    void resetDeletesFilesAndAllRows() throws Exception {
        Path stored = uploadDir.resolve("week1.txt");
        Files.writeString(stored, "data");

        IngestionRepo repo = mock(IngestionRepo.class);
        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        IssueRepository issueRepo = mock(IssueRepository.class);

        IngestionService service = new IngestionService();
        ReflectionTestUtils.setField(service, "repo", repo);
        ReflectionTestUtils.setField(service, "crashReportRepo", crashRepo);
        ReflectionTestUtils.setField(service, "issueRepo", issueRepo);
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir);

        service.reset();

        assertFalse(Files.exists(stored));
        verify(crashRepo).deleteAll();
        verify(issueRepo).deleteAll();
        verify(repo).deleteAll();
    }

    @Test
    void uploadSanitizesUnsafeFilename() {
        IngestionRepo repo = mock(IngestionRepo.class);
        IngestionWorker worker = mock(IngestionWorker.class);
        when(repo.saveAndFlush(any(ImportBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        IngestionService service = new IngestionService();
        ReflectionTestUtils.setField(service, "repo", repo);
        ReflectionTestUtils.setField(service, "worker", worker);
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir);
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../evil name<script>.txt", "text/plain", "data".getBytes(StandardCharsets.UTF_8));

        ImportBatch batch = service.upload(file);

        assertEquals("evil_name_script_.txt", batch.getFilename());
        assertTrue(Path.of(batch.getStoragePath()).startsWith(uploadDir.toAbsolutePath().normalize()));
    }

    @Test
    void resetIsRejectedWhileAnImportIsRunning() {
        IngestionRepo repo = mock(IngestionRepo.class);
        when(repo.existsByStatusIn(any())).thenReturn(true);
        IngestionService service = new IngestionService();
        ReflectionTestUtils.setField(service, "repo", repo);

        assertThrows(org.springframework.web.server.ResponseStatusException.class, service::reset);
    }

    @Test
    void uploadRejectsEmptyFile() {
        IngestionService service = new IngestionService();

        assertThrows(IllegalArgumentException.class, () -> service.upload(
                new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0])));
    }
}
