package com.promptforge.studio.llm.client;

import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.dto.LlmRequest;
import com.promptforge.studio.llm.dto.LlmResponse;
import com.promptforge.studio.llm.token.TokenEstimator;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class MockLlmClient implements LlmClient {

    public static final String PROVIDER_ID = "mock";

    private final LlmProperties properties;
    private final TokenEstimator tokenEstimator;

    public MockLlmClient(LlmProperties properties, TokenEstimator tokenEstimator) {
        this.properties = properties;
        this.tokenEstimator = tokenEstimator;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public LlmResponse generate(LlmRequest request) {
        long startNanos = System.nanoTime();
        String model = request.modelName() != null && !request.modelName().isBlank()
                ? request.modelName()
                : properties.getDefaultModel();

        String content = buildMockDeveloperResponse(request, model);

        Integer actualInput = null;
        Integer actualOutput = null;
        if (properties.getMock().isIncludeUsage() && !request.simulateMissingUsage()) {
            actualInput = tokenEstimator.estimateChatPromptTokens(request.systemPrompt(), request.userPrompt());
            actualOutput = tokenEstimator.estimateTokens(content);
        }

        int latencyMs = Math.max(12, (int) ((System.nanoTime() - startNanos) / 1_000_000) + 18);
        return new LlmResponse(PROVIDER_ID, model, content, actualInput, actualOutput, latencyMs);
    }

    private String buildMockDeveloperResponse(LlmRequest request, String model) {
        String combined = ((request.systemPrompt() != null ? request.systemPrompt() : "")
                + "\n"
                + (request.userPrompt() != null ? request.userPrompt() : "")).toLowerCase(Locale.ROOT);

        String snippet = summarizeInput(request.userPrompt());

        if (combined.contains("junit") || combined.contains("unit test") || combined.contains("mockito")) {
            return """
                    ### Mock Studio Response (`%s`) — Generated Unit Tests

                    Reviewed prompt context: `%s`

                    ```java
                    @ExtendWith(MockitoExtension.class)
                    class ServiceUnderTest {

                        @Test
                        void shouldHandleValidInput() {
                            // Arrange & Act & Assert
                            assertNotNull(result);
                        }

                        @Test
                        void shouldRejectBlankOrNullInput() {
                            assertThrows(IllegalArgumentException.class, () -> subject.execute(null));
                        }
                    }
                    ```

                    **Covered cases**: happy path, null boundary check, and deterministic assertion structure.
                    """.formatted(model, snippet);
        }

        if (combined.contains("mysql") || combined.contains("sql") || combined.contains("index")) {
            return """
                    ### Mock Studio Response (`%s`) — SQL Optimization

                    Analyzed query context: `%s`

                    1. **Filter Selective Columns First**: Avoid `SELECT *` on wide tables to keep buffer pool reads minimal.
                    2. **Composite Index Recommendation**: Place equality predicates before range columns (`(status, created_at)`).
                    3. **Verify Plan**: Run `EXPLAIN ANALYZE` on MySQL 8.4 to confirm index range scan rather than full table scan.
                    """.formatted(model, snippet);
        }

        if (combined.contains("review") || combined.contains("bug") || combined.contains("security")) {
            return """
                    ### Mock Studio Response (`%s`) — Code Review Summary

                    Inspected snippet: `%s`

                    - **Correctness**: Validate null and empty inputs at public service boundaries before processing.
                    - **Transactions**: Keep `@Transactional(readOnly = true)` on query-only methods to reduce flush overhead.
                    - **Maintainability**: Extract duplicated validation blocks into a focused helper method.
                    """.formatted(model, snippet);
        }

        return """
                ### Mock Studio Response (`%s`)

                Processed prompt input: `%s`

                1. **Approach**: Keep interfaces explicit, separate persistence from domain logic, and validate inputs early.
                2. **Next Steps**: Switch `LLM_PROVIDER=openai-compatible` and set `LLM_API_KEY` in `.env` when ready to run against a live model.
                """.formatted(model, snippet);
    }

    private String summarizeInput(String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) {
            return "(empty prompt)";
        }
        String singleLine = userPrompt.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= 110 ? singleLine : singleLine.substring(0, 107) + "...";
    }
}
