package com.inito.crashParser.modules.reports.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.inito.crashParser.modules.reports.CrashReportRepository;

import java.util.Set;

@Service
public class DeduplicationService {

    @Autowired
    private CrashReportRepository repo;

    // Checks if this report id was already processed, in this file or an earlier
    // one.
    public boolean isDuplicate(String reportId, Set<String> seenInCurrentFile) {
        if (seenInCurrentFile.contains(reportId)) {
            return true;
        }
        return repo.existsByReportId(reportId);
    }
}
