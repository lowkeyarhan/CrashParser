package com.inito.crashParser.modules.issues.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class StackTraceFingerprintService {

    // Builds one normalized fingerprint string from a raw stack trace.
    public String fingerprintFor(String stackTrace) {
        List<String> exceptions = new ArrayList<>();
        List<String> frames = new ArrayList<>();
        List<String> appFrames = new ArrayList<>();
        String message = "";

        String[] lines = stackTrace.split("\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("at ")) {
                String frame = extractFrame(line);
                frames.add(frame);
                if (!isFrameworkFrame(frame)) {
                    appFrames.add(frame);
                }
            } else if (line.startsWith("Caused by:")) {
                String header = line.substring("Caused by:".length()).trim();
                String type = exceptionType(header);
                if (!exceptions.contains(type)) {
                    exceptions.add(type);
                }
                if (message.isEmpty()) {
                    message = exceptionMessage(header);
                }
            } else if (exceptions.isEmpty()) {
                exceptions.add(exceptionType(line));
                message = exceptionMessage(line);
            }
        }

        List<String> chosenFrames = appFrames.isEmpty() ? frames : appFrames;
        return join(exceptions, "+") + "|" + message + "|" + join(chosenFrames, ";");
    }

    // Cuts the "(File.kt:123)" part off a frame line, leaving class and method.
    private String extractFrame(String line) {
        int openIndex = line.indexOf('(');
        String frame = openIndex >= 0 ? line.substring(0, openIndex) : line;
        return frame.trim().substring(3).trim();
    }

    // Returns the simple exception type name from an exception header line.
    private String exceptionType(String header) {
        int colonIndex = header.indexOf(':');
        String type = colonIndex >= 0 ? header.substring(0, colonIndex) : header;
        type = type.trim();
        int dotIndex = type.lastIndexOf('.');
        return dotIndex >= 0 ? type.substring(dotIndex + 1) : type;
    }

    // Returns the normalized message part after the exception type colon.
    private String exceptionMessage(String header) {
        int colonIndex = header.indexOf(':');
        if (colonIndex < 0) {
            return "";
        }
        return normalizeMessage(header.substring(colonIndex + 1));
    }

    // Lowercases text, replaces number runs with #, and collapses spaces.
    private String normalizeMessage(String message) {
        StringBuilder result = new StringBuilder();
        boolean lastWasDigit = false;
        boolean lastWasSpace = false;
        for (char c : message.toLowerCase().toCharArray()) {
            if (Character.isDigit(c)) {
                if (!lastWasDigit) {
                    result.append('#');
                }
                lastWasDigit = true;
                lastWasSpace = false;
            } else if (Character.isWhitespace(c)) {
                if (!lastWasSpace && result.length() > 0) {
                    result.append(' ');
                }
                lastWasSpace = true;
                lastWasDigit = false;
            } else {
                result.append(c);
                lastWasDigit = false;
                lastWasSpace = false;
            }
        }
        return result.toString().trim();
    }

    // Checks if a frame belongs to the framework instead of the app itself.
    private boolean isFrameworkFrame(String frame) {
        String[] prefixes = { "java.", "javax.", "kotlin.", "android.", "androidx.", "sun.", "jdk.", "com.sun." };
        for (String prefix : prefixes) {
            if (frame.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    // Joins text parts with a separator between them.
    private String join(List<String> parts, String separator) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                result.append(separator);
            }
            result.append(parts.get(i));
        }
        return result.toString();
    }
}
