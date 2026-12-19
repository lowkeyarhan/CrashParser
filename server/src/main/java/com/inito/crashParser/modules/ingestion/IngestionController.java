package com.inito.crashParser.modules.ingestion;

import com.inito.crashParser.modules.ingestion.dto.ImportBatchResponse;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/imports")
public class IngestionController {

    private final IngestionService service;
    private final IngestionRepo repo;

    public IngestionController(IngestionService service, IngestionRepo repo) {
        this.service = service;
        this.repo = repo;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportBatchResponse> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (!filename.toLowerCase().endsWith(".txt")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .txt files are accepted");
        }

        ImportBatch batch = service.upload(file);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ImportBatchResponse.from(batch));
    }

    @GetMapping
    public List<ImportBatchResponse> list() {
        return repo.findAllByOrderBySequenceNumberDesc().stream()
                .map(ImportBatchResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public ImportBatchResponse get(@PathVariable UUID id) {
        return repo.findById(id)
                .map(ImportBatchResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import batch not found"));
    }
}
