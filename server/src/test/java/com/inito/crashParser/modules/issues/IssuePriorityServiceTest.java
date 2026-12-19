package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.ingestion.IngestionRepo;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.issues.service.IssuePriorityService;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IssuePriorityServiceTest {

    @Test
    void currentImpactBeatsLifetimeTotals() {
        Issue activeBig = issue("2026-11-09T10:00:00Z");
        Issue activeSmall = issue("2026-11-09T11:00:00Z");
        Issue quietOld = issue("2026-11-02T10:00:00Z");

        CrashReportRepository crashRepo = mock(CrashReportRepository.class);
        when(crashRepo.countDistinctUsersInBatch(activeBig.getId(), 2L)).thenReturn(5L);
        when(crashRepo.countDistinctUsersInBatch(activeSmall.getId(), 2L)).thenReturn(1L);
        when(crashRepo.countDistinctUsersInBatch(quietOld.getId(), 2L)).thenReturn(0L);
        when(crashRepo.countByIssue_IdAndImportBatch_SequenceNumber(activeBig.getId(), 2L)).thenReturn(2L);
        when(crashRepo.countByIssue_IdAndImportBatch_SequenceNumber(activeSmall.getId(), 2L)).thenReturn(10L);
        when(crashRepo.countByIssue_IdAndImportBatch_SequenceNumber(quietOld.getId(), 2L)).thenReturn(0L);

        ImportBatch latest = new ImportBatch();
        latest.setSequenceNumber(2);
        latest.setStatus(ImportStatus.COMPLETED);
        IngestionRepo ingestionRepo = mock(IngestionRepo.class);
        when(ingestionRepo.findTopByStatusOrderBySequenceNumberDesc(ImportStatus.COMPLETED))
                .thenReturn(Optional.of(latest));

        IssuePriorityService service = new IssuePriorityService();
        ReflectionTestUtils.setField(service, "crashReportRepo", crashRepo);
        ReflectionTestUtils.setField(service, "ingestionRepo", ingestionRepo);

        List<Issue> issues = new ArrayList<>(List.of(quietOld, activeSmall, activeBig));
        service.sortByCurrentImpact(issues);

        assertEquals(List.of(activeBig, activeSmall, quietOld), issues);
    }

    private Issue issue(String lastSeen) {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setLastSeen(Instant.parse(lastSeen));
        return issue;
    }
}
