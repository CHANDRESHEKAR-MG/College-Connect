import { apiRequest } from './api';

export type Role = 'ADMIN' | 'PROFESSOR' | 'STUDENT' | 'PARENT';

export interface AuthSession {
  accessToken: string;
  role: Role;
  loginIdentifier: string;
  expiresAt: number;
}

export interface Profile {
  accountId: number;
  role: Role;
  displayName: string;
  accountStatus: string;
  collegeIdentifier: string | null;
  employeeIdentifier: string | null;
  verifiedMobile: string | null;
}

interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

const sessionStorageKey = 'collegeconnect.auth.session';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isRole(value: unknown): value is Role {
  return value === 'ADMIN' || value === 'PROFESSOR' || value === 'STUDENT' || value === 'PARENT';
}

function decodeRole(token: string): Role {
  const payload = token.split('.')[1];
  if (!payload) {
    throw new Error('The login response contained an invalid access token.');
  }

  const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(Math.ceil(base64.length / 4) * 4, '=');
  let claims: unknown;
  try {
    claims = JSON.parse(atob(padded)) as unknown;
  } catch {
    throw new Error('Could not read the role from the access token.');
  }
  if (!isRecord(claims) || !isRole(claims.role)) {
    throw new Error('The login response did not contain a recognized role.');
  }
  return claims.role;
}

function isLoginResponse(value: unknown): value is LoginResponse {
  return isRecord(value)
    && typeof value.accessToken === 'string'
    && value.accessToken.length > 0
    && value.tokenType === 'Bearer'
    && typeof value.expiresInSeconds === 'number'
    && Number.isFinite(value.expiresInSeconds)
    && value.expiresInSeconds > 0;
}

export async function login(loginIdentifier: string, password: string): Promise<AuthSession> {
  const response = await apiRequest<unknown>('/api/auth/login', {
    method: 'POST',
    body: { loginIdentifier, password },
  });
  if (!isLoginResponse(response)) {
    throw new Error('The server returned an invalid login response.');
  }

  return {
    accessToken: response.accessToken,
    role: decodeRole(response.accessToken),
    loginIdentifier,
    expiresAt: Date.now() + response.expiresInSeconds * 1000,
  };
}

export function saveSession(session: AuthSession): void {
  sessionStorage.setItem(sessionStorageKey, JSON.stringify(session));
}

export function clearSession(): void {
  sessionStorage.removeItem(sessionStorageKey);
}

export function restoreSession(): AuthSession | null {
  const stored = sessionStorage.getItem(sessionStorageKey);
  if (!stored) {
    return null;
  }

  let value: unknown;
  try {
    value = JSON.parse(stored) as unknown;
  } catch {
    clearSession();
    return null;
  }
  if (!isRecord(value)
    || typeof value.accessToken !== 'string'
    || !isRole(value.role)
    || typeof value.loginIdentifier !== 'string'
    || typeof value.expiresAt !== 'number'
    || value.expiresAt <= Date.now()) {
    clearSession();
    return null;
  }
  return {
    accessToken: value.accessToken,
    role: value.role,
    loginIdentifier: value.loginIdentifier,
    expiresAt: value.expiresAt,
  };
}

export function profilePath(role: Role): string {
  return `/api/${role.toLowerCase()}/me`;
}
