package com.inito.crashParser.modules.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface IngestionRepo extends JpaRepository<ImportBatch, UUID> {

    @Query("select coalesce(max(b.sequenceNumber), 0) from ImportBatch b")
    long findMaxSequenceNumber();

    List<ImportBatch> findAllByOrderBySequenceNumberDesc();
}
