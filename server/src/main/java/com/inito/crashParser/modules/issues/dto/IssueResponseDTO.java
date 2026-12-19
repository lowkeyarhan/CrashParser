package com.inito.crashParser.modules.issues.dto;

import com.inito.crashParser.modules.issues.Issue;
import com.inito.crashParser.modules.issues.IssueStatus;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public class IssueResponseDTO {

    private final UUID id;
    private final String title;
    private final IssueStatus status;
    private final long totalReports;
    private final long affectedUsers;
    private final long currentBatchUsers;
    private final long currentBatchReports;
    private final Instant firstSeen;
    private final Instant lastSeen;

    // Copies the issue fields plus the user and report counts for the response.
    public IssueResponseDTO(Issue issue, long affectedUsers, long currentBatchUsers, long currentBatchReports) {
        this.id = issue.getId();
        this.title = issue.getTitle();
        this.status = issue.getStatus();
        this.totalReports = issue.getTotalReports();
        this.affectedUsers = affectedUsers;
        this.currentBatchUsers = currentBatchUsers;
        this.currentBatchReports = currentBatchReports;
        this.firstSeen = issue.getFirstSeen();
        this.lastSeen = issue.getLastSeen();
    }
}
