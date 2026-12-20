package com.inito.crashParser.modules.issues.service;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueRepository;
import com.inito.crashParser.modules.issues.IssueStatus;
import com.inito.crashParser.modules.reports.CrashReportRepository;
import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.issues.dto.CrashReportResponseDTO;
import com.inito.crashParser.modules.issues.dto.IssueDetailDTO;
import com.inito.crashParser.modules.issues.dto.IssueResponseDTO;
import com.inito.crashParser.modules.reports.model.CrashReport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class IssueService {

    @Autowired
    private IssueRepository issueRepo;

    @Autowired
    private CrashReportRepository crashReportRepo;

    @Autowired
    private IssuePriorityService priorityService;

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

    // Returns issues ranked by current impact, optionally filtered by one status.
    public List<IssueResponseDTO> listIssues(IssueStatus status) {
        List<Issue> issues = status == null ? issueRepo.findAll() : issueRepo.findByStatus(status);
        priorityService.sortByCurrentImpact(issues);

        long latestSequence = priorityService.currentBatchSequence();
        List<IssueResponseDTO> result = new ArrayList<>();
        for (Issue issue : issues) {
            long affectedUsers = crashReportRepo.countDistinctUsersByIssueId(issue.getId());
            long currentUsers = 0;
            long currentReports = 0;
            if (latestSequence > 0) {
                currentUsers = crashReportRepo.countDistinctUsersInBatch(issue.getId(), latestSequence);
                currentReports = crashReportRepo.countByIssue_IdAndImportBatch_SequenceNumber(issue.getId(), latestSequence);
            }
            result.add(new IssueResponseDTO(issue, affectedUsers, currentUsers, currentReports));
        }
        return result;
    }

    // Returns one issue's full detail with releases, example trace and a page of its reports.
    public Optional<IssueDetailDTO> getIssueDetail(UUID issueId, int page, int size) {
        Optional<Issue> found = issueRepo.findById(issueId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Issue issue = found.get();

        // Clamp paging values so huge or negative inputs cannot overload the server or crash.
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        Page<CrashReport> reportsPage = crashReportRepo.findByIssue_Id(issueId, PageRequest.of(safePage, safeSize));
        List<CrashReportResponseDTO> reports = new ArrayList<>();
        for (CrashReport report : reportsPage.getContent()) {
            reports.add(new CrashReportResponseDTO(report));
        }

        List<CrashReport> firstReports = crashReportRepo.findByIssue_IdOrderByTimestampAsc(issueId, PageRequest.of(0, 1));
        String exampleStackTrace = firstReports.isEmpty() ? null : firstReports.get(0).getStackTrace();

        long affectedUsers = crashReportRepo.countDistinctUsersByIssueId(issueId);
        List<String> releases = crashReportRepo.findDistinctReleasesByIssueId(issueId);
        return Optional.of(new IssueDetailDTO(issue, affectedUsers, releases, exampleStackTrace, reports));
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
        if (title.isBlank()) {
            title = "Unknown error";
        }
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
