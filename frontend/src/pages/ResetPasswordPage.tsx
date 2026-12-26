import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import Card from '../components/ui/Card';
import Button from '../components/ui/Button';
import TextField from '../components/ui/TextField';
import { apiUrl } from '../auth/AuthContext';

export default function ResetPasswordPage() {
  const location = useLocation(); const navigate = useNavigate(); const token = new URLSearchParams(location.search).get('token') ?? '';
  const [password, setPassword] = useState(''); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const response = await fetch(apiUrl('/auth/reset-password'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ token, newPassword: password }) });
      const payload = await response.json(); if (!response.ok) throw new Error(payload.message ?? 'The reset link could not be used.'); navigate('/login?reset=success', { replace: true });
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); } finally { setBusy(false); }
  }
  return <section className="page page--account"><div className="page-heading"><p className="eyebrow">Account help</p><h1>Choose a new password.</h1><p>Your reset link can only be used once.</p></div><Card className="account-card"><form className="account-form" onSubmit={submit}><TextField label="New password" name="password" type="password" autoComplete="new-password" minLength={12} required value={password} onChange={(event) => setPassword(event.target.value)} hint="Use at least 12 characters." />{error && <p className="account-error" role="alert">{error}</p>}<Button type="submit" variant="primary" disabled={busy || !token}>{busy ? 'Saving…' : 'Save new password'}</Button></form><div className="account-links"><Link to="/login">Back to sign in</Link></div></Card></section>;
}
