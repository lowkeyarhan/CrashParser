package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.issues.dto.IssueDetailDTO;
import com.inito.crashParser.modules.issues.service.IssueService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IssueControllerTest {

    @Test
    void getReturns404ForUnknownIssue() {
        IssueService service = mock(IssueService.class);
        when(service.getIssueDetail(any(), any(Integer.class), any(Integer.class))).thenReturn(Optional.empty());

        IssueController controller = controllerWith(service);
        var ex = assertThrows(ResponseStatusException.class, () -> controller.get(UUID.randomUUID(), 0, 50));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void getReturnsDetailWhenFound() {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        IssueDetailDTO detail = new IssueDetailDTO(issue, 1, List.of("4.1.0"), "trace", List.of());

        IssueService service = mock(IssueService.class);
        when(service.getIssueDetail(issue.getId(), 0, 50)).thenReturn(Optional.of(detail));

        IssueController controller = controllerWith(service);
        IssueDetailDTO result = controller.get(issue.getId(), 0, 50);

        assertEquals(issue.getId(), result.getId());
        assertEquals(List.of("4.1.0"), result.getReleases());
    }

    private IssueController controllerWith(IssueService service) {
        IssueController controller = new IssueController();
        ReflectionTestUtils.setField(controller, "issueService", service);
        return controller;
    }
}
