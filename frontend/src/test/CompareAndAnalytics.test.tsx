import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import { RubricScoreCard } from '../components/evaluation/RubricScoreCard';
import { AnalyticsPage } from '../pages/AnalyticsPage';
import { PromptComparePage } from '../pages/PromptComparePage';
import type {
  AnalyticsOverview,
  ComparisonResult,
  EvaluationResult,
  ModelCatalog,
  PromptDetail,
  PromptSummary,
} from '../types/domain';

const mockCatalog: ModelCatalog = {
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

const promptSummaries: PromptSummary[] = [
  {
    id: 1,
    title: 'Spring Boot Code Reviewer',
    description: 'Reviews Java services',
    category: 'CODE_REVIEW',
    tags: 'java',
    activeVersionId: 10,
    activeVersionNumber: 1,
    activeModelName: 'gpt-4o-mini',
    versionCount: 2,
    archived: false,
    createdAt: '2026-12-08T08:00:00Z',
    updatedAt: '2026-12-08T08:00:00Z',
  },
];

const promptDetail1: PromptDetail = {
  id: 1,
  title: 'Spring Boot Code Reviewer',
  description: 'Reviews Java services',
  category: 'CODE_REVIEW',
  tags: 'java',
  activeVersionId: 10,
  archived: false,
  createdAt: '2026-12-08T08:00:00Z',
  updatedAt: '2026-12-08T08:00:00Z',
  versions: [
    {
      id: 10,
      promptId: 1,
      versionNumber: 1,
      systemPrompt: 'Review Java code.',
      userTemplate: 'Review {{code}}',
      detectedVariables: ['code'],
      modelName: 'gpt-4o-mini',
      temperature: 0.2,
      maxTokens: 1500,
      changeNote: 'v1',
      estimatedTemplateTokens: 15,
      active: true,
      createdAt: '2026-12-08T08:00:00Z',
    },
    {
      id: 11,
      promptId: 1,
      versionNumber: 2,
      systemPrompt: 'Strictly review Java 21 code.',
      userTemplate: 'Strictly review {{code}}',
      detectedVariables: ['code'],
      modelName: 'gpt-4o-mini',
      temperature: 0,
      maxTokens: 1500,
      changeNote: 'v2',
      estimatedTemplateTokens: 18,
      active: false,
      createdAt: '2026-12-08T08:30:00Z',
    },
  ],
};

const partialComparison: ComparisonResult = {
  id: 55,
  title: 'Spring Boot Code Reviewer v1 vs v2',
  taskInput: null,
  variables: { code: 'class Order {}' },
  status: 'PARTIAL_FAILURE',
  versionAId: 10,
  promptATitle: 'Spring Boot Code Reviewer',
  versionANumber: 1,
  versionBId: 11,
  promptBTitle: 'Spring Boot Code Reviewer',
  versionBNumber: 2,
  executionA: {
    id: 201,
    promptId: 1,
    promptTitle: 'Spring Boot Code Reviewer',
    promptVersionId: 10,
    versionNumber: 1,
    purpose: 'COMPARISON',
    provider: 'mock',
    modelName: 'gpt-4o-mini',
    renderedSystemPrompt: 'Review Java code.',
    renderedUserPrompt: 'Review class Order {}',
    responseText: '### Review\n- Validate inputs.',
    estimatedInputTokens: 20,
    estimatedOutputTokens: 12,
    actualInputTokens: 20,
    actualOutputTokens: 12,
    tokenSource: 'ACTUAL',
    effectiveInputTokens: 20,
    effectiveOutputTokens: 12,
    estimatedCostUsd: 0.00001,
    latencyMs: 22,
    status: 'SUCCESS',
    errorMessage: null,
    createdAt: '2026-12-08T09:00:00Z',
  },
  executionB: {
    id: 202,
    promptId: 1,
    promptTitle: 'Spring Boot Code Reviewer',
    promptVersionId: 11,
    versionNumber: 2,
    purpose: 'COMPARISON',
    provider: 'openai-compatible',
    modelName: 'gpt-4o',
    renderedSystemPrompt: 'Strictly review Java 21 code.',
    renderedUserPrompt: 'Strictly review class Order {}',
    responseText: null,
    estimatedInputTokens: 22,
    estimatedOutputTokens: 0,
    actualInputTokens: null,
    actualOutputTokens: null,
    tokenSource: 'ESTIMATED',
    effectiveInputTokens: 22,
    effectiveOutputTokens: 0,
    estimatedCostUsd: 0,
    latencyMs: null,
    status: 'FAILED',
    errorMessage: 'Upstream LLM provider returned HTTP 429: Rate limit exceeded',
    createdAt: '2026-12-08T09:00:01Z',
  },
  evaluationA: {
    id: 301,
    comparisonId: 55,
    targetExecutionId: 201,
    judgeExecutionId: null,
    evaluationMode: 'DETERMINISTIC_RULE_BASED',
    rubricName: 'SOFTWARE_DEV_STANDARD',
    correctnessScore: 4,
    completenessScore: 3,
    adherenceScore: 4,
    clarityScore: 4,
    overallScore: 75,
    strengths: 'Structured review bullets.',
    weaknesses: 'Rule-based check only.',
    improvementSuggestions: 'Add null checks example.',
    evaluatorModel: 'deterministic-rubric-v1',
    judgeTokens: null,
    judgeTokenSource: null,
    judgeEstimatedCostUsd: null,
    createdAt: '2026-12-08T09:00:01Z',
  },
  evaluationB: null,
  winnerSide: 'SIDE_A',
  winnerReason: 'Prompt A succeeded while Prompt B failed to execute.',
  createdAt: '2026-12-08T09:00:01Z',
};

describe('Day 2 Compare, Evaluation & Analytics UI', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('submits comparison form and renders partial failure with retained successful output', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.includes('/api/v1/comparisons') && init?.method === 'POST') {
        return new Response(JSON.stringify(partialComparison), { status: 201 });
      }
      if (url.includes('/api/v1/comparisons?')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(promptDetail1), { status: 200 });
      }
      return new Response(JSON.stringify(promptSummaries), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptComparePage catalog={mockCatalog} />
      </MemoryRouter>
    );

    const codeField = await screen.findByLabelText(/Variable.*\{\{code\}\}/i);
    await user.type(codeField, 'class Order');

    await user.click(screen.getByRole('button', { name: /Run A\/B Comparison/i }));

    await waitFor(() => {
      expect(screen.getByText(/Partial Failure \(Successful Output Retained\)/i)).toBeInTheDocument();
      expect(screen.getByText(/Validate inputs\./)).toBeInTheDocument();
      expect(screen.getByText(/Rate limit exceeded/)).toBeInTheDocument();
      expect(screen.getByText('Rule-Based Evaluation (Deterministic)')).toBeInTheDocument();
      expect(screen.getByText('75.00')).toBeInTheDocument();
    });
  });

  it('displays error alert when comparison request fails', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.includes('/api/v1/comparisons') && init?.method === 'POST') {
        return new Response(
          JSON.stringify({ message: 'Select two different prompt versions to compare.' }),
          { status: 400 }
        );
      }
      if (url.includes('/api/v1/comparisons?')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(promptDetail1), { status: 200 });
      }
      return new Response(JSON.stringify(promptSummaries), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptComparePage catalog={mockCatalog} />
      </MemoryRouter>
    );

    await screen.findByLabelText(/Variable.*\{\{code\}\}/i);
    await user.click(screen.getByRole('button', { name: /Run A\/B Comparison/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        /Select two different prompt versions/i
      );
    });
  });

  it('renders AI Judge vs Rule-Based labels distinctly in RubricScoreCard', () => {
    const aiEval: EvaluationResult = {
      id: 400,
      comparisonId: 55,
      targetExecutionId: 201,
      judgeExecutionId: 250,
      evaluationMode: 'AI_LLM_JUDGE',
      rubricName: 'SOFTWARE_DEV_STANDARD',
      correctnessScore: 5,
      completenessScore: 4,
      adherenceScore: 5,
      clarityScore: 4,
      overallScore: 91.5,
      strengths: 'Clear Java 21 syntax.',
      weaknesses: 'Minor docstring omission.',
      improvementSuggestions: 'Add Javadoc.',
      evaluatorModel: 'gpt-4o-mini',
      judgeTokens: 180,
      judgeTokenSource: 'ACTUAL',
      judgeEstimatedCostUsd: 0.00006,
      createdAt: '2026-12-08T09:05:00Z',
    };

    render(<RubricScoreCard evaluation={aiEval} title="AI Judge Test" />);
    expect(screen.getByText('AI Judge Evaluation')).toBeInTheDocument();
    expect(screen.getByText('91.50')).toBeInTheDocument();
    expect(screen.getByText(/Judge overhead: 180 tokens \(ACTUAL\)/)).toBeInTheDocument();
  });

  it('renders AnalyticsPage with separated actual vs estimated tokens and comparison performance', async () => {
    const overview: AnalyticsOverview = {
      totalExecutions: 12,
      successfulExecutions: 11,
      failedExecutions: 1,
      totalComparisons: 4,
      completedComparisons: 3,
      partialFailureComparisons: 1,
      totalEvaluations: 7,
      aiJudgeEvaluations: 2,
      deterministicRuleEvaluations: 5,
      averageEvaluationScore: 81.25,
      actualExecutionCount: 9,
      actualInputTokens: 400,
      actualOutputTokens: 900,
      actualTotalTokens: 1300,
      estimatedExecutionCount: 3,
      estimatedInputTokens: 120,
      estimatedOutputTokens: 280,
      estimatedTotalTokens: 400,
      totalEstimatedCostUsd: 0.00125,
      modelBreakdown: [
        {
          modelName: 'gpt-4o-mini',
          executions: 10,
          actualTokens: 1300,
          estimatedTokens: 200,
          estimatedCostUsd: 0.00095,
        },
      ],
      promptPerformance: [
        {
          promptTitle: 'Spring Boot Code Reviewer',
          appearances: 4,
          wins: 2,
          losses: 1,
          ties: 1,
          averageScore: 84.5,
          averageTokensPerRun: 140,
          averageCostUsd: 0.00012,
          averageLatencyMs: 28,
        },
      ],
      recentComparisons: [partialComparison],
    };

    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify(overview), { status: 200 })
    );

    render(
      <MemoryRouter>
        <AnalyticsPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('12')).toBeInTheDocument();
      expect(screen.getByText('81.25 / 100')).toBeInTheDocument();
      expect(screen.getAllByText('1,300').length).toBeGreaterThanOrEqual(2);
      expect(screen.getByText('~400')).toBeInTheDocument();
      expect(screen.getByText('$0.001250')).toBeInTheDocument();
      expect(screen.getAllByText('Spring Boot Code Reviewer').length).toBeGreaterThanOrEqual(1);
      expect(screen.getByText('84.50/100')).toBeInTheDocument();
    });
  });
});
