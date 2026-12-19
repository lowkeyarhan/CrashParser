package com.inito.crashParser.modules.ingestion;

import com.inito.crashParser.modules.ingestion.service.IngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Admin", description = "Clear imported state")
public class ResetController {

    @Autowired
    private IngestionService service;

    // Clears all imported state so the app can be run again from zero.
    @Operation(summary = "Delete all imported state")
    @PostMapping("/reset")
    public ResponseEntity<Void> reset() {
        service.reset();
        return ResponseEntity.noContent().build();
    }
}
