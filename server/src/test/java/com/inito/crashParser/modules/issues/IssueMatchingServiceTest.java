package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.issues.service.IssueMatchingService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IssueMatchingServiceTest {

    private final IssueMatchingService service = new IssueMatchingService();

    @Test
    void identicalFingerprintsScore100() {
        String fingerprint = "IllegalArgumentException|cannot round nan value.|com.example.MoodChart.drawAverage;com.example.MoodChart.onDraw";

        assertEquals(100, service.similarity(fingerprint, fingerprint));
        assertTrue(service.isMatch(fingerprint, fingerprint));
    }

    @Test
    void renamedMethodStillMatches() {
        String a = "IllegalArgumentException|cannot round nan value.|com.example.MoodChart.drawAverage;com.example.MoodChart.onDraw";
        String b = "IllegalArgumentException|cannot round nan value.|com.example.MoodChart.calculateAverage;com.example.MoodChart.onDraw";

        assertTrue(service.isMatch(a, b));
    }

    @Test
    void wrappedExceptionStillMatchesByCause() {
        String a = "IllegalArgumentException|cannot round nan value.|com.example.MoodChart.drawAverage;com.example.MoodChart.onDraw";
        String b = "IllegalStateException+IllegalArgumentException|cannot round nan value.|com.example.MoodChart.drawAverage;com.example.MoodChart.onDraw";

        assertTrue(service.isMatch(a, b));
    }

    @Test
    void differentBugDoesNotMatch() {
        String a = "IllegalArgumentException|cannot round nan value.|com.example.MoodChart.drawAverage;com.example.MoodChart.onDraw";
        String b = "NullPointerException|user is null|com.example.Login.open;com.example.Login.submit";

        assertFalse(service.isMatch(a, b));
    }
}
