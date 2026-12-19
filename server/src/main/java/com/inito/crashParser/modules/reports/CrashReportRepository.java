package com.inito.crashParser.modules.reports;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inito.crashParser.modules.reports.model.CrashReport;

import java.util.List;
import java.util.UUID;

public interface CrashReportRepository extends JpaRepository<CrashReport, UUID> {

    // Checks if a report with this id already exists in the database.
    boolean existsByReportId(String reportId);

    // Returns all saved reports of one issue, in the order they happened.
    List<CrashReport> findByIssue_IdOrderByTimestampAsc(UUID issueId);
}
