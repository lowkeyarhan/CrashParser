package com.inito.crashParser.modules.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

/**
 * Database access for {@link ImportBatch} rows.
 * <p>
 * Extending {@link JpaRepository} gives us the common operations for free
 * (save, saveAndFlush, findById, findAll, delete, ...), so this interface
 * only declares what JpaRepository does not already provide.
 */
public interface IngestionRepo extends JpaRepository<ImportBatch, UUID> {

    // The highest sequence number used so far (0 if the table is empty).
    // IngestionService adds 1 to this to number the next upload.
    @Query("select coalesce(max(b.sequenceNumber), 0) from ImportBatch b")
    long findMaxSequenceNumber();
}
