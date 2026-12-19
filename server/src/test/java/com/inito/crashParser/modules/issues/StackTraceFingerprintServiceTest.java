package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.issues.service.StackTraceFingerprintService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StackTraceFingerprintServiceTest {

    private final StackTraceFingerprintService service = new StackTraceFingerprintService();

    @Test
    void lineNumberChangesGiveSameFingerprint() {
        String a = """
                java.lang.IllegalArgumentException: Cannot round NaN value.
                    at com.example.MoodChart.drawAverage(MoodChart.kt:102)
                    at com.example.MoodChart.onDraw(MoodChart.kt:61)
                """;
        String b = """
                java.lang.IllegalArgumentException: Cannot round NaN value.
                    at com.example.MoodChart.drawAverage(MoodChart.kt:145)
                    at com.example.MoodChart.onDraw(MoodChart.kt:61)
                """;

        assertEquals(service.fingerprintFor(a), service.fingerprintFor(b));
    }

    @Test
    void changingNumbersInMessageGiveSameFingerprint() {
        String a = "java.lang.IllegalStateException: user 42 has no data\n    at com.example.Home.load(Home.kt:10)";
        String b = "java.lang.IllegalStateException: user 9876 has no data\n    at com.example.Home.load(Home.kt:99)";

        assertEquals(service.fingerprintFor(a), service.fingerprintFor(b));
    }

    @Test
    void frameworkFramesAreRemoved() {
        String trace = """
                java.lang.NullPointerException: boom
                    at com.example.Home.load(Home.kt:10)
                    at java.lang.Thread.run(Thread.java:1589)
                """;

        String fingerprint = service.fingerprintFor(trace);

        assertTrue(fingerprint.contains("com.example.Home.load"));
        assertFalse(fingerprint.contains("java.lang.Thread"));
        assertTrue(fingerprint.startsWith("NullPointerException|boom|"));
    }
}
