import { apiRequest } from './client';

export function runComparison(payload) {
  return apiRequest('/api/v1/comparisons', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function fetchComparisons(limit = 25) {
  return apiRequest(`/api/v1/comparisons?limit=${limit}`);
}

export function fetchComparison(id) {
  return apiRequest(`/api/v1/comparisons/${id}`);
}

export function evaluateComparison(id, judgeModelOverride) {
  const qs = judgeModelOverride?.trim()
    ? `?judgeModelOverride=${encodeURIComponent(judgeModelOverride.trim())}`
    : '';
  return apiRequest(`/api/v1/comparisons/${id}/evaluate${qs}`, {
    method: 'POST',
  });
}

export function selectComparisonWinner(id, winnerSide, winnerReason) {
  return apiRequest(`/api/v1/comparisons/${id}/winner`, {
    method: 'PATCH',
    body: JSON.stringify({ winnerSide, winnerReason }),
  });
}
