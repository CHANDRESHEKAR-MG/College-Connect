export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080').replace(/\/$/, '');

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

async function responseBody(response: Response): Promise<unknown> {
  const text = await response.text();
  if (text.length === 0) {
    return null;
  }

  if (response.headers.get('content-type')?.includes('json')) {
    try {
      return JSON.parse(text) as unknown;
    } catch {
      throw new ApiError('The server returned invalid JSON.', response.status);
    }
  }
  return text;
}

function errorMessage(body: unknown, fallback: string): string {
  if (isRecord(body) && typeof body.message === 'string') {
    return body.message;
  }
  if (typeof body === 'string' && body.trim().length > 0) {
    return body;
  }
  return fallback;
}

export async function apiRequest<T>(
  path: string,
  options: {
    token?: string;
    method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
    body?: unknown;
  } = {},
): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' });
  if (options.token) {
    headers.set('Authorization', `Bearer ${options.token}`);
  }
  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${apiBaseUrl}${path}`, {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });
  const body = await responseBody(response);

  if (!response.ok) {
    throw new ApiError(errorMessage(body, `Request failed (${response.status}).`), response.status);
  }
  return body as T;
}

export function apiUrl(): string {
  return apiBaseUrl;
}
