package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.service.IssueGroupingService;
import com.inito.crashParser.modules.issues.service.IssueMatchingService;
import com.inito.crashParser.modules.issues.service.IssueService;
import com.inito.crashParser.modules.issues.service.StackTraceFingerprintService;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.model.CrashReport;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IssueGroupingServiceTest {

    private final StackTraceFingerprintService fingerprintService = new StackTraceFingerprintService();

    @Test
    void matchingReportJoinsExistingIssueAndKeepsItsId() {
        String trace = "java.lang.IllegalArgumentException: Cannot round NaN value.\n    at com.example.MoodChart.drawAverage(MoodChart.kt:145)";
        String fingerprint = fingerprintService.fingerprintFor(trace);

        Issue existing = new Issue();
        existing.setId(UUID.randomUUID());
        existing.setTitle("IllegalArgumentException: Cannot round NaN value.");
        existing.setFingerprint(fingerprint);
        existing.setStatus(IssueStatus.NEW);
        existing.setTotalReports(3);
        existing.setFirstSeen(Instant.parse("2026-11-02T09:00:00Z"));
        existing.setLastSeen(Instant.parse("2026-11-02T09:00:00Z"));
        existing.setFirstSeenBatchSequence(1);
        existing.setLastSeenBatchSequence(1);

        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.findByFingerprint(fingerprint)).thenReturn(List.of(existing));
        when(issueRepo.save(any(Issue.class))).thenAnswer(inv -> inv.getArgument(0));
        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.save(any(CrashReport.class))).thenAnswer(inv -> inv.getArgument(0));

        IssueGroupingService grouping = groupingWith(issueRepo, crashRepo);
        Issue result = grouping.group(report("r_new", trace), batch(2));

        assertEquals(existing.getId(), result.getId());
        assertEquals(4, result.getTotalReports());
        assertEquals(2, result.getLastSeenBatchSequence());

        ArgumentCaptor<CrashReport> captor = ArgumentCaptor.forClass(CrashReport.class);
        verify(crashRepo).save(captor.capture());
        assertEquals(existing.getId(), captor.getValue().getIssue().getId());
        assertEquals("r_new", captor.getValue().getReportId());
    }

    @Test
    void unmatchedReportCreatesNewIssueWithTitle() {
        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.findByFingerprint(any(String.class))).thenReturn(List.of());
        when(issueRepo.findAll()).thenReturn(List.of());
        when(issueRepo.save(any(Issue.class))).thenAnswer(inv -> {
            Issue issue = inv.getArgument(0);
            if (issue.getId() == null) {
                issue.setId(UUID.randomUUID());
            }
            return issue;
        });
        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.save(any(CrashReport.class))).thenAnswer(inv -> inv.getArgument(0));

        String trace = "java.lang.IllegalArgumentException: Cannot round NaN value.\n    at com.example.MoodChart.drawAverage(MoodChart.kt:102)";
        IssueGroupingService grouping = groupingWith(issueRepo, crashRepo);
        Issue result = grouping.group(report("r_1", trace), batch(1));

        assertNotNull(result.getId());
        assertTrue(result.getTitle().startsWith("IllegalArgumentException"));
        assertEquals(IssueStatus.NEW, result.getStatus());
        assertEquals(1, result.getTotalReports());
        assertEquals(1, result.getFirstSeenBatchSequence());

        ArgumentCaptor<CrashReport> captor = ArgumentCaptor.forClass(CrashReport.class);
        verify(crashRepo).save(captor.capture());
        assertEquals(result.getId(), captor.getValue().getIssue().getId());
    }

    @Test
    void reportMatchingHistoricalFingerprintJoinsThatIssue() {
        String pastTrace = "java.lang.IllegalArgumentException: Cannot round NaN value.\n    at com.example.MoodChart.drawAverage(MoodChart.kt:102)\n    at com.example.MoodChart.onDraw(MoodChart.kt:61)";
        String newTrace = "java.lang.IllegalArgumentException: Cannot round NaN value.\n    at com.example.MoodChart.calculateAverage(MoodChart.kt:102)\n    at com.example.MoodChart.onDraw(MoodChart.kt:61)";

        Issue existing = new Issue();
        existing.setId(UUID.randomUUID());
        existing.setFingerprint("NullPointerException|something else entirely|com.example.Other.run");
        existing.setStatus(IssueStatus.ONGOING);
        existing.setTotalReports(2);
        existing.setFirstSeen(Instant.parse("2026-11-02T09:00:00Z"));
        existing.setLastSeen(Instant.parse("2026-11-02T09:00:00Z"));
        existing.setFirstSeenBatchSequence(1);
        existing.setLastSeenBatchSequence(1);

        CrashReport pastReport = new CrashReport();
        pastReport.setFingerprint(fingerprintService.fingerprintFor(pastTrace));

        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.findByFingerprint(any(String.class))).thenReturn(List.of());
        when(issueRepo.findAll()).thenReturn(List.of(existing));
        when(issueRepo.save(any(Issue.class))).thenAnswer(inv -> inv.getArgument(0));
        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.save(any(CrashReport.class))).thenAnswer(inv -> inv.getArgument(0));
        when(crashRepo.findByIssue_IdOrderByTimestampAsc(existing.getId())).thenReturn(List.of(pastReport));

        IssueGroupingService grouping = groupingWith(issueRepo, crashRepo);
        Issue result = grouping.group(report("r_new", newTrace), batch(3));

        assertEquals(existing.getId(), result.getId());
        assertEquals(3, result.getTotalReports());
    }

    private IssueGroupingService groupingWith(IssueRepository issueRepo, CrashReportRepository crashRepo) {
        IssueService issueService = new IssueService();
        ReflectionTestUtils.setField(issueService, "issueRepo", issueRepo);
        ReflectionTestUtils.setField(issueService, "crashReportRepo", crashRepo);

        IssueGroupingService grouping = new IssueGroupingService();
        ReflectionTestUtils.setField(grouping, "fingerprintService", fingerprintService);
        ReflectionTestUtils.setField(grouping, "matchingService", new IssueMatchingService());
        ReflectionTestUtils.setField(grouping, "issueRepo", issueRepo);
        ReflectionTestUtils.setField(grouping, "issueService", issueService);
        ReflectionTestUtils.setField(grouping, "crashReportRepo", crashRepo);
        return grouping;
    }

    private ParsedCrashReportDTO report(String reportId, String stackTrace) {
        ParsedCrashReportDTO report = new ParsedCrashReportDTO();
        report.setReportId(reportId);
        report.setTimestamp(Instant.parse("2026-11-09T09:23:00Z"));
        report.setRelease("4.2.0");
        report.setUserId("u_1");
        report.setDevice("Pixel 8");
        report.setCrashed(Boolean.TRUE);
        report.setStackTrace(stackTrace);
        return report;
    }

    private ImportBatch batch(long sequenceNumber) {
        ImportBatch batch = new ImportBatch();
        batch.setId(UUID.randomUUID());
        batch.setSequenceNumber(sequenceNumber);
        return batch;
    }
}
