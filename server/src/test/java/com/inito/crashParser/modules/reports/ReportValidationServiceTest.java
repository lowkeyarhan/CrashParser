package com.inito.crashParser.modules.reports;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.service.ReportValidationService;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ReportValidationServiceTest {

    private final ReportValidationService service = validationService();

    private ReportValidationService validationService() {
        ReportValidationService validationService = new ReportValidationService();
        ReflectionTestUtils.setField(validationService, "validator",
                Validation.buildDefaultValidatorFactory().getValidator());
        return validationService;
    }

    @Test
    void acceptsCrashedNoWithoutUser() {
        ParsedCrashReportDTO report = validReport();
        report.setCrashed(Boolean.FALSE);
        report.setUserId(null);

        assertTrue(service.isValid(report));
    }

    @Test
    void rejectsMissingRelease() {
        ParsedCrashReportDTO report = validReport();
        report.setRelease(null);

        assertFalse(service.isValid(report));
    }

    @Test
    void rejectsBlankStackTrace() {
        ParsedCrashReportDTO report = validReport();
        report.setStackTrace("   ");

        assertFalse(service.isValid(report));
    }

    @Test
    void rejectsMissingCrashedFlag() {
        ParsedCrashReportDTO report = validReport();
        report.setCrashed(null);

        assertFalse(service.isValid(report));
    }

    private ParsedCrashReportDTO validReport() {
        ParsedCrashReportDTO report = new ParsedCrashReportDTO();
        report.setReportId("r_1");
        report.setTimestamp(Instant.parse("2026-11-02T09:23:00Z"));
        report.setRelease("4.1.0");
        report.setUserId("u_1");
        report.setDevice("Pixel 8");
        report.setCrashed(Boolean.TRUE);
        report.setStackTrace("java.lang.Exception: boom");
        return report;
    }
}
