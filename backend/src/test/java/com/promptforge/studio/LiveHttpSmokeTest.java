package com.promptforge.studio;

import static org.assertj.core.api.Assertions.assertThat;

import com.promptforge.studio.execution.dto.ExecutionResponse;
import com.promptforge.studio.execution.dto.RunPromptRequest;
import com.promptforge.studio.execution.entity.ExecutionStatus;
import com.promptforge.studio.execution.entity.TokenSource;
import com.promptforge.studio.llm.dto.ModelCatalogResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LiveHttpSmokeTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldServeHealthModelsAndExecutePromptOverRealHttp() {
        ResponseEntity<Map> health = restTemplate.getForEntity("/actuator/health", Map.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).containsEntry("status", "UP");

        ResponseEntity<ModelCatalogResponse> models =
                restTemplate.getForEntity("/api/v1/models", ModelCatalogResponse.class);
        assertThat(models.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(models.getBody()).isNotNull();
        assertThat(models.getBody().activeProvider()).isEqualTo("mock");
        assertThat(models.getBody().models()).isNotEmpty();

        RunPromptRequest request = new RunPromptRequest(
                Map.of("language", "Java 21", "code", "public record HealthCheck(String status) {}"),
                null,
                null,
                null,
                null,
                false
        );

        ResponseEntity<ExecutionResponse> execution = restTemplate.postForEntity(
                "/api/v1/prompts/1/versions/1/run",
                request,
                ExecutionResponse.class
        );
        assertThat(execution.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(execution.getBody()).isNotNull();
        assertThat(execution.getBody().status()).isEqualTo(ExecutionStatus.SUCCESS);
        assertThat(execution.getBody().tokenSource()).isEqualTo(TokenSource.ACTUAL);
        assertThat(execution.getBody().effectiveInputTokens()).isPositive();
    }
}
