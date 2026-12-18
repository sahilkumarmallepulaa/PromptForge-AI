import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import { PromptComparePage } from '../pages/PromptComparePage';
import { PromptLibraryPage } from '../pages/PromptLibraryPage';

const multiModelCatalog = {
  activeProvider: 'mock',
  defaultModel: 'gpt-4o-mini',
  apiKeyConfigured: false,
  models: [
    {
      name: 'gpt-4o-mini',
      displayName: 'GPT-4o mini',
      providerLabel: 'OpenAI Compatible',
      inputCostPer1m: 0.15,
      outputCostPer1m: 0.6,
    },
    {
      name: 'gpt-4o',
      displayName: 'GPT-4o',
      providerLabel: 'OpenAI Compatible',
      inputCostPer1m: 2.5,
      outputCostPer1m: 10.0,
    },
  ],
};

const promptSummary1 = {
  id: 1,
  title: 'Spring Boot Code Reviewer',
  description: 'Reviews Java services',
  category: 'CODE_REVIEW',
  tags: 'java,spring',
  activeVersionId: 10,
  activeVersionNumber: 1,
  activeModelName: 'gpt-4o-mini',
  versionCount: 1,
  archived: false,
  createdAt: '2026-12-08T08:00:00Z',
  updatedAt: '2026-12-08T08:00:00Z',
};

const promptDetailWithTwoVersions = {
  id: 1,
  title: 'Spring Boot Code Reviewer',
  description: 'Reviews Java services',
  category: 'CODE_REVIEW',
  tags: 'java,spring',
  activeVersionId: 10,
  archived: false,
  createdAt: '2026-12-08T08:00:00Z',
  updatedAt: '2026-12-08T08:00:00Z',
  versions: [
    {
      id: 10,
      promptId: 1,
      versionNumber: 1,
      systemPrompt: 'You are a Java reviewer.',
      userTemplate: 'Review {{code}} carefully.',
      detectedVariables: ['code'],
      modelName: 'gpt-4o-mini',
      temperature: 0.2,
      maxTokens: 1500,
      changeNote: 'Initial v1',
      estimatedTemplateTokens: 20,
      active: true,
      createdAt: '2026-12-08T08:00:00Z',
    },
    {
      id: 11,
      promptId: 1,
      versionNumber: 2,
      systemPrompt: 'You are a concise Java reviewer.',
      userTemplate: 'Audit {{code}}.',
      detectedVariables: ['code'],
      modelName: 'gpt-4o-mini',
      temperature: 0.2,
      maxTokens: 1500,
      changeNote: 'Token efficient v2',
      estimatedTemplateTokens: 14,
      active: false,
      createdAt: '2026-12-08T09:00:00Z',
    },
  ],
};

