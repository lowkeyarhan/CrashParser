package com.inito.crashParser.modules.reports;

import org.springframework.stereotype.Service;

@Service
public class ReportValidationService {

    public boolean isValid(ParsedCrashReportDTO report) {
        if (isBlank(report.getReportId())) {
            return false;
        }
        if (report.getTimestamp() == null) {
            return false;
        }
        if (isBlank(report.getRelease())) {
            return false;
        }
        if (isBlank(report.getDevice())) {
            return false;
        }
        if (report.getCrashed() == null) {
            return false;
        }
        if (isBlank(report.getStackTrace())) {
            return false;
        }
        return true;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
