package com.inito.crashParser.modules.issues.service;

import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
public class IssueMatchingService {

    private static final int MATCH_THRESHOLD = 70;

    // Returns a similarity score from 0 to 100 for two fingerprints.
    public int similarity(String fingerprintA, String fingerprintB) {
        if (fingerprintA.equals(fingerprintB)) {
            return 100;
        }

        String[] partsA = fingerprintA.split("\\|", -1);
        String[] partsB = fingerprintB.split("\\|", -1);

        int score = 0;
        if (exceptionsMatch(part(partsA, 0), part(partsB, 0))) {
            score = score + 40;
        }
        score = score + messageSimilarity(part(partsA, 1), part(partsB, 1)) * 20 / 100;
        score = score + frameSimilarity(part(partsA, 2), part(partsB, 2)) * 40 / 100;
        return score;
    }

    // Returns true when the similarity score reaches the match threshold.
    public boolean isMatch(String fingerprintA, String fingerprintB) {
        return similarity(fingerprintA, fingerprintB) >= MATCH_THRESHOLD;
    }

    // Returns one part of a fingerprint, or an empty string if it is missing.
    private String part(String[] parts, int index) {
        return index < parts.length ? parts[index] : "";
    }

    // Checks if both fingerprints share at least one exception type.
    private boolean exceptionsMatch(String exceptionsA, String exceptionsB) {
        String[] typesA = exceptionsA.split("\\+");
        String[] typesB = exceptionsB.split("\\+");
        for (String typeA : typesA) {
            for (String typeB : typesB) {
                if (typeA.equals(typeB)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Returns how similar the two messages are, as a score from 0 to 100.
    private int messageSimilarity(String messageA, String messageB) {
        if (messageA.isEmpty() && messageB.isEmpty()) {
            return 100;
        }
        if (messageA.isEmpty() || messageB.isEmpty()) {
            return 0;
        }
        if (messageA.equals(messageB)) {
            return 100;
        }
        return overlapScore(wordsOf(messageA, " "), wordsOf(messageB, " "));
    }

    // Returns how similar the two frame lists are, as a score from 0 to 100.
    private int frameSimilarity(String framesA, String framesB) {
        if (framesA.isEmpty() && framesB.isEmpty()) {
            return 100;
        }
        if (framesA.isEmpty() || framesB.isEmpty()) {
            return 0;
        }
        return overlapScore(wordsOf(framesA, ";"), wordsOf(framesB, ";"));
    }

    // Returns the shared-words score: common items divided by all items.
    private int overlapScore(Set<String> setA, Set<String> setB) {
        int common = 0;
        for (String item : setA) {
            if (setB.contains(item)) {
                common = common + 1;
            }
        }
        int total = setA.size() + setB.size() - common;
        if (total == 0) {
            return 100;
        }
        return common * 100 / total;
    }

    // Splits a joined string into a set of its parts.
    private Set<String> wordsOf(String text, String separator) {
        Set<String> words = new HashSet<>();
        String[] parts = text.split(separator);
        for (String part : parts) {
            if (!part.isEmpty()) {
                words.add(part);
            }
        }
        return words;
    }
}
