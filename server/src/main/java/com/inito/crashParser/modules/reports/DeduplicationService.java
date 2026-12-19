package com.inito.crashParser.modules.reports;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class DeduplicationService {

    @Autowired
    private CrashReportRepository repo;

    public boolean isDuplicate(String reportId, Set<String> seenInCurrentFile) {
        if (seenInCurrentFile.contains(reportId)) {
            return true;
        }
        return repo.existsByReportId(reportId);
    }
}
