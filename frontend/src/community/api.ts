import { apiUrl } from '../auth/AuthContext';
import type { PageResponse } from './types';

export async function getCommunityJson<T>(path: string, signal?: AbortSignal): Promise<T> {
  let response: Response;
  try {
    response = await fetch(apiUrl(path), { signal, credentials: 'include' });
  } catch (reason) {
    if (reason instanceof DOMException && reason.name === 'AbortError') throw reason;
    throw new Error('Could not reach the PahadiKa API. Check that Spring Boot is running.');
  }
  const payload = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(payload.message ?? `The PahadiKa API returned HTTP ${response.status}.`);
  return payload as T;
}

export function pageQuery(page: number, size: number) {
  const query = new URLSearchParams({ page: String(page), size: String(size) });
  return query.toString();
}

export function appendFilter(query: URLSearchParams, key: string, value: string) {
  if (value) query.set(key, value);
}

export type CommunityPage<T> = PageResponse<T>;
