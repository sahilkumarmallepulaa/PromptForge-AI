package com.promptforge.studio.execution.repository;

import com.promptforge.studio.execution.entity.LlmExecution;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LlmExecutionRepository extends JpaRepository<LlmExecution, Long> {

    @Query("""
            SELECT e FROM LlmExecution e
            LEFT JOIN FETCH e.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            WHERE e.id = :id
            """)
    Optional<LlmExecution> findDetailedById(@Param("id") Long id);

    @Query("""
            SELECT e FROM LlmExecution e
            LEFT JOIN FETCH e.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            WHERE pv.prompt.id = :promptId
            ORDER BY e.createdAt DESC, e.id DESC
            """)
    List<LlmExecution> findRecentByPromptId(@Param("promptId") Long promptId, Pageable pageable);

    @Query("""
            SELECT e FROM LlmExecution e
            LEFT JOIN FETCH e.promptVersion pv
            LEFT JOIN FETCH pv.prompt p
            ORDER BY e.createdAt DESC, e.id DESC
            """)
    List<LlmExecution> findRecentAll(Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE llm_executions SET prompt_version_id = NULL WHERE prompt_version_id IN (:versionIds)", nativeQuery = true)
    void clearPromptVersionRefs(@Param("versionIds") Collection<Long> versionIds);

    @Query("""
            SELECT
                COUNT(e),
                SUM(CASE WHEN e.status = com.promptforge.studio.execution.entity.ExecutionStatus.SUCCESS THEN 1 ELSE 0 END),
                SUM(CASE WHEN e.status = com.promptforge.studio.execution.entity.ExecutionStatus.FAILED THEN 1 ELSE 0 END),
                SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ACTUAL THEN 1 ELSE 0 END),
                SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ESTIMATED THEN 1 ELSE 0 END),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ACTUAL THEN e.actualInputTokens ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ACTUAL THEN e.actualOutputTokens ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ESTIMATED THEN e.effectiveInputTokens ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ESTIMATED THEN e.effectiveOutputTokens ELSE 0 END), 0),
                COALESCE(SUM(e.estimatedCostUsd), 0)
            FROM LlmExecution e
            """)
    List<Object[]> fetchExecutionAggregates();

    @Query("""
            SELECT
                e.modelName,
                COUNT(e),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ACTUAL THEN e.actualInputTokens + e.actualOutputTokens ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN e.tokenSource = com.promptforge.studio.execution.entity.TokenSource.ESTIMATED THEN e.effectiveInputTokens + e.effectiveOutputTokens ELSE 0 END), 0),
                COALESCE(SUM(e.estimatedCostUsd), 0)
            FROM LlmExecution e
            GROUP BY e.modelName
            ORDER BY COUNT(e) DESC, e.modelName ASC
            """)
    List<Object[]> fetchModelAggregates();
}
