import { apiRequest } from './client';
import type {
  CreatePromptPayload,
  CreateVersionPayload,
  ExecutionResult,
  ModelCatalog,
  PromptCategory,
  PromptDetail,
  PromptSummary,
  PromptVersion,
  RunPromptPayload,
  UpdatePromptPayload,
} from '../types/domain';

export function fetchModelCatalog(): Promise<ModelCatalog> {
  return apiRequest<ModelCatalog>('/api/v1/models');
}

export function fetchPrompts(
  params?: {
    search?: string;
    category?: PromptCategory | '';
    archived?: boolean;
  },
  signal?: AbortSignal
): Promise<PromptSummary[]> {
  const query = new URLSearchParams();
  if (params?.search?.trim()) {
    query.set('search', params.search.trim());
  }
  if (params?.category) {
    query.set('category', params.category);
  }
  if (typeof params?.archived === 'boolean') {
    query.set('archived', String(params.archived));
  }
  const qs = query.toString();
  return apiRequest<PromptSummary[]>(`/api/v1/prompts${qs ? `?${qs}` : ''}`, { signal });
}

export function fetchPromptDetail(id: number, signal?: AbortSignal): Promise<PromptDetail> {
  return apiRequest<PromptDetail>(`/api/v1/prompts/${id}`, { signal });
}

export function createPrompt(payload: CreatePromptPayload): Promise<PromptDetail> {
  return apiRequest<PromptDetail>('/api/v1/prompts', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function updatePrompt(id: number, payload: UpdatePromptPayload): Promise<PromptDetail> {
  return apiRequest<PromptDetail>(`/api/v1/prompts/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function deletePrompt(id: number): Promise<void> {
  return apiRequest<void>(`/api/v1/prompts/${id}`, {
    method: 'DELETE',
  });
}

export function createPromptVersion(
  promptId: number,
  payload: CreateVersionPayload
): Promise<PromptVersion> {
  return apiRequest<PromptVersion>(`/api/v1/prompts/${promptId}/versions`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function activatePromptVersion(promptId: number, versionId: number): Promise<PromptDetail> {
  return apiRequest<PromptDetail>(`/api/v1/prompts/${promptId}/versions/${versionId}/activate`, {
    method: 'POST',
  });
}

export function runPromptVersion(
  promptId: number,
  versionId: number,
  payload: RunPromptPayload
): Promise<ExecutionResult> {
  return apiRequest<ExecutionResult>(`/api/v1/prompts/${promptId}/versions/${versionId}/run`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function fetchPromptExecutions(
  promptId: number,
  limit = 15,
  signal?: AbortSignal
): Promise<ExecutionResult[]> {
  return apiRequest<ExecutionResult[]>(`/api/v1/prompts/${promptId}/executions?limit=${limit}`, {
    signal,
  });
}
