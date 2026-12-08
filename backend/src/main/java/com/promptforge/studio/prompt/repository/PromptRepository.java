package com.promptforge.studio.prompt.repository;

import com.promptforge.studio.prompt.entity.Prompt;
import com.promptforge.studio.prompt.entity.PromptCategory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PromptRepository extends JpaRepository<Prompt, Long> {

    @Query("""
            SELECT p FROM Prompt p
            WHERE (:archived IS NULL OR p.archived = :archived)
              AND (:category IS NULL OR p.category = :category)
              AND (:search IS NULL OR LOWER(p.title) LIKE :search
                   OR LOWER(COALESCE(p.description, '')) LIKE :search
                   OR LOWER(COALESCE(p.tags, '')) LIKE :search)
            ORDER BY p.updatedAt DESC, p.id DESC
            """)
    List<Prompt> findFiltered(
            @Param("search") String searchPattern,
            @Param("category") PromptCategory category,
            @Param("archived") Boolean archived
    );
}
