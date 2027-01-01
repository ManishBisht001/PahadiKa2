import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import Card from '../components/ui/Card';
import Button from '../components/ui/Button';
import TextField from '../components/ui/TextField';
import StatePanel from '../components/ui/StatePanel';
import { useAuth } from '../auth/AuthContext';

interface Activity { savedItems: number; quizCount: number; feedbackCount: number; communitySubmissions: number }
interface Leader { rank: number; userId: string; displayName: string; completedCount: number; accuracy: number }
async function read<T>(response: Response): Promise<T> { const body = await response.json().catch(() => ({})) as { message?: string }; if (!response.ok) throw new Error(body.message ?? 'The request could not be completed.'); return body as T; }

export default function ProfilePage() {
  const { user, updateUser, request, upload, signOut } = useAuth();
  const [username, setUsername] = useState(user?.username ?? ''); const [displayName, setDisplayName] = useState(user?.displayName ?? ''); const [bio, setBio] = useState(user?.bio ?? '');
  const [photo, setPhoto] = useState<string | null>(null); const [message, setMessage] = useState(''); const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  const [activity, setActivity] = useState<Activity | null>(null); const [leaderboard, setLeaderboard] = useState<Leader[]>([]); const [activityError, setActivityError] = useState('');
  const [currentPassword, setCurrentPassword] = useState(''); const [newPassword, setNewPassword] = useState(''); const [passwordMessage, setPasswordMessage] = useState(''); const [passwordError, setPasswordError] = useState(''); const [passwordBusy, setPasswordBusy] = useState(false);
  useEffect(() => {
    let active = true; let objectUrl: string | undefined;
    if (user?.profilePhotoUrl) void request(user.profilePhotoUrl).then(async (response) => { if (!response.ok) return; objectUrl = URL.createObjectURL(await response.blob()); if (active) setPhoto(objectUrl); }).catch(() => undefined);
    else setPhoto(null);
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [user?.profilePhotoUrl, request]);
  useEffect(() => {
    let active = true;
    void Promise.all([request('/users/me/activity').then(read<Activity>), request('/quizzes/leaderboard').then(read<Leader[]>)]).then(([summary, board]) => { if (active) { setActivity(summary); setLeaderboard(board); } }).catch((reason) => { if (active) setActivityError(reason instanceof Error ? reason.message : 'Your activity could not be loaded.'); });
    return () => { active = false; };
  }, [request]);
  async function save(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setMessage('');
    try { const payload = await read<NonNullable<typeof user>>(await request('/users/me', { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ username, displayName, bio }) })); updateUser(payload); setMessage('Your profile has been saved.'); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); } finally { setBusy(false); }
  }
  async function changePassword(event: FormEvent) {
    event.preventDefault(); setPasswordBusy(true); setPasswordError(''); setPasswordMessage('');
    try { const response = await request('/users/me/password', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ currentPassword, newPassword }) }); if (!response.ok) { const body = await response.json().catch(() => ({})) as { message?: string }; throw new Error(body.message ?? 'The password could not be changed.'); } setPasswordMessage('Password changed. Sign in with the new password.'); setCurrentPassword(''); setNewPassword(''); await signOut(); }
    catch (reason) { setPasswordError(reason instanceof Error ? reason.message : 'The password could not be changed.'); } finally { setPasswordBusy(false); }
  }
  async function changePhoto(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]; if (!file) return; setBusy(true); setError(''); setMessage('');
    try { const body = new FormData(); body.set('file', file); const response = await upload('/media/profile-photo', body); await read(response); updateUser(await read(await request('/users/me'))); setMessage('Your profile photo has been saved privately.'); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'Please try again.'); } finally { setBusy(false); event.target.value = ''; }
  }
  if (!user) return <StatePanel kind="loading" title="Loading profile" detail="Your account details are being prepared." />;
  return <section className="page page--account">
    <div className="page-heading"><p className="eyebrow">Your PahadiKa account</p><h1>My profile.</h1><p>Manage your profile and review the ways you have taken part in PahadiKa.</p></div>
    <nav className="profile-section-nav" aria-label="Profile sections"><a href="#overview">Overview</a><a href="#edit-profile">Edit profile</a><Link to="/community/submissions">Contributions</Link><Link to="/wishlist">Watchlist</Link><a href="#account-settings">Account settings</a></nav>
    <div className="profile-layout"><Card id="overview" className="profile-card profile-card--identity"><div className="profile-avatar">{photo ? <img src={photo} alt={`${user.displayName} profile`} /> : <span aria-hidden="true">{user.displayName.slice(0, 1).toUpperCase()}</span>}</div><h2>{user.displayName}</h2><p>{user.email}</p><div className="role-chip">{user.roles.join(' · ')}</div><label className="button button--secondary profile-upload"><span>Choose profile photo</span><input aria-label="Choose profile photo" type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" disabled={busy} onChange={changePhoto} /></label><p className="form-field__hint">JPEG or PNG · private account photo</p></Card>
      <Card id="edit-profile" className="profile-card"><form className="account-form" onSubmit={(event) => void save(event)}><TextField label="Display name" name="profile-display-name" maxLength={80} value={displayName} onChange={(event) => setDisplayName(event.target.value)} /><TextField label="Username" name="profile-username" minLength={3} maxLength={40} required value={username} onChange={(event) => setUsername(event.target.value)} /><div className="form-field"><label htmlFor="profile-bio">About you</label><textarea id="profile-bio" name="bio" maxLength={500} rows={4} value={bio} onChange={(event) => setBio(event.target.value)} placeholder="A few words about your connection to Uttarakhand…" /></div>{error && <p className="account-error" role="alert">{error}</p>}{message && <p className="account-success" role="status">{message}</p>}<div className="profile-actions"><Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save profile'}</Button><Button type="button" variant="quiet" onClick={() => void signOut()}>Sign out</Button></div></form></Card></div>
    <section className="profile-activity"><div className="section-heading"><div><p className="eyebrow">Your PahadiKa activity</p><h2>A little progress adds up.</h2></div><div className="profile-section-actions"><Link className="inline-link" to="/community/submissions">View contributions →</Link><Link className="inline-link" to="/community/submit">Share a contribution →</Link><Link className="inline-link" to="/wishlist">Open watchlist →</Link></div></div>{activityError && <StatePanel kind="error" title="Activity unavailable" detail={activityError} />}{activity && <div className="profile-stat-grid">{[['Saved items', activity.savedItems], ['Community submissions', activity.communitySubmissions], ['Messages sent', activity.feedbackCount]].map(([label, value]) => <Card className="profile-stat" key={label}><span className="eyebrow">{label}</span><strong>{value}</strong></Card>)}</div>}</section>
    <section className="profile-leaderboard"><div className="section-heading"><div><p className="eyebrow">Community progress</p><h2>Quiz leaderboard.</h2></div></div>{leaderboard.length ? <ol>{leaderboard.map((leader) => <li key={leader.userId}><span>#{leader.rank} · {leader.displayName}</span><span>{leader.accuracy}% accuracy · {leader.completedCount} quizzes</span></li>)}</ol> : <StatePanel kind="empty" title="No quiz scores yet" detail="Published quiz completions will appear here." />}</section>
    <Card id="account-settings" className="profile-password"><p className="eyebrow">Account security</p><h2>Change password.</h2><form className="account-form" onSubmit={(event) => void changePassword(event)}><TextField label="Current password" name="current-password" type="password" required value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} /><TextField label="New password" name="new-password" type="password" minLength={12} maxLength={128} required value={newPassword} onChange={(event) => setNewPassword(event.target.value)} /><p className="form-field__hint">Use at least 12 characters. Other active sessions will be signed out.</p>{passwordError && <p className="account-error" role="alert">{passwordError}</p>}{passwordMessage && <p className="account-success" role="status">{passwordMessage}</p>}<Button type="submit" disabled={passwordBusy}>{passwordBusy ? 'Updating…' : 'Update password'}</Button></form></Card>
  </section>;
}
