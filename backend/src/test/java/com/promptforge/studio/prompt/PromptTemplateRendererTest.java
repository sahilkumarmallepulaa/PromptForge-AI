package com.promptforge.studio.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import com.promptforge.studio.prompt.service.PromptTemplateRenderer;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PromptTemplateRendererTest {

    private final PromptTemplateRenderer renderer = new PromptTemplateRenderer();

    @Test
    void shouldExtractUniqueVariablesInOrder() {
        String template = "Review {{language}} code:\n{{code}}\nFocus on {{language}} idioms.";
        assertThat(renderer.extractVariables(template)).containsExactly("language", "code");
    }

    @Test
    void shouldSubstituteProvidedVariablesAndFallbackTaskInput() {
        String template = "Analyze {{language}} snippet:\n{{code}}";
        String rendered = renderer.render(
                template,
                Map.of("language", "Java 21", "code", "var x = 1;"),
                null
        );
        assertThat(rendered).isEqualTo("Analyze Java 21 snippet:\nvar x = 1;");

        String singleVarTemplate = "Summarize this task: {{task}}";
        assertThat(renderer.render(singleVarTemplate, Map.of(), "Add Flyway migration"))
                .isEqualTo("Summarize this task: Add Flyway migration");
    }
}
