import { apiRequest } from './client';
import type { ComparePromptsPayload, ComparisonResult, WinnerSide } from '../types/domain';

export function runComparison(payload: ComparePromptsPayload): Promise<ComparisonResult> {
  return apiRequest<ComparisonResult>('/api/v1/comparisons', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function fetchComparisons(limit = 25): Promise<ComparisonResult[]> {
  return apiRequest<ComparisonResult[]>(`/api/v1/comparisons?limit=${limit}`);
}

export function fetchComparison(id: number): Promise<ComparisonResult> {
  return apiRequest<ComparisonResult>(`/api/v1/comparisons/${id}`);
}

export function evaluateComparison(id: number, judgeModelOverride?: string): Promise<ComparisonResult> {
  const qs = judgeModelOverride?.trim()
    ? `?judgeModelOverride=${encodeURIComponent(judgeModelOverride.trim())}`
    : '';
  return apiRequest<ComparisonResult>(`/api/v1/comparisons/${id}/evaluate${qs}`, {
    method: 'POST',
  });
}

export function selectComparisonWinner(
  id: number,
  winnerSide: WinnerSide,
  winnerReason?: string
): Promise<ComparisonResult> {
  return apiRequest<ComparisonResult>(`/api/v1/comparisons/${id}/winner`, {
    method: 'PATCH',
    body: JSON.stringify({ winnerSide, winnerReason }),
  });
}
