import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/AuthContext';

export type LikeContentType = 'PLACE' | 'STORY' | 'FESTIVAL' | 'NEWS' | 'LESSON' | 'CULTURE' | 'GALLERY' | 'COMMUNITY';
interface LikeState { likeCount: number; liked: boolean }

async function readLike(response: Response): Promise<LikeState> {
  const body = await response.json().catch(() => ({})) as LikeState & { message?: string };
  if (!response.ok) throw new Error(body.message ?? 'The like could not be updated.');
  return { likeCount: Number(body.likeCount) || 0, liked: Boolean(body.liked) };
}

export default function LikeButton({
  contentType, id, initialLikeCount = 0, initialLiked = false, className = '',
}: {
  contentType: LikeContentType; id: string; initialLikeCount?: number; initialLiked?: boolean; className?: string;
}) {
  const { user, request } = useAuth();
  const [value, setValue] = useState<LikeState>({ likeCount: initialLikeCount, liked: initialLiked });
  const [loaded, setLoaded] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    setValue({ likeCount: initialLikeCount, liked: initialLiked });
    setLoaded(false);
    setError('');
    void request(`/likes/${contentType}/${encodeURIComponent(id)}`)
      .then(readLike)
      .then((next) => { if (active) { setValue(next); setLoaded(true); } })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Likes could not be loaded.'); });
    return () => { active = false; };
  }, [contentType, id, initialLikeCount, initialLiked, request, user?.id]);

  async function toggle() {
    if (busy || !loaded) return;
    if (!user) { setError('Sign in to like this item.'); return; }
    const previous = value;
    const liked = !previous.liked;
    setValue({ likeCount: Math.max(0, previous.likeCount + (liked ? 1 : -1)), liked });
    setBusy(true);
    setError('');
    try {
      const next = await readLike(await request(`/likes/${contentType}/${encodeURIComponent(id)}`, { method: liked ? 'PUT' : 'DELETE' }));
      setValue(next);
    } catch (reason) {
      setValue(previous);
      setError(reason instanceof Error ? reason.message : 'The like could not be updated.');
    } finally {
      setBusy(false);
    }
  }

  return <div className={`content-like ${className}`.trim()}>
    <button className={`content-like__button${value.liked ? ' is-liked' : ''}`} type="button"
      aria-label={loaded ? `${value.liked ? 'Unlike' : 'Like'} this item, ${value.likeCount} likes` : 'Loading like status'}
      aria-pressed={value.liked} aria-busy={busy} disabled={!loaded || busy} onClick={() => void toggle()}>
      <span className="content-like__heart" aria-hidden="true">{value.liked ? '♥' : '♡'}</span>
      <span>{value.liked ? 'Liked' : 'Like'}</span>
      <span className="content-like__count">{loaded ? value.likeCount : '…'}</span>
    </button>
    {error && <small role="status">{error}{!user && <> <Link to="/login">Sign in</Link></>}</small>}
  </div>;
}
