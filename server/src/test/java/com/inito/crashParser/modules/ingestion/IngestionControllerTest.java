package com.inito.crashParser.modules.ingestion;

import com.inito.crashParser.modules.ingestion.model.ImportBatch;
import com.inito.crashParser.modules.ingestion.model.ImportStatus;
import com.inito.crashParser.modules.ingestion.service.IngestionService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IngestionControllerTest {

    @Test
    void uploadReturns202WithBatch() {
        IngestionService service = mock(IngestionService.class);
        ImportBatch batch = new ImportBatch();
        batch.setId(UUID.randomUUID());
        batch.setFilename("week1.txt");
        batch.setSequenceNumber(1);
        batch.setStatus(ImportStatus.QUEUED);
        when(service.upload(any())).thenReturn(batch);

        IngestionController controller = controllerWith(service);
        var response = controller.upload(new MockMultipartFile(
                "file", "week1.txt", "text/plain", "data".getBytes()));

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertEquals(batch.getId(), response.getBody().getId());
        assertEquals(ImportStatus.QUEUED, response.getBody().getStatus());
    }

    @Test
    void uploadRejectsNonTxtFile() {
        IngestionController controller = controllerWith(mock(IngestionService.class));

        var ex = assertThrows(ResponseStatusException.class, () -> controller.upload(
                new MockMultipartFile("file", "week1.csv", "text/csv", "data".getBytes())));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void getReturns404ForUnknownId() {
        IngestionService service = mock(IngestionService.class);
        when(service.getBatch(any())).thenReturn(Optional.empty());

        IngestionController controller = controllerWith(service);
        var ex = assertThrows(ResponseStatusException.class, () -> controller.get(UUID.randomUUID()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void listMapsServiceResults() {
        IngestionService service = mock(IngestionService.class);
        ImportBatch batch = new ImportBatch();
        batch.setId(UUID.randomUUID());
        batch.setSequenceNumber(3);
        when(service.listBatches()).thenReturn(List.of(batch));

        IngestionController controller = controllerWith(service);
        var result = controller.list();

        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).getSequenceNumber());
    }

    private IngestionController controllerWith(IngestionService service) {
        IngestionController controller = new IngestionController();
        ReflectionTestUtils.setField(controller, "service", service);
        return controller;
    }
}
