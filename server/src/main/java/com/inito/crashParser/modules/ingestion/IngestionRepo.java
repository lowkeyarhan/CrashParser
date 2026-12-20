package com.inito.crashParser.modules.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IngestionRepo extends JpaRepository<ImportBatch, UUID> {

    // Returns the highest sequence number used so far, or 0 if none.
    @Query("select coalesce(max(b.sequenceNumber), 0) from ImportBatch b")
    long findMaxSequenceNumber();

    // Returns all batches ordered by sequence number, newest first.
    List<ImportBatch> findAllByOrderBySequenceNumberDesc();

    // Returns the most recent batch with the given status, if there is one.
    Optional<ImportBatch> findTopByStatusOrderBySequenceNumberDesc(ImportStatus status);

    // Returns the latest completed batch before the given sequence number.
    Optional<ImportBatch> findTopByStatusAndSequenceNumberLessThanOrderBySequenceNumberDesc(ImportStatus status,
            long sequenceNumber);

    // Checks if any batch is still waiting or being processed.
    boolean existsByStatusIn(List<ImportStatus> statuses);
}
