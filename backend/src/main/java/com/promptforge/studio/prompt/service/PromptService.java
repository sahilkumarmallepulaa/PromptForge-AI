package com.promptforge.studio.prompt.service;

import com.promptforge.studio.common.exception.ResourceNotFoundException;
import com.promptforge.studio.comparison.repository.PromptComparisonRepository;
import com.promptforge.studio.execution.repository.LlmExecutionRepository;
import com.promptforge.studio.llm.config.LlmProperties;
import com.promptforge.studio.llm.token.TokenEstimator;
import com.promptforge.studio.prompt.dto.CreatePromptRequest;
import com.promptforge.studio.prompt.dto.CreateVersionRequest;
import com.promptforge.studio.prompt.dto.PromptDetailResponse;
import com.promptforge.studio.prompt.dto.PromptSummaryResponse;
import com.promptforge.studio.prompt.dto.PromptVersionResponse;
import com.promptforge.studio.prompt.dto.UpdatePromptRequest;
import com.promptforge.studio.prompt.entity.Prompt;
import com.promptforge.studio.prompt.entity.PromptCategory;
import com.promptforge.studio.prompt.entity.PromptVersion;
import com.promptforge.studio.prompt.repository.PromptRepository;
import com.promptforge.studio.prompt.repository.PromptVersionRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromptService {

    private static final BigDecimal DEFAULT_TEMPERATURE = new BigDecimal("0.30");
    private static final int DEFAULT_MAX_TOKENS = 1500;

    private final PromptRepository promptRepository;
    private final PromptVersionRepository versionRepository;
    private final LlmExecutionRepository executionRepository;
    private final PromptComparisonRepository comparisonRepository;
    private final PromptTemplateRenderer templateRenderer;
    private final TokenEstimator tokenEstimator;
    private final LlmProperties llmProperties;

    public PromptService(
            PromptRepository promptRepository,
            PromptVersionRepository versionRepository,
            LlmExecutionRepository executionRepository,
            PromptComparisonRepository comparisonRepository,
            PromptTemplateRenderer templateRenderer,
            TokenEstimator tokenEstimator,
            LlmProperties llmProperties
    ) {
        this.promptRepository = promptRepository;
        this.versionRepository = versionRepository;
        this.executionRepository = executionRepository;
        this.comparisonRepository = comparisonRepository;
        this.templateRenderer = templateRenderer;
        this.tokenEstimator = tokenEstimator;
        this.llmProperties = llmProperties;
    }

    @Transactional(readOnly = true)
    public List<PromptSummaryResponse> listPrompts(String search, PromptCategory category, Boolean archived) {
        String searchPattern = (search == null || search.isBlank())
                ? null
                : "%" + search.trim().toLowerCase() + "%";
        List<Prompt> prompts = promptRepository.findFiltered(searchPattern, category, archived);
        if (prompts.isEmpty()) {
            return List.of();
        }
        List<Long> promptIds = prompts.stream().map(Prompt::getId).toList();
        Map<Long, List<PromptVersion>> versionsByPromptId = versionRepository
                .findByPromptIdInOrderByPromptIdAscVersionNumberDesc(promptIds)
                .stream()
                .collect(Collectors.groupingBy(v -> v.getPrompt().getId()));
        return prompts.stream()
                .map(prompt -> toSummaryResponse(prompt, versionsByPromptId.getOrDefault(prompt.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PromptDetailResponse getPrompt(Long id) {
        Prompt prompt = findPromptOrThrow(id);
        return toDetailResponse(prompt);
    }

    @Transactional
    public PromptDetailResponse createPrompt(CreatePromptRequest request) {
        Prompt prompt = new Prompt();
        prompt.setTitle(request.title().trim());
        prompt.setDescription(trimToNull(request.description()));
        prompt.setCategory(request.category());
        prompt.setTags(normalizeTags(request.tags()));
        prompt.setArchived(false);
        prompt = promptRepository.save(prompt);

        PromptVersion v1 = new PromptVersion();
        v1.setPrompt(prompt);
        v1.setVersionNumber(1);
        v1.setSystemPrompt(trimToNull(request.systemPrompt()));
        v1.setUserTemplate(request.userTemplate().trim());
        v1.setModelName(resolveModelName(request.modelName(), null));
        v1.setTemperature(request.temperature() != null ? request.temperature() : DEFAULT_TEMPERATURE);
        v1.setMaxTokens(request.maxTokens() != null ? request.maxTokens() : DEFAULT_MAX_TOKENS);
        v1.setChangeNote(request.changeNote() != null && !request.changeNote().isBlank()
                ? request.changeNote().trim()
                : "Initial version");
        v1 = versionRepository.save(v1);

        prompt.setActiveVersionId(v1.getId());
        prompt = promptRepository.save(prompt);

        return toDetailResponse(prompt);
    }

    @Transactional
    public PromptDetailResponse updatePrompt(Long id, UpdatePromptRequest request) {
        Prompt prompt = findPromptOrThrow(id);
        prompt.setTitle(request.title().trim());
        prompt.setDescription(trimToNull(request.description()));
        prompt.setCategory(request.category());
        prompt.setTags(normalizeTags(request.tags()));
        if (request.archived() != null) {
            prompt.setArchived(request.archived());
        }
        prompt = promptRepository.save(prompt);
        return toDetailResponse(prompt);
    }

    @Transactional
    public void deletePrompt(Long id) {
        findPromptOrThrow(id);
        List<Long> versionIds = versionRepository.findByPromptIdOrderByVersionNumberDesc(id)
                .stream()
                .map(PromptVersion::getId)
                .toList();
        if (!versionIds.isEmpty()) {
            comparisonRepository.clearVersionARefs(versionIds);
            comparisonRepository.clearVersionBRefs(versionIds);
            executionRepository.clearPromptVersionRefs(versionIds);
        }
        versionRepository.deleteByPromptId(id);
        promptRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<PromptVersionResponse> listVersions(Long promptId) {
        Prompt prompt = findPromptOrThrow(promptId);
        return versionRepository.findByPromptIdOrderByVersionNumberDesc(promptId)
                .stream()
                .map(version -> toVersionResponse(version, prompt.getActiveVersionId()))
                .toList();
    }

    @Transactional
    public PromptVersionResponse createVersion(Long promptId, CreateVersionRequest request) {
        Prompt prompt = findPromptOrThrow(promptId);
        List<PromptVersion> existingVersions = versionRepository.findByPromptIdOrderByVersionNumberDesc(promptId);
        PromptVersion latest = existingVersions.isEmpty() ? null : existingVersions.get(0);

        int nextVersionNumber = versionRepository.findMaxVersionNumberByPromptId(promptId) + 1;

        PromptVersion version = new PromptVersion();
        version.setPrompt(prompt);
        version.setVersionNumber(nextVersionNumber);
        version.setSystemPrompt(trimToNull(request.systemPrompt()));
        version.setUserTemplate(request.userTemplate().trim());
        version.setModelName(resolveModelName(request.modelName(), latest != null ? latest.getModelName() : null));
        version.setTemperature(request.temperature() != null
                ? request.temperature()
                : (latest != null ? latest.getTemperature() : DEFAULT_TEMPERATURE));
        version.setMaxTokens(request.maxTokens() != null
                ? request.maxTokens()
                : (latest != null ? latest.getMaxTokens() : DEFAULT_MAX_TOKENS));
        version.setChangeNote(trimToNull(request.changeNote()));
        version = versionRepository.save(version);

        boolean shouldActivate = request.activate() == null || request.activate();
        if (shouldActivate || prompt.getActiveVersionId() == null) {
            prompt.setActiveVersionId(version.getId());
        }
        prompt.touch();
        promptRepository.save(prompt);

        return toVersionResponse(version, prompt.getActiveVersionId());
    }

    @Transactional
    public PromptDetailResponse activateVersion(Long promptId, Long versionId) {
        Prompt prompt = findPromptOrThrow(promptId);
        PromptVersion version = findVersionOrThrow(promptId, versionId);
        prompt.setActiveVersionId(version.getId());
        prompt.touch();
        promptRepository.save(prompt);
        return toDetailResponse(prompt);
    }

    @Transactional(readOnly = true)
    public Prompt findPromptOrThrow(Long id) {
        return promptRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prompt not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public PromptVersion findVersionOrThrow(Long promptId, Long versionId) {
        findPromptOrThrow(promptId);
        return versionRepository.findByIdAndPromptId(versionId, promptId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Prompt version " + versionId + " not found for prompt " + promptId
                ));
    }

    @Transactional(readOnly = true)
    public PromptVersion findVersionByIdOrThrow(Long versionId) {
        return versionRepository.findByIdWithPrompt(versionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Prompt version not found with id: " + versionId
                ));
    }

    private PromptSummaryResponse toSummaryResponse(Prompt prompt, List<PromptVersion> versions) {
        PromptVersion active = versions.stream()
                .filter(v -> Objects.equals(v.getId(), prompt.getActiveVersionId()))
                .findFirst()
                .orElse(versions.isEmpty() ? null : versions.get(0));

        return new PromptSummaryResponse(
                prompt.getId(),
                prompt.getTitle(),
                prompt.getDescription(),
                prompt.getCategory(),
                prompt.getTags(),
                prompt.getActiveVersionId(),
                active != null ? active.getVersionNumber() : null,
                active != null ? active.getModelName() : null,
                versions.size(),
                prompt.isArchived(),
                prompt.getCreatedAt(),
                prompt.getUpdatedAt()
        );
    }

    private PromptDetailResponse toDetailResponse(Prompt prompt) {
        List<PromptVersionResponse> versions = versionRepository.findByPromptIdOrderByVersionNumberDesc(prompt.getId())
                .stream()
                .map(version -> toVersionResponse(version, prompt.getActiveVersionId()))
                .toList();

        return new PromptDetailResponse(
                prompt.getId(),
                prompt.getTitle(),
                prompt.getDescription(),
                prompt.getCategory(),
                prompt.getTags(),
                prompt.getActiveVersionId(),
                prompt.isArchived(),
                prompt.getCreatedAt(),
                prompt.getUpdatedAt(),
                versions
        );
    }

    private PromptVersionResponse toVersionResponse(PromptVersion version, Long activeVersionId) {
        List<String> variables = templateRenderer.extractVariables(version.getUserTemplate());
        int estimatedTokens = tokenEstimator.estimateChatPromptTokens(
                version.getSystemPrompt(),
                version.getUserTemplate()
        );
        return new PromptVersionResponse(
                version.getId(),
                version.getPrompt().getId(),
                version.getVersionNumber(),
                version.getSystemPrompt(),
                version.getUserTemplate(),
                variables,
                version.getModelName(),
                version.getTemperature(),
                version.getMaxTokens(),
                version.getChangeNote(),
                estimatedTokens,
                Objects.equals(version.getId(), activeVersionId),
                version.getCreatedAt()
        );
    }

    private String resolveModelName(String requested, String fallback) {
        if (requested != null && !requested.isBlank()) {
            return requested.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return llmProperties.getDefaultModel();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return null;
        }
        String normalized = java.util.Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return normalized.isEmpty() ? null : normalized;
    }
}
