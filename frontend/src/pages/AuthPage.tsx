import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import Card from '../components/ui/Card';
import Button from '../components/ui/Button';
import TextField from '../components/ui/TextField';
import { useAuth } from '../auth/AuthContext';

export default function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { signIn, signUp } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const isRegister = mode === 'register';

  async function submit(event: FormEvent) {
    event.preventDefault(); setError(''); setBusy(true);
    try {
      if (isRegister) await signUp(username, email, password); else await signIn(email, password);
      const returnTo = new URLSearchParams(location.search).get('returnTo');
      navigate(returnTo?.startsWith('/') && !returnTo.startsWith('//') ? returnTo : '/profile', { replace: true });
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); }
    finally { setBusy(false); }
  }

  return <section className="page page--account">
    <div className="page-heading"><p className="eyebrow">PahadiKa account</p><h1>{isRegister ? 'Join the community.' : 'Welcome back.'}</h1><p>Keep your profile close as you explore Uttarakhand’s stories and traditions.</p></div>
    <Card className="account-card">
      <form className="account-form" onSubmit={submit}>
        {isRegister && <TextField label="Username" name="username" autoComplete="username" minLength={3} maxLength={40} required value={username} onChange={(event) => setUsername(event.target.value)} />}
        <TextField label="Email address" name="email" type="email" autoComplete="email" required value={email} onChange={(event) => setEmail(event.target.value)} />
        <TextField label="Password" name="password" type="password" autoComplete={isRegister ? 'new-password' : 'current-password'} minLength={isRegister ? 12 : undefined} required value={password} onChange={(event) => setPassword(event.target.value)} hint={isRegister ? 'Use at least 12 characters.' : undefined} />
        {error && <p className="account-error" role="alert">{error}</p>}
        <Button type="submit" variant="primary" disabled={busy}>{busy ? 'Please wait…' : isRegister ? 'Create account' : 'Sign in'}</Button>
      </form>
      <div className="account-links">
        <Link to={isRegister ? '/login' : '/register'}>{isRegister ? 'Already have an account? Sign in' : 'New to PahadiKa? Create an account'}</Link>
        {!isRegister && <Link to="/forgot-password">Forgot password?</Link>}
      </div>
    </Card>
  </section>;
}
