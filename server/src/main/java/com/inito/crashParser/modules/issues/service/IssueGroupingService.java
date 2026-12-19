package com.inito.crashParser.modules.issues.service;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueRepository;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class IssueGroupingService {

    @Autowired
    private StackTraceFingerprintService fingerprintService;

    @Autowired
    private IssueMatchingService matchingService;

    @Autowired
    private IssueRepository issueRepo;

    @Autowired
    private IssueService issueService;

    // Assigns one report to a matching issue, or creates a new issue for it.
    public Issue group(ParsedCrashReportDTO report, ImportBatch batch) {
        String fingerprint = fingerprintService.fingerprintFor(report.getStackTrace());

        Issue issue = findMatchingIssue(fingerprint);
        if (issue == null) {
            issue = issueService.createIssue(report, fingerprint, batch);
        }

        issueService.saveReport(report, issue, batch, fingerprint);
        issueService.updateIssueAfterReport(issue, report, batch);
        return issue;
    }

    // Finds the best matching existing issue, or null if nothing is similar enough.
    private Issue findMatchingIssue(String fingerprint) {
        List<Issue> exactMatches = issueRepo.findByFingerprint(fingerprint);
        if (!exactMatches.isEmpty()) {
            return exactMatches.get(0);
        }

        Issue bestIssue = null;
        int bestScore = 0;
        for (Issue candidate : issueRepo.findAll()) {
            if (candidate.getFingerprint() == null) {
                continue;
            }
            int score = matchingService.similarity(fingerprint, candidate.getFingerprint());
            if (score > bestScore) {
                bestScore = score;
                bestIssue = candidate;
            }
        }

        if (bestIssue != null && matchingService.isMatch(fingerprint, bestIssue.getFingerprint())) {
            return bestIssue;
        }
        return null;
    }
}
