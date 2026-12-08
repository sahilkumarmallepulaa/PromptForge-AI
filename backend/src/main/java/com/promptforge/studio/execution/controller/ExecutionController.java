package com.promptforge.studio.execution.controller;

import com.promptforge.studio.execution.dto.ExecutionResponse;
import com.promptforge.studio.execution.service.ExecutionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/executions")
public class ExecutionController {

    private final ExecutionService executionService;

    public ExecutionController(ExecutionService executionService) {
        this.executionService = executionService;
    }

    @GetMapping
    public List<ExecutionResponse> listExecutions(
            @RequestParam(required = false) Long promptId,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return executionService.listRecentExecutions(promptId, limit);
    }

    @GetMapping("/{id}")
    public ExecutionResponse getExecution(@PathVariable Long id) {
        return executionService.getExecution(id);
    }
}
