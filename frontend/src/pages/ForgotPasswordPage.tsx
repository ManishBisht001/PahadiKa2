import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import Card from '../components/ui/Card';
import Button from '../components/ui/Button';
import TextField from '../components/ui/TextField';
import { apiUrl } from '../auth/AuthContext';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState(''); const [sent, setSent] = useState(false); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError('');
    try {
      const response = await fetch(apiUrl('/auth/forgot-password'), { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email }) });
      const payload = await response.json(); if (!response.ok) throw new Error(payload.message ?? 'Unable to request a password reset.'); setSent(true);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); } finally { setBusy(false); }
  }
  return <section className="page page--account"><div className="page-heading"><p className="eyebrow">Account help</p><h1>Reset your password.</h1><p>We’ll send a one-time link if this email is connected to an account.</p></div><Card className="account-card">{sent ? <p className="account-success" role="status">If the account exists, password reset instructions will be sent. Check your inbox.</p> : <form className="account-form" onSubmit={submit}><TextField label="Email address" name="email" type="email" required value={email} onChange={(event) => setEmail(event.target.value)} />{error && <p className="account-error" role="alert">{error}</p>}<Button type="submit" variant="primary" disabled={busy}>{busy ? 'Sending…' : 'Send reset link'}</Button></form>}<div className="account-links"><Link to="/login">Back to sign in</Link></div></Card></section>;
}
