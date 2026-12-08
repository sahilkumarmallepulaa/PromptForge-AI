package com.promptforge.studio.execution.entity;

import com.promptforge.studio.prompt.entity.PromptVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "llm_executions")
public class LlmExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prompt_version_id")
    private PromptVersion promptVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ExecutionPurpose purpose;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "model_name", nullable = false, length = 80)
    private String modelName;

    @Column(name = "rendered_system_prompt", columnDefinition = "TEXT")
    private String renderedSystemPrompt;

    @Column(name = "rendered_user_prompt", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String renderedUserPrompt;

    @Column(name = "response_text", columnDefinition = "MEDIUMTEXT")
    private String responseText;

    @Column(name = "estimated_input_tokens", nullable = false)
    private int estimatedInputTokens;

    @Column(name = "estimated_output_tokens", nullable = false)
    private int estimatedOutputTokens;

    @Column(name = "actual_input_tokens")
    private Integer actualInputTokens;

    @Column(name = "actual_output_tokens")
    private Integer actualOutputTokens;

    @Enumerated(EnumType.STRING)
    @Column(name = "token_source", nullable = false, length = 20)
    private TokenSource tokenSource;

    @Column(name = "effective_input_tokens", nullable = false)
    private int effectiveInputTokens;

    @Column(name = "effective_output_tokens", nullable = false)
    private int effectiveOutputTokens;

    @Column(name = "estimated_cost_usd", nullable = false, precision = 12, scale = 6)
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExecutionStatus status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public PromptVersion getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(PromptVersion promptVersion) {
        this.promptVersion = promptVersion;
    }

    public ExecutionPurpose getPurpose() {
        return purpose;
    }

    public void setPurpose(ExecutionPurpose purpose) {
        this.purpose = purpose;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getRenderedSystemPrompt() {
        return renderedSystemPrompt;
    }

    public void setRenderedSystemPrompt(String renderedSystemPrompt) {
        this.renderedSystemPrompt = renderedSystemPrompt;
    }

    public String getRenderedUserPrompt() {
        return renderedUserPrompt;
    }

    public void setRenderedUserPrompt(String renderedUserPrompt) {
        this.renderedUserPrompt = renderedUserPrompt;
    }

    public String getResponseText() {
        return responseText;
    }

    public void setResponseText(String responseText) {
        this.responseText = responseText;
    }

    public int getEstimatedInputTokens() {
        return estimatedInputTokens;
    }

    public void setEstimatedInputTokens(int estimatedInputTokens) {
        this.estimatedInputTokens = estimatedInputTokens;
    }

    public int getEstimatedOutputTokens() {
        return estimatedOutputTokens;
    }

    public void setEstimatedOutputTokens(int estimatedOutputTokens) {
        this.estimatedOutputTokens = estimatedOutputTokens;
    }

    public Integer getActualInputTokens() {
        return actualInputTokens;
    }

    public void setActualInputTokens(Integer actualInputTokens) {
        this.actualInputTokens = actualInputTokens;
    }

    public Integer getActualOutputTokens() {
        return actualOutputTokens;
    }

    public void setActualOutputTokens(Integer actualOutputTokens) {
        this.actualOutputTokens = actualOutputTokens;
    }

    public TokenSource getTokenSource() {
        return tokenSource;
    }

    public void setTokenSource(TokenSource tokenSource) {
        this.tokenSource = tokenSource;
    }

    public int getEffectiveInputTokens() {
        return effectiveInputTokens;
    }

    public void setEffectiveInputTokens(int effectiveInputTokens) {
        this.effectiveInputTokens = effectiveInputTokens;
    }

    public int getEffectiveOutputTokens() {
        return effectiveOutputTokens;
    }

    public void setEffectiveOutputTokens(int effectiveOutputTokens) {
        this.effectiveOutputTokens = effectiveOutputTokens;
    }

    public BigDecimal getEstimatedCostUsd() {
        return estimatedCostUsd;
    }

    public void setEstimatedCostUsd(BigDecimal estimatedCostUsd) {
        this.estimatedCostUsd = estimatedCostUsd;
    }

    public Integer getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(Integer latencyMs) {
        this.latencyMs = latencyMs;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public void setStatus(ExecutionStatus status) {
        this.status = status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
