package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.ingestion.IngestionRepo;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.issues.dto.IssueDetailDTO;
import com.inito.crashParser.modules.issues.service.IssuePriorityService;
import com.inito.crashParser.modules.issues.service.IssueService;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import com.inito.crashParser.modules.reports.model.CrashReport;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IssueServiceTest {

    @Test
    void listIssuesRanksByCurrentImpactAndShowsLifetimeUsers() {
        Issue active = issue("2026-11-09T10:00:00Z");
        Issue quiet = issue("2026-11-02T10:00:00Z");

        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.countDistinctUsersInBatch(active.getId(), 2L)).thenReturn(3L);
        when(crashRepo.countDistinctUsersInBatch(quiet.getId(), 2L)).thenReturn(0L);
        when(crashRepo.countByIssue_IdAndImportBatch_SequenceNumber(active.getId(), 2L)).thenReturn(4L);
        when(crashRepo.countByIssue_IdAndImportBatch_SequenceNumber(quiet.getId(), 2L)).thenReturn(0L);
        when(crashRepo.countDistinctUsersByIssueId(active.getId())).thenReturn(7L);
        when(crashRepo.countDistinctUsersByIssueId(quiet.getId())).thenReturn(9L);

        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.findAll()).thenReturn(new java.util.ArrayList<>(List.of(quiet, active)));

        IssueService service = serviceWith(issueRepo, crashRepo);

        var result = service.listIssues(null);

        assertEquals(2, result.size());
        assertEquals(active.getId(), result.get(0).getId());
        assertEquals(7L, result.get(0).getAffectedUsers());
        assertEquals(3L, result.get(0).getCurrentBatchUsers());
        assertEquals(4L, result.get(0).getCurrentBatchReports());
    }

    @Test
    void detailIncludesReleasesExampleStackAndReports() {
        Issue issue = issue("2026-11-09T10:00:00Z");
        CrashReport report = new CrashReport();
        report.setId(UUID.randomUUID());
        report.setReportId("r_1");
        report.setStackTrace("java.lang.Exception: boom");
        report.setTimestamp(Instant.parse("2026-11-09T10:00:00Z"));

        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.countDistinctUsersByIssueId(issue.getId())).thenReturn(4L);
        when(crashRepo.findDistinctReleasesByIssueId(issue.getId())).thenReturn(List.of("4.1.0", "4.2.0"));
        when(crashRepo.findByIssue_Id(eq(issue.getId()), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(report)));
        when(crashRepo.findByIssue_IdOrderByTimestampAsc(eq(issue.getId()), any(Pageable.class)))
                .thenReturn(List.of(report));

        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.findById(issue.getId())).thenReturn(Optional.of(issue));

        IssueService service = serviceWith(issueRepo, crashRepo);
        Optional<IssueDetailDTO> result = service.getIssueDetail(issue.getId(), 0, 50);

        assertTrue(result.isPresent());
        assertEquals(4L, result.get().getAffectedUsers());
        assertEquals(List.of("4.1.0", "4.2.0"), result.get().getReleases());
        assertEquals("java.lang.Exception: boom", result.get().getExampleStackTrace());
        assertEquals(1, result.get().getReports().size());
        assertEquals("r_1", result.get().getReports().get(0).getReportId());
    }

    private IssueService serviceWith(IssueRepository issueRepo, CrashReportRepository crashRepo) {
        ImportBatch latest = new ImportBatch();
        latest.setSequenceNumber(2);
        latest.setStatus(ImportStatus.COMPLETED);
        IngestionRepo ingestionRepo = mock(IngestionRepo.class);
        when(ingestionRepo.findTopByStatusOrderBySequenceNumberDesc(ImportStatus.COMPLETED))
                .thenReturn(Optional.of(latest));

        IssuePriorityService priority = new IssuePriorityService();
        ReflectionTestUtils.setField(priority, "crashReportRepo", crashRepo);
        ReflectionTestUtils.setField(priority, "ingestionRepo", ingestionRepo);

        IssueService service = new IssueService();
        ReflectionTestUtils.setField(service, "issueRepo", issueRepo);
        ReflectionTestUtils.setField(service, "crashReportRepo", crashRepo);
        ReflectionTestUtils.setField(service, "priorityService", priority);
        return service;
    }

    private Issue issue(String lastSeen) {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setTitle("Some error");
        issue.setStatus(IssueStatus.QUIET);
        issue.setLastSeen(Instant.parse(lastSeen));
        issue.setFirstSeen(Instant.parse(lastSeen));
        return issue;
    }
}
