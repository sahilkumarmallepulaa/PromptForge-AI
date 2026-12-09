package com.promptforge.studio.prompt.repository;

import com.promptforge.studio.prompt.entity.PromptVersion;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromptVersionRepository extends JpaRepository<PromptVersion, Long> {

    List<PromptVersion> findByPromptIdOrderByVersionNumberDesc(Long promptId);

    List<PromptVersion> findByPromptIdInOrderByPromptIdAscVersionNumberDesc(Collection<Long> promptIds);

    @Query("SELECT pv FROM PromptVersion pv JOIN FETCH pv.prompt WHERE pv.id = :id")
    Optional<PromptVersion> findByIdWithPrompt(@Param("id") Long id);

    Optional<PromptVersion> findByIdAndPromptId(Long id, Long promptId);

    @Query("SELECT COALESCE(MAX(v.versionNumber), 0) FROM PromptVersion v WHERE v.prompt.id = :promptId")
    int findMaxVersionNumberByPromptId(@Param("promptId") Long promptId);

    long countByPromptId(Long promptId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PromptVersion pv WHERE pv.prompt.id = :promptId")
    void deleteByPromptId(@Param("promptId") Long promptId);
}
