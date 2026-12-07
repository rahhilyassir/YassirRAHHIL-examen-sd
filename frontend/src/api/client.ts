import type { ApiErrorPayload } from "./types";

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, "") || "/api";
const SESSION_KEY = "banking-poc-session";

export interface StoredSession {
  token: string;
  tokenType: string;
  expiresAt: string;
  customer: {
    id: string;
    displayName: string;
    roles: string[];
  };
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details: ApiErrorPayload["details"];
  readonly correlationId?: string;

  constructor(status: number, code: string, message: string, details?: ApiErrorPayload["details"], correlationId?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.details = details;
    this.correlationId = correlationId;
  }
}

export function readSession(): StoredSession | null {
  try {
    const raw = window.sessionStorage.getItem(SESSION_KEY);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as StoredSession;
    if (!parsed.token || !parsed.customer?.id) {
      return null;
    }
    if (parsed.expiresAt && new Date(parsed.expiresAt).getTime() <= Date.now()) {
      window.sessionStorage.removeItem(SESSION_KEY);
      return null;
    }
    return parsed;
  } catch {
    window.sessionStorage.removeItem(SESSION_KEY);
    return null;
  }
}

export function writeSession(session: StoredSession): void {
  window.sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

export function clearSession(): void {
  window.sessionStorage.removeItem(SESSION_KEY);
}

export function currentToken(): string | null {
  return readSession()?.token ?? null;
}

interface RequestOptions {
  auth?: boolean;
  headers?: Record<string, string>;
}

export async function apiFetch<T>(path: string, init: RequestInit = {}, options: RequestOptions = {}): Promise<T> {
  const auth = options.auth ?? true;
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body && !(init.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  if (options.headers) {
    Object.entries(options.headers).forEach(([key, value]) => headers.set(key, value));
  }
  if (auth) {
    const token = currentToken();
    if (!token) {
      window.dispatchEvent(new Event("auth:unauthorized"));
      throw new ApiError(401, "UNAUTHORIZED", "Votre session a expiré. Veuillez vous reconnecter.");
    }
    headers.set("Authorization", `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE}${path}`, { ...init, headers });
  } catch {
    throw new ApiError(0, "NETWORK_ERROR", "Le serveur est injoignable. Vérifiez votre connexion.");
  }

  const text = await response.text();
  let payload: unknown = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const error = (payload ?? {}) as Partial<ApiErrorPayload>;
    if (response.status === 401) {
      clearSession();
      window.dispatchEvent(new Event("auth:unauthorized"));
    }
    throw new ApiError(
      response.status,
      error.code ?? `HTTP_${response.status}`,
      error.message ?? "La requête a échoué.",
      error.details,
      error.correlationId,
    );
  }

  return payload as T;
}

export function newIdempotencyKey(): string {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    return crypto.randomUUID();
  }
  return `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
