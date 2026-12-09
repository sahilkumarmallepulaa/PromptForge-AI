package com.promptforge.studio.comparison.repository;

import com.promptforge.studio.comparison.entity.PromptComparison;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromptComparisonRepository extends JpaRepository<PromptComparison, Long> {

    @Query("""
            SELECT c FROM PromptComparison c
            LEFT JOIN FETCH c.executionA ea
            LEFT JOIN FETCH ea.promptVersion pva
            LEFT JOIN FETCH pva.prompt pa
            LEFT JOIN FETCH c.executionB eb
            LEFT JOIN FETCH eb.promptVersion pvb
            LEFT JOIN FETCH pvb.prompt pb
            WHERE c.id = :id
            """)
    Optional<PromptComparison> findDetailedById(@Param("id") Long id);

    @Query("""
            SELECT c FROM PromptComparison c
            LEFT JOIN FETCH c.executionA ea
            LEFT JOIN FETCH ea.promptVersion pva
            LEFT JOIN FETCH pva.prompt pa
            LEFT JOIN FETCH c.executionB eb
            LEFT JOIN FETCH eb.promptVersion pvb
            LEFT JOIN FETCH pvb.prompt pb
            ORDER BY c.createdAt DESC, c.id DESC
            """)
    List<PromptComparison> findAllDetailed(Pageable pageable);

    @Query("""
            SELECT
                COUNT(c),
                SUM(CASE WHEN c.status = com.promptforge.studio.comparison.entity.ComparisonStatus.COMPLETED THEN 1 ELSE 0 END),
                SUM(CASE WHEN c.status = com.promptforge.studio.comparison.entity.ComparisonStatus.PARTIAL_FAILURE THEN 1 ELSE 0 END)
            FROM PromptComparison c
            """)
    List<Object[]> fetchComparisonCounts();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE prompt_comparisons SET version_a_id = NULL WHERE version_a_id IN (:versionIds)", nativeQuery = true)
    void clearVersionARefs(@Param("versionIds") Collection<Long> versionIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE prompt_comparisons SET version_b_id = NULL WHERE version_b_id IN (:versionIds)", nativeQuery = true)
    void clearVersionBRefs(@Param("versionIds") Collection<Long> versionIds);
}
