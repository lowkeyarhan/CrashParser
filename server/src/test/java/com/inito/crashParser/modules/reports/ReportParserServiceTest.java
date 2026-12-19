package com.inito.crashParser.modules.reports;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;
import com.inito.crashParser.modules.reports.service.ReportParserService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportParserServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void parsesReportsWithMultilineStackTraceAndMissingUser() throws Exception {
        String content = """
                === report r_1 ===
                time: 2026-11-02T09:23:00Z
                release: 4.1.0
                device: Pixel 8 (Android 15)
                crashed: no

                java.lang.IllegalArgumentException: Cannot round NaN value.
                    at kotlin.math.MathKt.roundToInt(MathJVM.kt:1166)
                    at com.example.MoodChart.drawAverage(MoodChart.kt:102)
                === report r_2 ===
                time: 2026-11-02T10:00:00Z
                release: 4.1.0
                user: u_123
                device: iPhone 15
                crashed: yes
                issue_id: should-be-ignored

                java.lang.NullPointerException: boom
                    at com.example.Main.run(Main.kt:10)
                """;
        Path file = tempDir.resolve("week1.txt");
        Files.writeString(file, content);

        List<ParsedCrashReportDTO> reports = new ReportParserService().parse(file);

        assertEquals(2, reports.size());

        ParsedCrashReportDTO first = reports.get(0);
        assertEquals("r_1", first.getReportId());
        assertEquals(Instant.parse("2026-11-02T09:23:00Z"), first.getTimestamp());
        assertEquals("4.1.0", first.getRelease());
        assertNull(first.getUserId());
        assertEquals("Pixel 8 (Android 15)", first.getDevice());
        assertEquals(Boolean.FALSE, first.getCrashed());
        assertTrue(first.getStackTrace().contains("IllegalArgumentException"));
        assertTrue(first.getStackTrace().contains("drawAverage"));

        ParsedCrashReportDTO second = reports.get(1);
        assertEquals("r_2", second.getReportId());
        assertEquals("u_123", second.getUserId());
        assertEquals(Boolean.TRUE, second.getCrashed());
        assertTrue(second.getStackTrace().contains("NullPointerException"));
    }

    @Test
    void exceptionHeaderWithoutBlankLineStaysInStackTrace() throws Exception {
        String content = """
                === report r_9 ===
                time: 2026-11-02T09:23:00Z
                release: 4.1.0
                device: Pixel 8
                crashed: yes
                CustomException: broken thing
                    at com.example.Main.run(Main.kt:10)
                """;
        Path file = tempDir.resolve("week1.txt");
        Files.writeString(file, content);

        List<ParsedCrashReportDTO> reports = new ReportParserService().parse(file);

        assertEquals(1, reports.size());
        assertTrue(reports.get(0).getStackTrace().contains("CustomException: broken thing"));
        assertTrue(reports.get(0).getStackTrace().contains("com.example.Main.run"));
    }
}
