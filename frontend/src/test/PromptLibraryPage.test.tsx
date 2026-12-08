import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import { PromptLibraryPage } from '../pages/PromptLibraryPage';
import type { ModelCatalog, PromptDetail, PromptSummary } from '../types/domain';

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

const mockSummaries: PromptSummary[] = [
  {
    id: 1,
    title: 'Spring Boot Code Reviewer',
    description: 'Reviews Java services for bugs',
    category: 'CODE_REVIEW',
    tags: 'java,spring',
    activeVersionId: 10,
    activeVersionNumber: 1,
    activeModelName: 'gpt-4o-mini',
    versionCount: 1,
    archived: false,
    createdAt: '2026-12-07T10:00:00Z',
    updatedAt: '2026-12-07T10:00:00Z',
  },
];

const mockDetail: PromptDetail = {
  id: 1,
  title: 'Spring Boot Code Reviewer',
  description: 'Reviews Java services for bugs',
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

describe('PromptLibraryPage', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('loads prompts, displays playground variables, and runs prompt with token badge', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.includes('/api/v1/prompts/1/executions')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/v1/prompts/1/versions/10/run')) {
        return new Response(
          JSON.stringify({
            id: 99,
            promptId: 1,
            promptTitle: 'Spring Boot Code Reviewer',
            promptVersionId: 10,
            versionNumber: 1,
            purpose: 'SINGLE_RUN',
            provider: 'mock',
            modelName: 'gpt-4o-mini',
            renderedSystemPrompt: 'You are a reviewer.',
            renderedUserPrompt: 'Review class Demo {}',
            responseText: 'Looks clean.',
            estimatedInputTokens: 20,
            estimatedOutputTokens: 10,
            actualInputTokens: 21,
            actualOutputTokens: 11,
            tokenSource: 'ACTUAL',
            effectiveInputTokens: 21,
            effectiveOutputTokens: 11,
            estimatedCostUsd: 0.00001,
            latencyMs: 15,
            status: 'SUCCESS',
            errorMessage: null,
            createdAt: '2026-12-07T10:05:00Z',
          }),
          { status: 200 }
        );
      }
      if (url.endsWith('/api/v1/prompts/1')) {
        return new Response(JSON.stringify(mockDetail), { status: 200 });
      }
      return new Response(JSON.stringify(mockSummaries), { status: 200 });
    });

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PromptLibraryPage catalog={mockCatalog} />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'Spring Boot Code Reviewer' })).toBeInTheDocument();
    });

    const codeField = await screen.findByLabelText(/Variable.*\{\{code\}\}/i);
    await user.type(codeField, 'class Demo {{}}');

    await user.click(screen.getByRole('button', { name: /Run v1/i }));

    await waitFor(() => {
      expect(screen.getByText('Looks clean.')).toBeInTheDocument();
      expect(screen.getByText('ACTUAL USAGE')).toBeInTheDocument();
    });

    expect(fetchMock).toHaveBeenCalled();
  });
});
