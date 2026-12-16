import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import App from '../App';
import { EvaluationsPage } from '../pages/EvaluationsPage';
import { PromptLibraryPage } from '../pages/PromptLibraryPage';

const mockCatalog = {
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
  ],
};

const mockPromptSummary = {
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
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
};

const mockPromptDetail = {
  id: 1,
  title: 'Spring Boot Code Reviewer',
  description: 'Reviews Java services',
  category: 'CODE_REVIEW',
  tags: 'java,spring',
  activeVersionId: 10,
  archived: false,
  createdAt: '2026-12-07T10:00:00Z',
  updatedAt: '2026-12-07T10:00:00Z',
  versions: [
    {
      id: 10,
      promptId: 1,
      versionNumber: 1,
      systemPrompt: 'You are a reviewer.',
      userTemplate: 'Review {{code}}',
      detectedVariables: ['code'],
      modelName: 'gpt-4o-mini',
      temperature: 0.2,
      maxTokens: 1500,
      changeNote: 'Initial',
      estimatedTemplateTokens: 12,
      active: true,
      createdAt: '2026-12-07T10:00:00Z',
    },
  ],
};

const mockExecution = {
  id: 501,
  promptId: 1,
  promptTitle: 'Spring Boot Code Reviewer',
  promptVersionId: 10,
  versionNumber: 1,
  purpose: 'SINGLE_RUN',
  provider: 'mock',
  modelName: 'gpt-4o-mini',
  renderedSystemPrompt: 'You are a reviewer.',
  renderedUserPrompt: 'Review class Demo {}',
  responseText: 'Reviewed cleanly.',
  estimatedInputTokens: 20,
  estimatedOutputTokens: 10,
  actualInputTokens: 20,
  actualOutputTokens: 10,
  tokenSource: 'ACTUAL',
  effectiveInputTokens: 20,
  effectiveOutputTokens: 10,
  estimatedCostUsd: 0.00001,
  latencyMs: 12,
  status: 'SUCCESS',
  errorMessage: null,
  createdAt: '2026-12-08T10:00:00Z',
};

const mockRuleEvaluation = {
  id: 701,
  comparisonId: null,
  targetExecutionId: 501,
  judgeExecutionId: null,
  evaluationMode: 'DETERMINISTIC_RULE_BASED',
  rubricName: 'SOFTWARE_DEV_STANDARD',
  correctnessScore: 4,
  completenessScore: 4,
  adherenceScore: 4,
  clarityScore: 4,
  overallScore: 80,
  strengths: 'Concise findings.',
  weaknesses: 'Rule-based scoring.',
  improvementSuggestions: 'Add examples.',
  evaluatorModel: 'deterministic-rubric-v1',
  judgeTokens: null,
  judgeTokenSource: null,
  judgeEstimatedCostUsd: null,
  createdAt: '2026-12-08T10:01:00Z',
};

const mockAiEvaluation = {
  id: 702,
  comparisonId: null,
  targetExecutionId: 501,
  judgeExecutionId: 502,
  evaluationMode: 'AI_LLM_JUDGE',
  rubricName: 'SOFTWARE_DEV_STANDARD',
  correctnessScore: 5,
  completenessScore: 5,
  adherenceScore: 4,
  clarityScore: 5,
  overallScore: 96,
  strengths: 'Thorough coverage.',
  weaknesses: 'None.',
  improvementSuggestions: 'Keep concise.',
  evaluatorModel: 'gpt-4o-mini',
  judgeTokens: 150,
  judgeTokenSource: 'ACTUAL',
  judgeEstimatedCostUsd: 0.00005,
  createdAt: '2026-12-08T10:02:00Z',
};

const mockOverview = {
  totalExecutions: 1,
  successfulExecutions: 1,
  failedExecutions: 0,
  totalComparisons: 0,
  completedComparisons: 0,
  partialFailureComparisons: 0,
  totalEvaluations: 1,
  aiJudgeEvaluations: 0,
  deterministicRuleEvaluations: 1,
  averageEvaluationScore: 80,
  actualExecutionCount: 1,
  actualInputTokens: 20,
  actualOutputTokens: 10,
  actualTotalTokens: 30,
  estimatedExecutionCount: 0,
  estimatedInputTokens: 0,
  estimatedOutputTokens: 0,
  estimatedTotalTokens: 0,
  totalEstimatedCostUsd: 0.00001,
  modelBreakdown: [],
  promptPerformance: [],
  recentComparisons: [],
};

