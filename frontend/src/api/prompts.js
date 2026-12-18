import { apiRequest } from './client';

export function fetchModelCatalog() {
  return apiRequest('/api/v1/models');
}

export function fetchPrompts(params, signal) {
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
  return apiRequest(`/api/v1/prompts${qs ? `?${qs}` : ''}`, { signal });
}

export function fetchPromptDetail(id, signal) {
  return apiRequest(`/api/v1/prompts/${id}`, { signal });
}

export function createPrompt(payload) {
  return apiRequest('/api/v1/prompts', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function updatePrompt(id, payload) {
  return apiRequest(`/api/v1/prompts/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  });
}

export function deletePrompt(id) {
  return apiRequest(`/api/v1/prompts/${id}`, {
    method: 'DELETE',
  });
}

export function createPromptVersion(promptId, payload) {
  return apiRequest(`/api/v1/prompts/${promptId}/versions`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function activatePromptVersion(promptId, versionId) {
  return apiRequest(`/api/v1/prompts/${promptId}/versions/${versionId}/activate`, {
    method: 'POST',
  });
}

export function runPromptVersion(promptId, versionId, payload) {
  return apiRequest(`/api/v1/prompts/${promptId}/versions/${versionId}/run`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function optimizePromptVersion(promptId, versionId, payload) {
  return apiRequest(`/api/v1/prompts/${promptId}/versions/${versionId}/optimize`, {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function fetchPromptExecutions(promptId, limit = 15, signal) {
  return apiRequest(`/api/v1/prompts/${promptId}/executions?limit=${limit}`, {
    signal,
  });
}
