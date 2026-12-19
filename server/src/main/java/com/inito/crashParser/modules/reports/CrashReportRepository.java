package com.inito.crashParser.modules.reports;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CrashReportRepository extends JpaRepository<CrashReport, UUID> {

    boolean existsByReportId(String reportId);
}
