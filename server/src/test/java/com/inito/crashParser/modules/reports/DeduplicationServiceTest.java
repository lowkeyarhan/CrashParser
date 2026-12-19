package com.inito.crashParser.modules.reports;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.inito.crashParser.modules.reports.service.DeduplicationService;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeduplicationServiceTest {

    @Test
    void duplicateWhenSeenInCurrentFile() {
        DeduplicationService service = serviceWithRepo(mock(CrashReportRepository.class));
        Set<String> seen = new HashSet<>();
        seen.add("r_1");

        assertTrue(service.isDuplicate("r_1", seen));
    }

    @Test
    void duplicateWhenAlreadyInDatabase() {
        CrashReportRepository repo = mock(CrashReportRepository.class);
        when(repo.existsByReportId("r_old")).thenReturn(true);
        DeduplicationService service = serviceWithRepo(repo);

        assertTrue(service.isDuplicate("r_old", new HashSet<>()));
    }

    @Test
    void notDuplicateWhenNew() {
        CrashReportRepository repo = mock(CrashReportRepository.class);
        when(repo.existsByReportId("r_new")).thenReturn(false);
        DeduplicationService service = serviceWithRepo(repo);

        assertFalse(service.isDuplicate("r_new", new HashSet<>()));
    }

    private DeduplicationService serviceWithRepo(CrashReportRepository repo) {
        DeduplicationService service = new DeduplicationService();
        ReflectionTestUtils.setField(service, "repo", repo);
        return service;
    }
}
