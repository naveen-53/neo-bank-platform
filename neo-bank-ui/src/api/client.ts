import type { ApiResponse, HealthResponse } from '../types/api';

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

export async function apiFetch<T>(
  url: string,
  options?: RequestInit
): Promise<ApiResponse<T>> {
  let response: Response;

  try {
    response = await fetch(url, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...options?.headers,
      },
    });
  } catch {
    throw new ApiError(503, 'Backend service is unreachable. Ensure both Spring Boot services are running.');
  }

  let body: ApiResponse<T> | null = null;
  try {
    body = (await response.json()) as ApiResponse<T>;
  } catch {
    // Non-JSON response
  }

  if (!response.ok) {
    const message =
      body?.message || `Request failed with HTTP ${response.status} ${response.statusText}`;
    throw new ApiError(response.status, message);
  }

  if (!body) {
    throw new ApiError(response.status, 'Empty response received from server');
  }

  return body;
}

export async function fetchHealth(url: string): Promise<HealthResponse> {
  try {
    const res = await fetch(url);
    if (!res.ok) return { status: 'DOWN' };
    const data = (await res.json()) as { status?: string };
    return { status: data.status === 'UP' ? 'UP' : 'DOWN' };
  } catch {
    return { status: 'DOWN' };
  }
}

export function buildQueryString(params: Record<string, string | number | undefined | null>): string {
  const qs = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      qs.set(key, String(value));
    }
  });
  const str = qs.toString();
  return str ? `?${str}` : '';
}
