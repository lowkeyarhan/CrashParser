package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.service.IssueStatusService;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IssueStatusServiceTest {

    @Test
    void transitionsNewOngoingQuietAndBack() {
        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        IssueRepository issueRepo = mock(IssueRepository.class);
        when(issueRepo.save(any(Issue.class))).thenAnswer(inv -> inv.getArgument(0));

        Issue newIssue = issue(2, 2);
        Issue ongoingIssue = issue(1, 2);
        Issue backIssue = issue(1, 2);
        Issue quietIssue = issue(1, 1);

        UUID ongoingId = ongoingIssue.getId();
        when(crashRepo.existsByIssue_IdAndImportBatch_SequenceNumber(ongoingId, 1L)).thenReturn(true);
        when(crashRepo.existsByIssue_IdAndImportBatch_SequenceNumber(backIssue.getId(), 1L)).thenReturn(false);
        when(issueRepo.findAll()).thenReturn(List.of(newIssue, ongoingIssue, backIssue, quietIssue));

        IssueStatusService service = new IssueStatusService();
        ReflectionTestUtils.setField(service, "issueRepo", issueRepo);
        ReflectionTestUtils.setField(service, "crashReportRepo", crashRepo);

        ImportBatch current = new ImportBatch();
        current.setSequenceNumber(2);
        service.updateAllStatuses(current, 1L);

        assertEquals(IssueStatus.NEW, newIssue.getStatus());
        assertEquals(IssueStatus.ONGOING, ongoingIssue.getStatus());
        assertEquals(IssueStatus.BACK, backIssue.getStatus());
        assertEquals(IssueStatus.QUIET, quietIssue.getStatus());
    }

    private Issue issue(long firstSequence, long lastSequence) {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setFirstSeenBatchSequence(firstSequence);
        issue.setLastSeenBatchSequence(lastSequence);
        issue.setStatus(IssueStatus.NEW);
        return issue;
    }
}
