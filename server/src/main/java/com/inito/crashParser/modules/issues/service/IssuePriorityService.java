package com.inito.crashParser.modules.issues.service;

import com.inito.crashParser.modules.ingestion.IngestionRepo;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class IssuePriorityService {

    @Autowired
    private CrashReportRepository crashReportRepo;

    @Autowired
    private IngestionRepo ingestionRepo;

    // Returns the sequence of the latest completed batch, or 0 if there is none.
    public long currentBatchSequence() {
        Optional<ImportBatch> latest = ingestionRepo.findTopByStatusOrderBySequenceNumberDesc(ImportStatus.COMPLETED);
        if (latest.isEmpty()) {
            return 0;
        }
        return latest.get().getSequenceNumber();
    }

    // Sorts issues in place so the ones hurting most people right now come first.
    public void sortByCurrentImpact(List<Issue> issues) {
        long latestSequence = currentBatchSequence();

        Map<UUID, Long> usersNow = new HashMap<>();
        Map<UUID, Long> reportsNow = new HashMap<>();
        for (Issue issue : issues) {
            if (latestSequence > 0) {
                usersNow.put(issue.getId(), crashReportRepo.countDistinctUsersInBatch(issue.getId(), latestSequence));
                reportsNow.put(issue.getId(),
                        crashReportRepo.countByIssue_IdAndImportBatch_SequenceNumber(issue.getId(), latestSequence));
            } else {
                usersNow.put(issue.getId(), 0L);
                reportsNow.put(issue.getId(), 0L);
            }
        }

        for (int i = 0; i < issues.size(); i++) {
            for (int j = i + 1; j < issues.size(); j++) {
                if (comesFirst(issues.get(j), issues.get(i), usersNow, reportsNow)) {
                    Issue temp = issues.get(i);
                    issues.set(i, issues.get(j));
                    issues.set(j, temp);
                }
            }
        }
    }

    // Checks if issue a should be ranked before issue b.
    private boolean comesFirst(Issue a, Issue b, Map<UUID, Long> usersNow, Map<UUID, Long> reportsNow) {
        if (!usersNow.get(a.getId()).equals(usersNow.get(b.getId()))) {
            return usersNow.get(a.getId()) > usersNow.get(b.getId());
        }
        if (!reportsNow.get(a.getId()).equals(reportsNow.get(b.getId()))) {
            return reportsNow.get(a.getId()) > reportsNow.get(b.getId());
        }
        return a.getLastSeen().isAfter(b.getLastSeen());
    }
}
