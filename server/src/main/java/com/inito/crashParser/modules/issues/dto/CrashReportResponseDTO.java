package com.inito.crashParser.modules.issues.dto;

import com.inito.crashParser.modules.reports.model.CrashReport;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
public class CrashReportResponseDTO {

    private final UUID id;
    private final String reportId;
    private final Instant timestamp;
    private final String release;
    private final String userId;
    private final String device;
    private final boolean crashed;
    private final String stackTrace;
    private final String fingerprint;

    // Copies the fields of one saved crash report for the response.
    public CrashReportResponseDTO(CrashReport report) {
        this.id = report.getId();
        this.reportId = report.getReportId();
        this.timestamp = report.getTimestamp();
        this.release = report.getRelease();
        this.userId = maskUserId(report.getUserId());
        this.device = report.getDevice();
        this.crashed = report.isCrashed();
        this.stackTrace = report.getStackTrace();
        this.fingerprint = report.getFingerprint();
    }

    // Hides most of the user identifier from API clients; counts still use the full
    // id in the database.
    private static String maskUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        if (userId.length() <= 2) {
            return "***";
        }
        return userId.substring(0, 2) + "***";
    }
}
