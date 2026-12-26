import { useEffect, useState, type FormEvent } from 'react';
import Card from '../components/ui/Card';
import Button from '../components/ui/Button';
import TextField from '../components/ui/TextField';
import StatePanel from '../components/ui/StatePanel';
import { useAuth } from '../auth/AuthContext';

export default function ProfilePage() {
  const { user, updateUser, request, signOut } = useAuth();
  const [username, setUsername] = useState(user?.username ?? ''); const [bio, setBio] = useState(user?.bio ?? '');
  const [photo, setPhoto] = useState<string | null>(null); const [message, setMessage] = useState(''); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);

  useEffect(() => {
    let objectUrl: string | undefined;
    if (!user?.profilePhotoUrl) { setPhoto(null); return; }
    void request(user.profilePhotoUrl).then(async (response) => {
      if (!response.ok) return;
      objectUrl = URL.createObjectURL(await response.blob()); setPhoto(objectUrl);
    }).catch(() => undefined);
    return () => { if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [user?.profilePhotoUrl, request]);

  async function save(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setMessage('');
    try {
      const response = await request('/users/me', { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username, bio }) });
      const payload = await response.json(); if (!response.ok) throw new Error(payload.message ?? 'Profile could not be updated.'); updateUser(payload); setMessage('Your profile has been saved.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); } finally { setBusy(false); }
  }

  async function upload(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]; if (!file) return;
    setBusy(true); setError(''); setMessage('');
    try {
      const body = new FormData(); body.set('file', file);
      const uploadResponse = await request('/media/profile-photo', { method: 'POST', body });
      const result = await uploadResponse.json(); if (!uploadResponse.ok) throw new Error(result.message ?? 'Photo upload failed.');
      const response = await request('/users/me'); const profile = await response.json(); if (!response.ok) throw new Error(profile.message ?? 'Profile could not be reloaded.');
      updateUser(profile); setMessage('Your profile photo has been saved privately.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); }
    finally { setBusy(false); event.target.value = ''; }
  }

  if (!user) return <StatePanel kind="loading" title="Loading profile" detail="Your account details are being prepared." />;
  return <section className="page page--account">
    <div className="page-heading"><p className="eyebrow">Your PahadiKa account</p><h1>My profile.</h1><p>Keep a small introduction and profile photo connected to your account.</p></div>
    <div className="profile-layout">
      <Card className="profile-card profile-card--identity">
        <div className="profile-avatar">{photo ? <img src={photo} alt={`${user.username} profile`} /> : <span aria-hidden="true">{user.username.slice(0, 1).toUpperCase()}</span>}</div>
        <h2>{user.username}</h2><p>{user.email}</p><div className="role-chip">{user.roles.join(' · ')}</div>
        <label className="button button--secondary profile-upload"><span>Choose profile photo</span><input aria-label="Choose profile photo" type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" disabled={busy} onChange={upload} /></label>
        <p className="form-field__hint">JPEG or PNG · private until approved for publication</p>
      </Card>
      <Card className="profile-card">
        <form className="account-form" onSubmit={save}>
          <TextField label="Username" name="profile-username" minLength={3} maxLength={40} required value={username} onChange={(event) => setUsername(event.target.value)} />
          <div className="form-field"><label htmlFor="profile-bio">About you</label><textarea id="profile-bio" name="bio" maxLength={500} rows={5} value={bio} onChange={(event) => setBio(event.target.value)} placeholder="A few words about your connection to Uttarakhand…" /></div>
          {error && <p className="account-error" role="alert">{error}</p>}{message && <p className="account-success" role="status">{message}</p>}
          <div className="profile-actions"><Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save profile'}</Button><Button type="button" variant="quiet" onClick={() => void signOut()}>Sign out</Button></div>
        </form>
      </Card>
    </div>
  </section>;
}
