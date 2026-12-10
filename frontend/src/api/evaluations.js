import { apiRequest } from './client';

export function evaluateExecution(targetExecutionId, judgeModelOverride) {
  return apiRequest('/api/v1/evaluations', {
    method: 'POST',
    body: JSON.stringify({
      targetExecutionId,
      judgeModelOverride: judgeModelOverride?.trim() || undefined,
    }),
  });
}

export function fetchEvaluations(executionId, limit = 30) {
  const query = new URLSearchParams({ limit: String(limit) });
  if (executionId != null) {
    query.set('executionId', String(executionId));
  }
  return apiRequest(`/api/v1/evaluations?${query.toString()}`);
}
