import { apiRequest } from './client';

export function fetchAnalyticsOverview(limit = 20) {
  return apiRequest(`/api/v1/analytics/overview?limit=${limit}`);
}

export function fetchRecentExecutions(limit = 30) {
  return apiRequest(`/api/v1/executions?limit=${limit}`);
}
