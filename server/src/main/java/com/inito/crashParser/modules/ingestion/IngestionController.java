package com.inito.crashParser.modules.ingestion;

import com.inito.crashParser.modules.ingestion.dto.ImportBatchResponse;
import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.service.IngestionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/imports")
@Tag(name = "Imports", description = "Upload files and check import batches")
public class IngestionController {

    // Same limit as the multipart configuration, checked here for clearer errors.
    private static final long MAX_UPLOAD_BYTES = 10L * 1024 * 1024;

    @Autowired
    private IngestionService service;

    // Accepts a .txt file upload and queues it for background processing.
    @Operation(summary = "Upload a weekly .txt file (202 Accepted)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportBatchResponse> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded file is too large (max 10MB)");
        }

        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (!filename.toLowerCase().endsWith(".txt")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .txt files are accepted");
        }

        ImportBatch batch = service.upload(file);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new ImportBatchResponse(batch));
    }

    // Returns all import batches, newest first.
    @Operation(summary = "List import batches, newest first")
    @GetMapping
    public List<ImportBatchResponse> list() {
        List<ImportBatchResponse> result = new ArrayList<>();
        for (ImportBatch batch : service.listBatches()) {
            result.add(new ImportBatchResponse(batch));
        }
        return result;
    }

    // Returns one import batch by its id.
    @Operation(summary = "Get one import batch by id")
    @GetMapping("/{id}")
    public ImportBatchResponse get(@PathVariable UUID id) {
        Optional<ImportBatch> found = service.getBatch(id);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Import batch not found");
        }
        return new ImportBatchResponse(found.get());
    }
}
