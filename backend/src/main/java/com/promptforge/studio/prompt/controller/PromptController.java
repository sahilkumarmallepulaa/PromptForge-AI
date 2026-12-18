package com.promptforge.studio.prompt.controller;

import com.promptforge.studio.execution.dto.ExecutionResponse;
import com.promptforge.studio.execution.dto.RunPromptRequest;
import com.promptforge.studio.execution.service.ExecutionService;
import com.promptforge.studio.prompt.dto.CreatePromptRequest;
import com.promptforge.studio.prompt.dto.CreateVersionRequest;
import com.promptforge.studio.prompt.dto.OptimizePromptRequest;
import com.promptforge.studio.prompt.dto.OptimizePromptResponse;
import com.promptforge.studio.prompt.dto.PromptDetailResponse;
import com.promptforge.studio.prompt.dto.PromptSummaryResponse;
import com.promptforge.studio.prompt.dto.PromptVersionResponse;
import com.promptforge.studio.prompt.dto.UpdatePromptRequest;
import com.promptforge.studio.prompt.entity.PromptCategory;
import com.promptforge.studio.prompt.service.PromptOptimizationService;
import com.promptforge.studio.prompt.service.PromptService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/prompts")
public class PromptController {

    private final PromptService promptService;
    private final PromptOptimizationService optimizationService;
    private final ExecutionService executionService;

    public PromptController(
            PromptService promptService,
            PromptOptimizationService optimizationService,
            ExecutionService executionService
    ) {
        this.promptService = promptService;
        this.optimizationService = optimizationService;
        this.executionService = executionService;
    }

    @GetMapping
    public List<PromptSummaryResponse> listPrompts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) PromptCategory category,
            @RequestParam(required = false) Boolean archived
    ) {
        return promptService.listPrompts(search, category, archived);
    }

    @PostMapping
    public ResponseEntity<PromptDetailResponse> createPrompt(@Valid @RequestBody CreatePromptRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promptService.createPrompt(request));
    }

    @GetMapping("/{id}")
    public PromptDetailResponse getPrompt(@PathVariable Long id) {
        return promptService.getPrompt(id);
    }

    @PutMapping("/{id}")
    public PromptDetailResponse updatePrompt(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePromptRequest request
    ) {
        return promptService.updatePrompt(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePrompt(@PathVariable Long id) {
        promptService.deletePrompt(id);
    }

    @GetMapping("/{id}/versions")
    public List<PromptVersionResponse> listVersions(@PathVariable Long id) {
        return promptService.listVersions(id);
    }

    @PostMapping("/{id}/versions")
    public ResponseEntity<PromptVersionResponse> createVersion(
            @PathVariable Long id,
            @Valid @RequestBody CreateVersionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promptService.createVersion(id, request));
    }

    @PostMapping("/{id}/versions/{versionId}/activate")
    public PromptDetailResponse activateVersion(@PathVariable Long id, @PathVariable Long versionId) {
        return promptService.activateVersion(id, versionId);
    }

    @PostMapping("/{id}/versions/{versionId}/run")
    public ExecutionResponse runVersion(
            @PathVariable Long id,
            @PathVariable Long versionId,
            @Valid @RequestBody(required = false) RunPromptRequest request
    ) {
        return executionService.runPromptVersion(id, versionId, request);
    }

    @PostMapping("/{id}/versions/{versionId}/optimize")
    public OptimizePromptResponse optimizeVersion(
            @PathVariable Long id,
            @PathVariable Long versionId,
            @Valid @RequestBody OptimizePromptRequest request
    ) {
        return optimizationService.optimizeVersion(id, versionId, request);
    }

    @GetMapping("/{id}/executions")
    public List<ExecutionResponse> getPromptExecutions(
            @PathVariable Long id,
            @RequestParam(defaultValue = "20") int limit
    ) {
        promptService.findPromptOrThrow(id);
        return executionService.listRecentExecutions(id, limit);
    }
}
