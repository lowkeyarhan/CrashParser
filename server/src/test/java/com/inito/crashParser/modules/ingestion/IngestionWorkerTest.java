package com.inito.crashParser.modules.ingestion;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.ingestion.service.IngestionWorker;
import com.inito.crashParser.modules.issues.service.IssueGroupingService;
import com.inito.crashParser.modules.issues.service.IssueStatusService;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.service.DeduplicationService;
import com.inito.crashParser.modules.reports.service.ReportParserService;
import com.inito.crashParser.modules.reports.service.ReportValidationService;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IngestionWorkerTest {

    @TempDir
    Path uploadDir;

    @Test
    void countsValidDuplicateAndInvalidReports() throws Exception {
        Path storedFile = uploadDir.resolve("week2.txt");
        Files.writeString(storedFile, "data");

        ImportBatch batch = new ImportBatch();
        batch.setId(UUID.randomUUID());
        batch.setFilename("week2.txt");
        batch.setStoragePath(storedFile.toString());

        IngestionRepo ingestionRepo = mock(IngestionRepo.class);
        when(ingestionRepo.findById(batch.getId())).thenReturn(Optional.of(batch));
        when(ingestionRepo.save(any(ImportBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        CrashReportRepository crashReportRepo = mock(CrashReportRepository.class);
        when(crashReportRepo.existsByReportId("r_old")).thenReturn(true);

        DeduplicationService dedup = new DeduplicationService();
        ReflectionTestUtils.setField(dedup, "repo", crashReportRepo);

        ParsedCrashReportDTO valid = report("r_1");
        ParsedCrashReportDTO invalid = report("r_2");
        invalid.setDevice(null);
        ParsedCrashReportDTO duplicateInFile = report("r_1");
        ParsedCrashReportDTO duplicateInDb = report("r_old");

        ReportParserService parser = mock(ReportParserService.class);
        when(parser.parse(any(Path.class))).thenReturn(List.of(valid, invalid, duplicateInFile, duplicateInDb));

        ReportValidationService validation = new ReportValidationService();
        ReflectionTestUtils.setField(validation, "validator",
                Validation.buildDefaultValidatorFactory().getValidator());

        IngestionWorker worker = new IngestionWorker();
        ReflectionTestUtils.setField(worker, "repo", ingestionRepo);
        ReflectionTestUtils.setField(worker, "parserService", parser);
        ReflectionTestUtils.setField(worker, "validationService", validation);
        ReflectionTestUtils.setField(worker, "deduplicationService", dedup);
        ReflectionTestUtils.setField(worker, "groupingService", mock(IssueGroupingService.class));
        ReflectionTestUtils.setField(worker, "statusService", mock(IssueStatusService.class));

        worker.process(batch.getId());

        assertEquals(ImportStatus.COMPLETED, batch.getStatus());
        assertEquals(4, batch.getTotalReports());
        assertEquals(1, batch.getAddedReports());
        assertEquals(2, batch.getDuplicateReports());
        assertEquals(1, batch.getInvalidReports());
        assertFalse(Files.exists(storedFile));
    }

    private ParsedCrashReportDTO report(String reportId) {
        ParsedCrashReportDTO report = new ParsedCrashReportDTO();
        report.setReportId(reportId);
        report.setTimestamp(Instant.parse("2026-11-02T09:23:00Z"));
        report.setRelease("4.1.0");
        report.setUserId("u_1");
        report.setDevice("Pixel 8");
        report.setCrashed(Boolean.TRUE);
        report.setStackTrace("java.lang.Exception: boom");
        return report;
    }
}
