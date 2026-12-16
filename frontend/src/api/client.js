const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

export class ApiRequestError extends Error {
  constructor(message, status, fieldErrors = {}) {
    super(message);
    this.name = 'ApiRequestError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export async function apiRequest(path, init = {}) {
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers,
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    let fieldErrors = {};
    try {
      const payload = await response.json();
      if (payload.message) {
        message = payload.message;
      }
      if (payload.fieldErrors && typeof payload.fieldErrors === 'object') {
        fieldErrors = payload.fieldErrors;
        const details = Object.values(fieldErrors).filter(Boolean).join('; ');
        if (details && (!payload.message || payload.message === 'Validation failed')) {
          message = `${message}: ${details}`;
        }
      }
    } catch {
      // Non-JSON error response fallback
    }
    throw new ApiRequestError(message, response.status, fieldErrors);
  }

  if (response.status === 204) {
    return undefined;
  }

  return await response.json();
}
