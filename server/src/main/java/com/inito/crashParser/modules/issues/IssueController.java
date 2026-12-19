package com.inito.crashParser.modules.issues;

import com.inito.crashParser.modules.issues.dto.IssueDetailDTO;
import com.inito.crashParser.modules.issues.dto.IssueResponseDTO;
import com.inito.crashParser.modules.issues.service.IssueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/issues")
public class IssueController {

    @Autowired
    private IssueService issueService;

    // Returns ranked issues, optionally filtered by one status.
    @GetMapping
    public List<IssueResponseDTO> list(@RequestParam(required = false) IssueStatus status) {
        return issueService.listIssues(status);
    }

    // Returns one issue's details and a page of its reports.
    @GetMapping("/{id}")
    public IssueDetailDTO get(@PathVariable UUID id,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "50") int size) {
        Optional<IssueDetailDTO> found = issueService.getIssueDetail(id, page, size);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Issue not found");
        }
        return found.get();
    }
}
