package com.promptforge.studio.evaluation.repository;

import com.promptforge.studio.evaluation.entity.PromptEvaluation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromptEvaluationRepository extends JpaRepository<PromptEvaluation, Long> {

    @Query("""
            SELECT ev FROM PromptEvaluation ev
            LEFT JOIN FETCH ev.targetExecution te
            LEFT JOIN FETCH te.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            LEFT JOIN FETCH ev.judgeExecution je
            LEFT JOIN FETCH ev.comparison c
            WHERE ev.comparison.id IN :comparisonIds
            ORDER BY ev.createdAt DESC, ev.id DESC
            """)
    List<PromptEvaluation> findDetailedByComparisonIds(@Param("comparisonIds") Collection<Long> comparisonIds);

    @Query("""
            SELECT ev FROM PromptEvaluation ev
            LEFT JOIN FETCH ev.targetExecution te
            LEFT JOIN FETCH te.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            LEFT JOIN FETCH ev.judgeExecution je
            LEFT JOIN FETCH ev.comparison c
            WHERE ev.id = :id
            """)
    Optional<PromptEvaluation> findDetailedById(@Param("id") Long id);

    @Query("""
            SELECT ev FROM PromptEvaluation ev
            LEFT JOIN FETCH ev.targetExecution te
            LEFT JOIN FETCH te.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            LEFT JOIN FETCH ev.judgeExecution je
            LEFT JOIN FETCH ev.comparison c
            WHERE (:executionId IS NULL OR te.id = :executionId)
            ORDER BY ev.createdAt DESC, ev.id DESC
            """)
    List<PromptEvaluation> findRecentDetailed(
            @Param("executionId") Long executionId,
            Pageable pageable
    );

    @Query("""
            SELECT
                COUNT(ev),
                COALESCE(AVG(ev.overallScore), 0),
                SUM(CASE WHEN ev.evaluationMode = com.promptforge.studio.evaluation.entity.EvaluationMode.AI_LLM_JUDGE THEN 1 ELSE 0 END),
                SUM(CASE WHEN ev.evaluationMode = com.promptforge.studio.evaluation.entity.EvaluationMode.DETERMINISTIC_RULE_BASED THEN 1 ELSE 0 END)
            FROM PromptEvaluation ev
            """)
    List<Object[]> fetchEvaluationAggregates();
}
