package com.promptforge.studio.comparison.entity;

import com.promptforge.studio.execution.entity.LlmExecution;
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
import java.time.Instant;

@Entity
@Table(name = "prompt_comparisons")
public class PromptComparison {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "task_input", columnDefinition = "MEDIUMTEXT")
    private String taskInput;

    @Column(name = "variables_json", columnDefinition = "TEXT")
    private String variablesJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_a_id")
    private PromptVersion versionA;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_b_id")
    private PromptVersion versionB;

    @Column(name = "prompt_a_title", nullable = false, length = 150)
    private String promptATitle;

    @Column(name = "version_a_number", nullable = false)
    private int versionANumber;

    @Column(name = "prompt_b_title", nullable = false, length = 150)
    private String promptBTitle;

    @Column(name = "version_b_number", nullable = false)
    private int versionBNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_a_id", nullable = false)
    private LlmExecution executionA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "execution_b_id", nullable = false)
    private LlmExecution executionB;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ComparisonStatus status = ComparisonStatus.COMPLETED;

    @Enumerated(EnumType.STRING)
    @Column(name = "winner_side", length = 10)
    private WinnerSide winnerSide;

    @Column(name = "winner_reason", length = 500)
    private String winnerReason;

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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTaskInput() {
        return taskInput;
    }

    public void setTaskInput(String taskInput) {
        this.taskInput = taskInput;
    }

    public String getVariablesJson() {
        return variablesJson;
    }

    public void setVariablesJson(String variablesJson) {
        this.variablesJson = variablesJson;
    }

    public PromptVersion getVersionA() {
        return versionA;
    }

    public void setVersionA(PromptVersion versionA) {
        this.versionA = versionA;
    }

    public PromptVersion getVersionB() {
        return versionB;
    }

    public void setVersionB(PromptVersion versionB) {
        this.versionB = versionB;
    }

    public String getPromptATitle() {
        return promptATitle;
    }

    public void setPromptATitle(String promptATitle) {
        this.promptATitle = promptATitle;
    }

    public int getVersionANumber() {
        return versionANumber;
    }

    public void setVersionANumber(int versionANumber) {
        this.versionANumber = versionANumber;
    }

    public String getPromptBTitle() {
        return promptBTitle;
    }

    public void setPromptBTitle(String promptBTitle) {
        this.promptBTitle = promptBTitle;
    }

    public int getVersionBNumber() {
        return versionBNumber;
    }

    public void setVersionBNumber(int versionBNumber) {
        this.versionBNumber = versionBNumber;
    }

    public LlmExecution getExecutionA() {
        return executionA;
    }

    public void setExecutionA(LlmExecution executionA) {
        this.executionA = executionA;
    }

    public LlmExecution getExecutionB() {
        return executionB;
    }

    public void setExecutionB(LlmExecution executionB) {
        this.executionB = executionB;
    }

    public ComparisonStatus getStatus() {
        return status;
    }

    public void setStatus(ComparisonStatus status) {
        this.status = status;
    }

    public WinnerSide getWinnerSide() {
        return winnerSide;
    }

    public void setWinnerSide(WinnerSide winnerSide) {
        this.winnerSide = winnerSide;
    }

    public String getWinnerReason() {
        return winnerReason;
    }

    public void setWinnerReason(String winnerReason) {
        this.winnerReason = winnerReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
