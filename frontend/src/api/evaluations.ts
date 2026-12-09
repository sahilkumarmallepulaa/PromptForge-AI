import { apiRequest } from './client';
import type { EvaluationResult } from '../types/domain';

export function evaluateExecution(
  targetExecutionId: number,
  judgeModelOverride?: string
): Promise<EvaluationResult> {
  return apiRequest<EvaluationResult>('/api/v1/evaluations', {
    method: 'POST',
    body: JSON.stringify({
      targetExecutionId,
      judgeModelOverride: judgeModelOverride?.trim() || undefined,
    }),
  });
}

export function fetchEvaluations(executionId?: number, limit = 30): Promise<EvaluationResult[]> {
  const query = new URLSearchParams({ limit: String(limit) });
  if (executionId != null) {
    query.set('executionId', String(executionId));
  }
  return apiRequest<EvaluationResult[]>(`/api/v1/evaluations?${query.toString()}`);
}
