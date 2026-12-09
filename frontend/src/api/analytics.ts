import { apiRequest } from './client';
import type { AnalyticsOverview, ExecutionResult } from '../types/domain';

export function fetchAnalyticsOverview(limit = 20): Promise<AnalyticsOverview> {
  return apiRequest<AnalyticsOverview>(`/api/v1/analytics/overview?limit=${limit}`);
}

export function fetchRecentExecutions(limit = 30): Promise<ExecutionResult[]> {
  return apiRequest<ExecutionResult[]>(`/api/v1/executions?limit=${limit}`);
}
