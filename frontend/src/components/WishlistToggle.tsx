import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/AuthContext';

export type WishType = 'PLACE' | 'STORY' | 'FESTIVAL' | 'GALLERY' | 'COMMUNITY';
interface WishItem { contentType: WishType; contentId: string }

export default function WishlistToggle({ type, id }: { type: WishType; id: string }) {
  const { user, request } = useAuth();
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    if (!user) { setSaved(false); return; }
    let active = true;
    void request('/wishlist').then(async (response) => {
      const value = await response.json().catch(() => []);
      if (!response.ok) throw new Error('Your wishlist could not be checked.');
      if (active) setSaved((value as WishItem[]).some((item) => item.contentType === type && item.contentId === id));
    }).catch(() => undefined);
    return () => { active = false; };
  }, [id, request, type, user]);
  async function toggle() {
    setBusy(true); setError('');
    try {
      const response = await request(`/wishlist/${type}/${id}`, { method: saved ? 'DELETE' : 'PUT' });
      const body = await response.json().catch(() => ({})) as { message?: string };
      if (!response.ok) throw new Error(body.message ?? 'The wishlist could not be updated.');
      setSaved(!saved);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The wishlist could not be updated.'); }
    finally { setBusy(false); }
  }
  if (!user) return <Link className="button button--secondary" to={`/login?returnTo=${encodeURIComponent(window.location.pathname)}`}>Sign in to save</Link>;
  return <div className="wishlist-toggle"><button className="button button--secondary" type="button" disabled={busy} aria-pressed={saved} onClick={() => void toggle()}>{busy ? 'Saving…' : saved ? '♥ Saved to watchlist' : '♡ Save to watchlist'}</button>{error && <small role="alert">{error}</small>}</div>;
}
