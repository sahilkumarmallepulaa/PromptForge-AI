package com.promptforge.studio.evaluation.entity;

import com.promptforge.studio.comparison.entity.PromptComparison;
import com.promptforge.studio.execution.entity.LlmExecution;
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
@Table(name = "prompt_evaluations")
public class PromptEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comparison_id")
    private PromptComparison comparison;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_execution_id", nullable = false)
    private LlmExecution targetExecution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "judge_execution_id")
    private LlmExecution judgeExecution;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_mode", nullable = false, length = 40)
    private EvaluationMode evaluationMode;

    @Column(name = "rubric_name", nullable = false, length = 60)
    private String rubricName = "SOFTWARE_DEV_STANDARD";

    @Column(name = "correctness_score", nullable = false)
    private int correctnessScore;

    @Column(name = "completeness_score", nullable = false)
    private int completenessScore;

    @Column(name = "adherence_score", nullable = false)
    private int adherenceScore;

    @Column(name = "clarity_score", nullable = false)
    private int clarityScore;

    @Column(name = "overall_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal overallScore;

    @Column(columnDefinition = "TEXT")
    private String strengths;

    @Column(columnDefinition = "TEXT")
    private String weaknesses;

    @Column(name = "improvement_suggestions", columnDefinition = "TEXT")
    private String improvementSuggestions;

    @Column(name = "evaluator_model", nullable = false, length = 80)
    private String evaluatorModel;

    @Column(name = "raw_judge_payload", columnDefinition = "MEDIUMTEXT")
    private String rawJudgePayload;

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

    public PromptComparison getComparison() {
        return comparison;
    }

    public void setComparison(PromptComparison comparison) {
        this.comparison = comparison;
    }

    public LlmExecution getTargetExecution() {
        return targetExecution;
    }

    public void setTargetExecution(LlmExecution targetExecution) {
        this.targetExecution = targetExecution;
    }

    public LlmExecution getJudgeExecution() {
        return judgeExecution;
    }

    public void setJudgeExecution(LlmExecution judgeExecution) {
        this.judgeExecution = judgeExecution;
    }

    public EvaluationMode getEvaluationMode() {
        return evaluationMode;
    }

    public void setEvaluationMode(EvaluationMode evaluationMode) {
        this.evaluationMode = evaluationMode;
    }

    public String getRubricName() {
        return rubricName;
    }

    public void setRubricName(String rubricName) {
        this.rubricName = rubricName;
    }

    public int getCorrectnessScore() {
        return correctnessScore;
    }

    public void setCorrectnessScore(int correctnessScore) {
        this.correctnessScore = correctnessScore;
    }

    public int getCompletenessScore() {
        return completenessScore;
    }

    public void setCompletenessScore(int completenessScore) {
        this.completenessScore = completenessScore;
    }

    public int getAdherenceScore() {
        return adherenceScore;
    }

    public void setAdherenceScore(int adherenceScore) {
        this.adherenceScore = adherenceScore;
    }

    public int getClarityScore() {
        return clarityScore;
    }

    public void setClarityScore(int clarityScore) {
        this.clarityScore = clarityScore;
    }

    public BigDecimal getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(BigDecimal overallScore) {
        this.overallScore = overallScore;
    }

    public String getStrengths() {
        return strengths;
    }

    public void setStrengths(String strengths) {
        this.strengths = strengths;
    }

    public String getWeaknesses() {
        return weaknesses;
    }

    public void setWeaknesses(String weaknesses) {
        this.weaknesses = weaknesses;
    }

    public String getImprovementSuggestions() {
        return improvementSuggestions;
    }

    public void setImprovementSuggestions(String improvementSuggestions) {
        this.improvementSuggestions = improvementSuggestions;
    }

    public String getEvaluatorModel() {
        return evaluatorModel;
    }

    public void setEvaluatorModel(String evaluatorModel) {
        this.evaluatorModel = evaluatorModel;
    }

    public String getRawJudgePayload() {
        return rawJudgePayload;
    }

    public void setRawJudgePayload(String rawJudgePayload) {
        this.rawJudgePayload = rawJudgePayload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