describe('Prompt optimization and shared comparison settings', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('optimizes a prompt version side-by-side and saves an immutable new version', async () => {
    let currentDetail = {
      ...promptDetailWithTwoVersions,
      versions: [promptDetailWithTwoVersions.versions[0]],
    };
    let summaries = [promptSummary1];
    let capturedOptimizePayload = null;
    let capturedCreateVersionPayload = null;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url === '/api/v1/prompts/1/versions/10/optimize' && method === 'POST') {
        capturedOptimizePayload = JSON.parse(init.body);
        return new Response(
          JSON.stringify({
            promptId: 1,
            sourceVersionId: 10,
            sourceVersionNumber: 1,
            objective: 'TOKEN_EFFICIENCY',
            optimizationMode: 'MOCK_RULE_BASED',
            provider: 'mock',
            modelName: 'gpt-4o-mini',
            originalSystemPrompt: 'You are a Java reviewer.',
            originalUserTemplate: 'Review {{code}} carefully.',
            originalEstimatedTokens: 24,
            optimizedSystemPrompt: 'Be concise. Review Java.',
            optimizedUserTemplate: 'Review {{code}} for defects.',
            optimizedEstimatedTokens: 18,
            detectedVariables: ['code'],
            rationale: 'Removed filler words while preserving {{code}}.',
            suggestedChangeNote: 'Optimized v1 for Token Efficiency & Cost Reduction',
            tokenSource: 'ESTIMATED',
            effectiveInputTokens: 24,
            effectiveOutputTokens: 18,
            estimatedCostUsd: 0,
            latencyMs: 2,
          }),
          { status: 200 }
        );
      }

      if (url === '/api/v1/prompts/1/versions' && method === 'POST') {
        capturedCreateVersionPayload = JSON.parse(init.body);
        const createdV2 = {
          id: 11,
          promptId: 1,
          versionNumber: 2,
          systemPrompt: capturedCreateVersionPayload.systemPrompt,
          userTemplate: capturedCreateVersionPayload.userTemplate,
          detectedVariables: ['code'],
          modelName: capturedCreateVersionPayload.modelName,
          temperature: capturedCreateVersionPayload.temperature,
          maxTokens: capturedCreateVersionPayload.maxTokens,
          changeNote: capturedCreateVersionPayload.changeNote,
          estimatedTemplateTokens: 18,
          active: true,
          createdAt: '2026-12-08T10:00:00Z',
        };
        currentDetail = {
          ...currentDetail,
          activeVersionId: 11,
          versions: [createdV2, { ...currentDetail.versions[0], active: false }],
        };
        summaries = [
          {
            ...promptSummary1,
            activeVersionId: 11,
            activeVersionNumber: 2,
            versionCount: 2,
          },
        ];
        return new Response(JSON.stringify(createdV2), { status: 201 });
      }

      if (url.includes('/executions')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(currentDetail), { status: 200 });
      }
      return new Response(JSON.stringify(summaries), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptLibraryPage catalog={multiModelCatalog} />
      </MemoryRouter>
    );

    const optimizeBtn = await screen.findByRole('button', { name: /Optimize v1/i });
    await user.click(optimizeBtn);

    await user.selectOptions(screen.getByLabelText(/Optimization Objective/i), 'TOKEN_EFFICIENCY');
    await user.type(screen.getByLabelText(/Additional Guidance/i), 'Keep concise');
    await user.click(screen.getByRole('button', { name: /Generate Optimization/i }));

    await waitFor(() => {
      expect(screen.getByText(/Original \(v1\)/i)).toBeInTheDocument();
      expect(screen.getByText(/Optimized Draft \(v2\)/i)).toBeInTheDocument();
      expect(screen.getByText(/Removed filler words while preserving \{\{code\}\}\./)).toBeInTheDocument();
    });

    expect(capturedOptimizePayload).toMatchObject({
      objective: 'TOKEN_EFFICIENCY',
      additionalInstructions: 'Keep concise',
    });

    await user.click(screen.getByRole('button', { name: /Save as New Version \(v2\)/i }));

    await waitFor(() => {
      expect(screen.getByText(/Saved optimized prompt as immutable version v2 \(v1 preserved\)\./i)).toBeInTheDocument();
    });

    expect(capturedCreateVersionPayload).toMatchObject({
      systemPrompt: 'Be concise. Review Java.',
      userTemplate: 'Review {{code}} for defects.',
      activate: true,
    });
  });

  it('sends shared model, temperature, and max tokens overrides in A/B comparisons', async () => {
    let capturedComparePayload = null;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url === '/api/v1/comparisons' && method === 'POST') {
        capturedComparePayload = JSON.parse(init.body);
        return new Response(
          JSON.stringify({
            id: 77,
            title: 'Shared Model Compare',
            taskInput: null,
            variables: { code: 'class Foo {}' },
            status: 'COMPLETED',
            versionAId: 10,
            promptATitle: 'Spring Boot Code Reviewer',
            versionANumber: 1,
            versionBId: 11,
            promptBTitle: 'Spring Boot Code Reviewer',
            versionBNumber: 2,
            executionA: {
              id: 301,
              provider: 'mock',
              modelName: 'gpt-4o',
              responseText: 'Output A',
              estimatedInputTokens: 20,
              estimatedOutputTokens: 15,
              actualInputTokens: 20,
              actualOutputTokens: 15,
              tokenSource: 'ACTUAL',
              effectiveInputTokens: 20,
              effectiveOutputTokens: 15,
              estimatedCostUsd: 0.0002,
              latencyMs: 12,
              status: 'SUCCESS',
              errorMessage: null,
              createdAt: '2026-12-08T10:00:00Z',
            },
            executionB: {
              id: 302,
              provider: 'mock',
              modelName: 'gpt-4o',
              responseText: 'Output B',
              estimatedInputTokens: 16,
              estimatedOutputTokens: 14,
              actualInputTokens: 16,
              actualOutputTokens: 14,
              tokenSource: 'ACTUAL',
              effectiveInputTokens: 16,
              effectiveOutputTokens: 14,
              estimatedCostUsd: 0.00018,
              latencyMs: 11,
              status: 'SUCCESS',
              errorMessage: null,
              createdAt: '2026-12-08T10:00:00Z',
            },
            evaluationA: null,
            evaluationB: null,
            winnerSide: null,
            winnerReason: null,
            createdAt: '2026-12-08T10:00:00Z',
          }),
          { status: 201 }
        );
      }
      if (url.includes('/api/v1/comparisons?')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(promptDetailWithTwoVersions), { status: 200 });
      }
      return new Response(JSON.stringify([promptSummary1]), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptComparePage catalog={multiModelCatalog} />
      </MemoryRouter>
    );

    const sharedModelSelect = await screen.findByLabelText(/Shared Model Override/i);
    await user.selectOptions(sharedModelSelect, 'gpt-4o');
    await user.type(screen.getByLabelText(/Shared Temperature/i), '0.15');
    await user.type(screen.getByLabelText(/Shared Max Tokens/i), '900');

    const codeInput = screen.getByLabelText(/Variable.*\{\{code\}\}/i);
    await user.type(codeInput, 'class Foo');

    await user.click(screen.getByRole('button', { name: /Run A\/B Comparison/i }));

    await waitFor(() => {
      expect(screen.getByText('Output A')).toBeInTheDocument();
      expect(screen.getByText('Output B')).toBeInTheDocument();
    });

    expect(capturedComparePayload).toMatchObject({
      sharedModelOverride: 'gpt-4o',
      temperatureOverride: 0.15,
      maxTokensOverride: 900,
    });
    expect(capturedComparePayload.modelAOverride).toBeUndefined();
    expect(capturedComparePayload.modelBOverride).toBeUndefined();
  });
});
