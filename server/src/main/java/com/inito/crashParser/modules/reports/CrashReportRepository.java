package com.inito.crashParser.modules.reports;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inito.crashParser.modules.reports.model.CrashReport;

import java.util.List;
import java.util.UUID;

public interface CrashReportRepository extends JpaRepository<CrashReport, UUID> {

    // Checks if a report with this id already exists in the database.
    boolean existsByReportId(String reportId);

    // Returns all saved reports of one issue, in the order they happened.
    List<CrashReport> findByIssue_IdOrderByTimestampAsc(UUID issueId);

    // Checks if an issue has a saved report in one batch sequence.
    boolean existsByIssue_IdAndImportBatch_SequenceNumber(UUID issueId, long sequenceNumber);

    // Counts the saved reports of one issue in one batch sequence.
    long countByIssue_IdAndImportBatch_SequenceNumber(UUID issueId, long sequenceNumber);

    // Counts distinct non-null users of one issue in one batch sequence.
    @Query("select count(distinct c.userId) from CrashReport c where c.issue.id = :issueId and c.importBatch.sequenceNumber = :sequenceNumber and c.userId is not null")
    long countDistinctUsersInBatch(@Param("issueId") UUID issueId, @Param("sequenceNumber") long sequenceNumber);

    // Counts distinct non-null users of one issue across all batches.
    @Query("select count(distinct c.userId) from CrashReport c where c.issue.id = :issueId and c.userId is not null")
    long countDistinctUsersByIssueId(@Param("issueId") UUID issueId);

    // Returns the distinct releases one issue has been seen in, in order.
    @Query("select distinct c.release from CrashReport c where c.issue.id = :issueId order by c.release")
    List<String> findDistinctReleasesByIssueId(@Param("issueId") UUID issueId);

    // Returns one page of an issue's saved reports.
    Page<CrashReport> findByIssue_Id(UUID issueId, Pageable pageable);

    // Returns the first few saved reports of one issue, in the order they happened.
    List<CrashReport> findByIssue_IdOrderByTimestampAsc(UUID issueId, Pageable pageable);
}
