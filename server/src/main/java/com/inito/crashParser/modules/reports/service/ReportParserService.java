package com.inito.crashParser.modules.reports.service;

import org.springframework.stereotype.Service;

import com.inito.crashParser.modules.reports.dto.ParsedCrashReportDTO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Service
public class ReportParserService {

    // Reads the file line by line and splits it into individual parsed reports.
    public List<ParsedCrashReportDTO> parse(Path filePath) throws IOException {
        List<ParsedCrashReportDTO> reports = new ArrayList<>();
        ParsedCrashReportDTO current = null;
        StringBuilder stackTrace = new StringBuilder();
        boolean inStackTrace = false;

        try (Stream<String> lines = Files.lines(filePath)) {
            for (String line : (Iterable<String>) lines::iterator) {
                if (line.trim().startsWith("=== report")) {
                    if (current != null) {
                        finishReport(current, stackTrace);
                        reports.add(current);
                    }
                    current = new ParsedCrashReportDTO();
                    current.setReportId(extractReportId(line));
                    stackTrace = new StringBuilder();
                    inStackTrace = false;
                } else if (current == null) {
                    continue;
                } else if (!inStackTrace && !line.isBlank() && isFieldLine(line)) {
                    setField(current, line);
                } else {
                    inStackTrace = true;
                    stackTrace.append(line).append("\n");
                }
            }
        }

        if (current != null) {
            finishReport(current, stackTrace);
            reports.add(current);
        }

        return reports;
    }

    // Copies the collected stack trace lines onto the report.
    private void finishReport(ParsedCrashReportDTO report, StringBuilder stackTrace) {
        report.setStackTrace(stackTrace.toString().trim());
    }

    // Pulls the report id out of a header line like === report r_1 ===.
    private String extractReportId(String headerLine) {
        String line = headerLine.trim().replace("=", " ").trim();
        if (line.startsWith("report")) {
            line = line.substring("report".length()).trim();
        }
        if (line.isEmpty()) {
            return "";
        }
        return line.split("\\s+")[0];
    }

    // Checks if a line is a metadata field (key: value) instead of stack trace.
    private boolean isFieldLine(String line) {
        if (line.startsWith(" ") || line.startsWith("\t")) {
            return false;
        }
        int colonIndex = line.indexOf(':');
        if (colonIndex <= 0) {
            return false;
        }
        String key = line.substring(0, colonIndex).trim();
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (!Character.isLowerCase(c) && c != '_' && !Character.isDigit(c)) {
                return false;
            }
        }
        return !key.isEmpty() && Character.isLowerCase(key.charAt(0));
    }

    // Reads one metadata line and stores its value on the report.
    private void setField(ParsedCrashReportDTO report, String line) {
        int colonIndex = line.indexOf(':');
        String key = line.substring(0, colonIndex).trim();
        String value = line.substring(colonIndex + 1).trim();

        if (key.equals("time")) {
            try {
                report.setTimestamp(Instant.parse(value));
            } catch (Exception e) {
                report.setTimestamp(null);
            }
        } else if (key.equals("release")) {
            report.setRelease(value);
        } else if (key.equals("user")) {
            report.setUserId(value);
        } else if (key.equals("device")) {
            report.setDevice(value);
        } else if (key.equals("crashed")) {
            if (value.equalsIgnoreCase("yes")) {
                report.setCrashed(Boolean.TRUE);
            } else if (value.equalsIgnoreCase("no")) {
                report.setCrashed(Boolean.FALSE);
            } else {
                report.setCrashed(null);
            }
        }
    }
}
