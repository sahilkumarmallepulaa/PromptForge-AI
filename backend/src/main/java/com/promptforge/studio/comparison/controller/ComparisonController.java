package com.promptforge.studio.comparison.controller;

import com.promptforge.studio.comparison.dto.ComparePromptsRequest;
import com.promptforge.studio.comparison.dto.ComparisonResponse;
import com.promptforge.studio.comparison.dto.SelectWinnerRequest;
import com.promptforge.studio.comparison.service.ComparisonService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/comparisons")
public class ComparisonController {

    private final ComparisonService comparisonService;

    public ComparisonController(ComparisonService comparisonService) {
        this.comparisonService = comparisonService;
    }

    @PostMapping
    public ResponseEntity<ComparisonResponse> createComparison(
            @Valid @RequestBody ComparePromptsRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(comparisonService.runComparison(request));
    }

    @GetMapping
    public List<ComparisonResponse> listComparisons(@RequestParam(defaultValue = "25") int limit) {
        return comparisonService.listComparisons(limit);
    }

    @GetMapping("/{id}")
    public ComparisonResponse getComparison(@PathVariable Long id) {
        return comparisonService.getComparison(id);
    }

    @PostMapping("/{id}/evaluate")
    public ComparisonResponse evaluateComparison(
            @PathVariable Long id,
            @RequestParam(required = false) String judgeModelOverride
    ) {
        return comparisonService.evaluateComparison(id, judgeModelOverride);
    }

    @PatchMapping("/{id}/winner")
    public ComparisonResponse selectWinner(
            @PathVariable Long id,
            @Valid @RequestBody SelectWinnerRequest request
    ) {
        return comparisonService.selectWinner(id, request);
    }
}
