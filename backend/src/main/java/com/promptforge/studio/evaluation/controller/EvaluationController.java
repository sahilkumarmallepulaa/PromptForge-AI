package com.promptforge.studio.evaluation.controller;

import com.promptforge.studio.evaluation.dto.EvaluateExecutionRequest;
import com.promptforge.studio.evaluation.dto.EvaluationResponse;
import com.promptforge.studio.evaluation.service.EvaluationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping
    public ResponseEntity<EvaluationResponse> evaluateExecution(
            @Valid @RequestBody EvaluateExecutionRequest request
    ) {
        EvaluationResponse created = evaluationService.evaluateExecution(
                request.targetExecutionId(),
                request.judgeModelOverride()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public List<EvaluationResponse> listEvaluations(
            @RequestParam(required = false) Long executionId,
            @RequestParam(defaultValue = "30") int limit
    ) {
        return evaluationService.listEvaluations(executionId, limit);
    }

    @GetMapping("/{id}")
    public EvaluationResponse getEvaluation(@PathVariable Long id) {
        return evaluationService.getEvaluation(id);
    }
}