function stubAppFetch() {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    const url = typeof input === 'string' ? input : input.toString();
    if (url.includes('/api/v1/models')) {
      return new Response(JSON.stringify(mockCatalog), { status: 200 });
    }
    if (url.includes('/api/v1/analytics/overview')) {
      return new Response(JSON.stringify(mockOverview), { status: 200 });
    }
    if (url.includes('/api/v1/evaluations')) {
      return new Response(JSON.stringify([mockRuleEvaluation]), { status: 200 });
    }
    if (url.includes('/api/v1/executions')) {
      return new Response(JSON.stringify([mockExecution]), { status: 200 });
    }
    if (url.includes('/api/v1/comparisons')) {
      return new Response(JSON.stringify([]), { status: 200 });
    }
    if (url.includes('/api/v1/prompts/1/executions')) {
      return new Response(JSON.stringify([]), { status: 200 });
    }
    if (url.endsWith('/api/v1/prompts/1')) {
      return new Response(JSON.stringify(mockPromptDetail), { status: 200 });
    }
    return new Response(JSON.stringify([mockPromptSummary]), { status: 200 });
  });
}

describe('Routes, Evaluations & Prompt CRUD Workflows', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    window.history.pushState({}, '', '/');
  });

  it.each([
    ['/', /Prompt Library & Playground/i],
    ['/compare', /Prompt A\/B Comparison/i],
    ['/evaluations', /Evaluation Engine & Rubric History/i],
    ['/analytics', /Comparison & Token Analytics/i],
    ['/tasks', /Requirement Task Breakdown/i],
    ['/nonexistent-route', /Prompt Library & Playground/i],
  ])('renders expected page for route %s', async (path, expectedHeading) => {
    stubAppFetch();
    window.history.pushState({}, '', path);

    render(<App />);

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: expectedHeading })).toBeInTheDocument();
    });
  });

  it('filters evaluations by mode and submits new rubric evaluation', async () => {
    const evals = [mockRuleEvaluation, mockAiEvaluation];
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/v1/evaluations') && init?.method === 'POST') {
        return new Response(JSON.stringify(mockRuleEvaluation), { status: 201 });
      }
      if (url.includes('/api/v1/evaluations')) {
        return new Response(JSON.stringify(evals), { status: 200 });
      }
      if (url.includes('/api/v1/executions')) {
        return new Response(JSON.stringify([mockExecution]), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <EvaluationsPage catalog={mockCatalog} />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Persisted Evaluations (2)')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'AI Judge' }));
    expect(screen.getByText('Persisted Evaluations (1)')).toBeInTheDocument();
    expect(screen.getByText('96.00')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'All Modes' }));
    expect(screen.getByText('Persisted Evaluations (2)')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Run Rubric Evaluation/i }));

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledWith(
        '/api/v1/evaluations',
        expect.objectContaining({ method: 'POST' })
      );
    });
  });

  it('supports prompt creation, metadata editing, version creation, and deletion', async () => {
    let summaries = [mockPromptSummary];
    let detail = mockPromptDetail;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url === '/api/v1/prompts' && method === 'POST') {
        const created = {
          ...mockPromptDetail,
          id: 2,
          title: 'Migration Validator',
          versions: [
            {
              ...mockPromptDetail.versions[0],
              id: 20,
              promptId: 2,
            },
          ],
        };
        summaries = [
          mockPromptSummary,
          { ...mockPromptSummary, id: 2, title: 'Migration Validator', activeVersionId: 20 },
        ];
        detail = created;
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url === '/api/v1/prompts/2' && method === 'PUT') {
        detail = { ...detail, title: 'Migration Validator Updated' };
        summaries = summaries.map((s) =>
          s.id === 2 ? { ...s, title: 'Migration Validator Updated' } : s
        );
        return new Response(JSON.stringify(detail), { status: 200 });
      }
      if (url === '/api/v1/prompts/2/versions' && method === 'POST') {
        const newVersion = {
          ...detail.versions[0],
          id: 21,
          versionNumber: 2,
          userTemplate: 'Verify {{schema}}',
          detectedVariables: ['schema'],
          active: true,
        };
        detail = {
          ...detail,
          activeVersionId: 21,
          versions: [newVersion, { ...detail.versions[0], active: false }],
        };
        return new Response(JSON.stringify(newVersion), { status: 201 });
      }
      if (url === '/api/v1/prompts/2' && method === 'DELETE') {
        summaries = [mockPromptSummary];
        detail = mockPromptDetail;
        return new Response(null, { status: 204 });
      }
      if (url.includes('/executions')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/2')) {
        return new Response(JSON.stringify(detail), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(mockPromptDetail), { status: 200 });
      }
      return new Response(JSON.stringify(summaries), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptLibraryPage catalog={mockCatalog} />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(
        screen.getAllByRole('heading', { name: 'Spring Boot Code Reviewer' }).length
      ).toBeGreaterThanOrEqual(2);
    });

    // Create new prompt with default maxTokens (1500)
    await user.click(screen.getByRole('button', { name: /New Prompt/i }));
    const titleField = screen.getByLabelText(/Prompt Title \*/i);
    await user.clear(titleField);
    await user.type(titleField, 'Migration Validator');
    await user.click(screen.getByRole('button', { name: /Create Prompt \(v1\)/i }));

    await waitFor(() => {
      expect(
        screen.getAllByRole('heading', { name: 'Migration Validator' }).length
      ).toBeGreaterThanOrEqual(2);
    });

    // Edit metadata
    await user.click(screen.getByRole('button', { name: /Edit Metadata/i }));
    const editTitleField = screen.getByLabelText(/Prompt Title \*/i);
    await user.clear(editTitleField);
    await user.type(editTitleField, 'Migration Validator Updated');
    await user.click(screen.getByRole('button', { name: /Save Metadata/i }));

    await waitFor(() => {
      expect(
        screen.getAllByRole('heading', { name: 'Migration Validator Updated' }).length
      ).toBeGreaterThanOrEqual(2);
    });

    // Create new immutable version with default maxTokens (1500)
    await user.click(screen.getByRole('button', { name: /Create New Version/i }));
    await user.click(screen.getByRole('button', { name: /Save Immutable Version/i }));

    await waitFor(() => {
      expect(
        screen.getByText(/Created and activated immutable version v2\./i)
      ).toBeInTheDocument();
    });

    // Delete prompt
    await user.click(screen.getByRole('button', { name: /^Delete$/i }));
    const confirmDialog = screen.getByRole('dialog');
    await user.click(within(confirmDialog).getByRole('button', { name: /^Delete$/i }));

    await waitFor(() => {
      expect(
        screen.getAllByRole('heading', { name: 'Spring Boot Code Reviewer' }).length
      ).toBeGreaterThanOrEqual(1);
    });
  });

  it('surfaces backend fieldErrors details in modal alert when validation fails', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url === '/api/v1/prompts' && init?.method === 'POST') {
        return new Response(
          JSON.stringify({
            status: 400,
            error: 'Bad Request',
            message: 'Validation failed',
            fieldErrors: { maxTokens: 'Max tokens must be >= 64' },
          }),
          { status: 400 }
        );
      }
      if (url.includes('/executions')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(mockPromptDetail), { status: 200 });
      }
      return new Response(JSON.stringify([mockPromptSummary]), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptLibraryPage catalog={mockCatalog} />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(
        screen.getAllByRole('heading', { name: 'Spring Boot Code Reviewer' }).length
      ).toBeGreaterThanOrEqual(2);
    });

    await user.click(screen.getByRole('button', { name: /New Prompt/i }));
    const titleField = screen.getByLabelText(/Prompt Title \*/i);
    await user.type(titleField, 'Invalid Prompt');
    await user.click(screen.getByRole('button', { name: /Create Prompt \(v1\)/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        /Validation failed: Max tokens must be >= 64/i
      );
    });
  });
});
