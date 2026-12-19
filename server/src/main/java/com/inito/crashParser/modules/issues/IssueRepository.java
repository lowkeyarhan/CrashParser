package com.inito.crashParser.modules.issues;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IssueRepository extends JpaRepository<Issue, UUID> {

    // Finds issues whose stored fingerprint matches exactly.
    List<Issue> findByFingerprint(String fingerprint);

    // Finds all issues with one status.
    List<Issue> findByStatus(IssueStatus status);
}
