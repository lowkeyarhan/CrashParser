package com.inito.crashParser.modules.issues.service;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueRepository;
import com.inito.crashParser.modules.issues.IssueStatus;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class IssueStatusService {

    @Autowired
    private IssueRepository issueRepo;

    @Autowired
    private CrashReportRepository crashReportRepo;

    // Recalculates every issue's status after one whole batch has finished.
    public void updateAllStatuses(ImportBatch currentBatch, Long previousCompletedSequence) {
        for (Issue issue : issueRepo.findAll()) {
            issue.setStatus(statusFor(issue, currentBatch.getSequenceNumber(), previousCompletedSequence));
            issue.setUpdatedAt(Instant.now());
            issueRepo.save(issue);
        }
    }

    // Decides one issue's new status from where it appeared across batches.
    private IssueStatus statusFor(Issue issue, long currentSequence, Long previousCompletedSequence) {
        boolean inCurrent = issue.getLastSeenBatchSequence() == currentSequence;
        if (!inCurrent) {
            return IssueStatus.QUIET;
        }
        if (issue.getFirstSeenBatchSequence() == currentSequence) {
            return IssueStatus.NEW;
        }
        if (previousCompletedSequence != null
                && crashReportRepo.existsByIssue_IdAndImportBatch_SequenceNumber(issue.getId(),
                        previousCompletedSequence)) {
            return IssueStatus.ONGOING;
        }
        return IssueStatus.BACK;
    }
}
