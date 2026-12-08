package com.promptforge.studio.execution.repository;

import com.promptforge.studio.execution.entity.LlmExecution;
import java.util.Collection;
import java.util.List;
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
}
