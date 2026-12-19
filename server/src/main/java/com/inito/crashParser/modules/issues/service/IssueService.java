package com.inito.crashParser.modules.issues.service;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueRepository;
import com.inito.crashParser.modules.issues.IssueStatus;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.model.CrashReport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class IssueService {

    @Autowired
    private IssueRepository issueRepo;

    @Autowired
    private CrashReportRepository crashReportRepo;

    // Creates a brand new issue for a report that matched nothing.
    public Issue createIssue(ParsedCrashReportDTO report, String fingerprint, ImportBatch batch) {
        Issue issue = new Issue();
        issue.setTitle(titleFor(fingerprint));
        issue.setFingerprint(fingerprint);
        issue.setStatus(IssueStatus.NEW);
        issue.setTotalReports(0);
        issue.setFirstSeen(report.getTimestamp());
        issue.setLastSeen(report.getTimestamp());
        issue.setFirstSeenBatchSequence(batch.getSequenceNumber());
        issue.setLastSeenBatchSequence(batch.getSequenceNumber());
        issue.setCreatedAt(Instant.now());
        issue.setUpdatedAt(Instant.now());
        return issueRepo.save(issue);
    }

    // Saves one parsed report as a CrashReport linked to its issue and batch.
    public CrashReport saveReport(ParsedCrashReportDTO report, Issue issue, ImportBatch batch, String fingerprint) {
        CrashReport crashReport = new CrashReport();
        crashReport.setReportId(report.getReportId());
        crashReport.setIssue(issue);
        crashReport.setImportBatch(batch);
        crashReport.setTimestamp(report.getTimestamp());
        crashReport.setRelease(report.getRelease());
        crashReport.setUserId(report.getUserId());
        crashReport.setDevice(report.getDevice());
        crashReport.setCrashed(report.getCrashed());
        crashReport.setStackTrace(report.getStackTrace());
        crashReport.setFingerprint(fingerprint);
        return crashReportRepo.save(crashReport);
    }

    // Updates an issue's counts and seen times after one more report joins it.
    public void updateIssueAfterReport(Issue issue, ParsedCrashReportDTO report, ImportBatch batch) {
        issue.setTotalReports(issue.getTotalReports() + 1);
        if (report.getTimestamp().isBefore(issue.getFirstSeen())) {
            issue.setFirstSeen(report.getTimestamp());
        }
        if (report.getTimestamp().isAfter(issue.getLastSeen())) {
            issue.setLastSeen(report.getTimestamp());
        }
        if (batch.getSequenceNumber() < issue.getFirstSeenBatchSequence()) {
            issue.setFirstSeenBatchSequence(batch.getSequenceNumber());
        }
        issue.setLastSeenBatchSequence(batch.getSequenceNumber());
        issue.setUpdatedAt(Instant.now());
        issueRepo.save(issue);
    }

    // Builds a short readable title from the exception and message in a
    // fingerprint.
    private String titleFor(String fingerprint) {
        String[] parts = fingerprint.split("\\|", -1);
        String exceptions = part(parts, 0);
        String[] types = exceptions.split("\\+");
        String rootException = types.length > 0 ? types[types.length - 1] : "Unknown error";
        String message = part(parts, 1);

        String title = message.isEmpty() ? rootException : rootException + ": " + message;
        if (title.length() > 255) {
            title = title.substring(0, 255);
        }
        return title;
    }

    // Returns one part of a fingerprint, or an empty string if it is missing.
    private String part(String[] parts, int index) {
        return index < parts.length ? parts[index] : "";
    }
}
