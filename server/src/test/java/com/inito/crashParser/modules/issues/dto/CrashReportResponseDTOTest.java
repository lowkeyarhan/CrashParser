package com.inito.crashParser.modules.issues.dto;

import com.inito.crashParser.modules.reports.model.CrashReport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrashReportResponseDTOTest {

    @Test
    void masksUserIdButKeepsItNullWhenMissing() {
        CrashReport report = new CrashReport();
        report.setReportId("r_1");
        report.setUserId("u_93961");

        assertEquals("u_***", new CrashReportResponseDTO(report).getUserId());

        report.setUserId(null);
        assertNull(new CrashReportResponseDTO(report).getUserId());
    }
}
