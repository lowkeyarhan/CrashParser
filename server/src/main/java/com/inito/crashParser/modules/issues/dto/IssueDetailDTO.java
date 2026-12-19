package com.inito.crashParser.modules.issues.dto;

import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueStatus;
import lombok.Getter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
public class IssueDetailDTO {

    private final UUID id;
    private final String title;
    private final IssueStatus status;
    private final long totalReports;
    private final long affectedUsers;
    private final Instant firstSeen;
    private final Instant lastSeen;
    private final List<String> releases;
    private final String exampleStackTrace;
    private final List<CrashReportResponseDTO> reports;

    // Copies the issue fields plus its releases, example trace and reports.
    public IssueDetailDTO(Issue issue, long affectedUsers, List<String> releases,
                          String exampleStackTrace, List<CrashReportResponseDTO> reports) {
        this.id = issue.getId();
        this.title = issue.getTitle();
        this.status = issue.getStatus();
        this.totalReports = issue.getTotalReports();
        this.affectedUsers = affectedUsers;
        this.firstSeen = issue.getFirstSeen();
        this.lastSeen = issue.getLastSeen();
        this.releases = releases;
        this.exampleStackTrace = exampleStackTrace;
        this.reports = reports;
    }
}
