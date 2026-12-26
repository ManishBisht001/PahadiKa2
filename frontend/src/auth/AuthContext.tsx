import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1';
const AUTH_HEADER = { 'X-Pahadika-Auth': '1' };
let refreshFlight: Promise<AuthPayload | null> | null = null;

export interface UserProfile {
  id: string;
  username: string;
  email: string;
  bio: string | null;
  profilePhotoUrl: string | null;
  roles: string[];
}

interface AuthPayload { accessToken: string; expiresIn: number; user: UserProfile }
interface AuthState {
  user: UserProfile | null;
  ready: boolean;
  signIn: (email: string, password: string) => Promise<void>;
  signUp: (username: string, email: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  updateUser: (user: UserProfile) => void;
  request: (path: string, init?: RequestInit) => Promise<Response>;
}

const AuthContext = createContext<AuthState | null>(null);
let currentToken: string | null = null;

async function refresh(): Promise<AuthPayload | null> {
  if (!refreshFlight) {
    refreshFlight = fetch(`${API_BASE}/auth/refresh`, {
      method: 'POST', credentials: 'include', headers: AUTH_HEADER,
    }).then(async (response) => response.ok ? await response.json() as AuthPayload : null)
      .catch(() => null).finally(() => { refreshFlight = null; });
  }
  return refreshFlight;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [ready, setReady] = useState(false);

  const accept = useCallback((payload: AuthPayload) => {
    currentToken = payload.accessToken;
    setUser(payload.user);
  }, []);

  useEffect(() => {
    let mounted = true;
    void refresh().then((payload) => {
      if (!mounted) return;
      if (payload) accept(payload);
      setReady(true);
    });
    return () => { mounted = false; };
  }, [accept]);

  const signIn = useCallback(async (email: string, password: string) => {
    const response = await fetch(`${API_BASE}/auth/login`, {
      method: 'POST', credentials: 'include', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password }),
    });
    const payload = await response.json();
    if (!response.ok) throw new Error(payload.message ?? 'Sign in could not be completed.');
    accept(payload as AuthPayload);
  }, [accept]);

  const signUp = useCallback(async (username: string, email: string, password: string) => {
    const response = await fetch(`${API_BASE}/auth/register`, {
      method: 'POST', credentials: 'include', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username, email, password }),
    });
    const payload = await response.json();
    if (!response.ok) throw new Error(payload.message ?? 'Account registration could not be completed.');
    accept(payload as AuthPayload);
  }, [accept]);

  const signOut = useCallback(async () => {
    try { await fetch(`${API_BASE}/auth/logout`, { method: 'POST', credentials: 'include', headers: AUTH_HEADER }); }
    finally { currentToken = null; setUser(null); }
  }, []);

  const request = useCallback(async (path: string, init: RequestInit = {}) => {
    const headers = new Headers(init.headers);
    if (currentToken) headers.set('Authorization', `Bearer ${currentToken}`);
    const response = await fetch(`${API_BASE}${path}`, { ...init, headers, credentials: 'include' });
    if (response.status !== 401) return response;
    const payload = await refresh();
    if (!payload) return response;
    accept(payload);
    headers.set('Authorization', `Bearer ${payload.accessToken}`);
    return fetch(`${API_BASE}${path}`, { ...init, headers, credentials: 'include' });
  }, [accept]);

  const value = useMemo(() => ({ user, ready, signIn, signUp, signOut, updateUser: setUser, request }),
    [user, ready, signIn, signUp, signOut, request]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used inside AuthProvider.');
  return value;
}

export function apiUrl(path: string) { return `${API_BASE}${path}`; }
