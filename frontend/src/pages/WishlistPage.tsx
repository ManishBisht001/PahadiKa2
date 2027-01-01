import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { apiUrl, useAuth } from '../auth/AuthContext';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';

interface WishlistItem { contentType: 'PLACE' | 'STORY' | 'FESTIVAL' | 'GALLERY' | 'COMMUNITY'; contentId: string; title: string; summary: string; imageUrl: string | null; mediaType: string | null; href: string; savedAt: string }

function labelFor(item: WishlistItem) {
  if (item.contentType === 'COMMUNITY') return 'Pahadi Rang';
  if (item.contentType === 'GALLERY') return 'PahadiKa media';
  return item.contentType[0] + item.contentType.slice(1).toLowerCase();
}

function imageKind(mediaType: string | null) {
  const type = mediaType?.toLowerCase() ?? '';
  if (type.startsWith('video/')) return 'video';
  if (type.startsWith('audio/')) return 'audio';
  if (type.startsWith('image/')) return 'image';
  return 'other';
}

export default function WishlistPage() {
  const { request } = useAuth();
  const [items, setItems] = useState<WishlistItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [removing, setRemoving] = useState('');
  const [reload, setReload] = useState(0);
  const load = useCallback(async () => {
    const response = await request('/wishlist');
    const body = await response.json().catch(() => []);
    if (!response.ok) throw new Error('Your wishlist could not be loaded.');
    return body as WishlistItem[];
  }, [request]);
  useEffect(() => {
    let active = true; setLoading(true); setError('');
    void load().then((value) => { if (active) setItems(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Your wishlist could not be loaded.'); }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [load, reload]);
  async function remove(item: WishlistItem) {
    setRemoving(item.contentId); setError('');
    try {
      const response = await request(`/wishlist/${item.contentType}/${item.contentId}`, { method: 'DELETE' });
      if (!response.ok) throw new Error('This item could not be removed from your wishlist.');
      setItems((current) => current.filter((candidate) => candidate.contentId !== item.contentId || candidate.contentType !== item.contentType));
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'This item could not be removed.'); }
    finally { setRemoving(''); }
  }
  return <section className="page page--wishlist">
    <div className="page-heading"><p className="eyebrow">Your saved places, media, and stories</p><h1>My watchlist.</h1><p>Keep places, photographs, videos, and stories together for your next visit.</p></div>
    {error && <><StatePanel kind="error" title="Wishlist unavailable" detail={error} /><button className="button button--secondary" type="button" onClick={() => setReload((value) => value + 1)}>Try again</button></>}
    {loading ? <StatePanel kind="loading" title="Loading your watchlist" detail="Finding the published items you saved." /> : items.length ? <div className="wishlist-grid">{items.map((item) => {
      const kind = imageKind(item.mediaType);
      const hasPhoto = Boolean(item.imageUrl) && (kind === 'image' || (kind === 'other' && ['PLACE', 'STORY', 'FESTIVAL'].includes(item.contentType)));
      return <Card className="public-content-card public-content-card--compact wishlist-item" key={`${item.contentType}:${item.contentId}`}>
        {hasPhoto && item.imageUrl
          ? <img className="wishlist-item__art" src={apiUrl(item.imageUrl)} alt="" loading="lazy" />
          : <div className={`wishlist-item__art wishlist-item__art--${kind}`} aria-label={`${kind === 'other' ? labelFor(item) : kind} preview`}><span aria-hidden="true">{kind === 'video' ? '▶' : kind === 'audio' ? '♫' : item.contentType === 'PLACE' ? '⌖' : '✦'}</span><small>{kind === 'video' ? 'Video' : kind === 'audio' ? 'Audio' : labelFor(item)}</small></div>}
        <div className="wishlist-item__body"><p className="eyebrow">{labelFor(item)}</p><h2><Link to={item.href}>{item.title}</Link></h2><p className="public-content-card__preview">{item.summary || 'Saved to your PahadiKa watchlist.'}</p><small className="wishlist-item__saved">Saved {new Date(item.savedAt).toLocaleDateString()}</small><div><Link className="public-content-card__link" to={item.href}>Open details <span aria-hidden="true">→</span></Link><button type="button" className="button button--quiet" disabled={removing === item.contentId} onClick={() => void remove(item)}>{removing === item.contentId ? 'Removing…' : 'Remove from watchlist'}</button></div></div>
      </Card>;
    })}</div> : !error && <StatePanel kind="empty" title="No saved items yet" detail="Save a place, photograph, video, or story and it will appear here." />}
  </section>;
}
