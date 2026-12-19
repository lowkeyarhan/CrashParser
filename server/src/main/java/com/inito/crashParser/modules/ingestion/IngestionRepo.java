package com.inito.crashParser.modules.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;

import java.util.List;
import java.util.UUID;

public interface IngestionRepo extends JpaRepository<ImportBatch, UUID> {

    // Returns the highest sequence number used so far, or 0 if none.
    @Query("select coalesce(max(b.sequenceNumber), 0) from ImportBatch b")
    long findMaxSequenceNumber();

    // Returns all batches ordered by sequence number, newest first.
    List<ImportBatch> findAllByOrderBySequenceNumberDesc();
}
