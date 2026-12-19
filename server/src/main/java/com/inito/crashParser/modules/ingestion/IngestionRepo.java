package com.inito.crashParser.modules.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

/**
 * Database access for ImportBatch rows.
 * JpaRepository provides save/findById/etc.; only extras are declared here.
 */
public interface IngestionRepo extends JpaRepository<ImportBatch, UUID> {

    /**
     * Highest sequence number used so far, or 0 when the table is empty.
     * IngestionService adds 1 to number the next upload.
     */
    @Query("select coalesce(max(b.sequenceNumber), 0) from ImportBatch b")
    long findMaxSequenceNumber();
}
