import { apiBaseUrl, apiUrl } from '../auth/AuthContext';

export async function fetchApiJson<T>(path: string, init: RequestInit = {}): Promise<T> {
  let response: Response;
  try {
    response = await fetch(apiUrl(path), init);
  } catch (reason) {
    if (reason instanceof DOMException && reason.name === 'AbortError') throw reason;
    throw new Error(`Could not reach the PahadiKa API at ${apiBaseUrl()}. Check that Spring Boot is running and the API address is correct.`);
  }

  if (!response.ok) {
    let detail = '';
    let isJson = false;
    try {
      isJson = response.headers.get('content-type')?.includes('application/json') ?? false;
      const payload = await response.json() as { message?: string };
      detail = payload.message ?? '';
    } catch {
      // Keep the HTTP status as the useful error when the server sends no JSON body.
    }
    if (import.meta.env.DEV && response.status >= 500 && !isJson) {
      throw new Error(`The local API proxy returned HTTP ${response.status}. Confirm that Spring Boot is listening at http://127.0.0.1:8081.`);
    }
    throw new Error(detail ? `API error (${response.status}): ${detail}` : `The PahadiKa API returned HTTP ${response.status}.`);
  }

  try {
    return await response.json() as T;
  } catch {
    throw new Error('The PahadiKa API returned a response that could not be read.');
  }
}
