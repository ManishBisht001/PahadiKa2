import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { apiUrl, useAuth } from '../auth/AuthContext';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';

interface WishlistItem { contentType: 'PLACE' | 'STORY' | 'FESTIVAL'; contentId: string; title: string; summary: string; imageUrl: string | null; href: string; savedAt: string }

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
    <div className="page-heading"><p className="eyebrow">Your saved places and stories</p><h1>My wishlist.</h1><p>Keep places, stories and festivals together for your next visit.</p></div>
    {error && <><StatePanel kind="error" title="Wishlist unavailable" detail={error} /><button className="button button--secondary" type="button" onClick={() => setReload((value) => value + 1)}>Try again</button></>}
    {loading ? <StatePanel kind="loading" title="Loading your wishlist" detail="Finding the published items you saved." /> : items.length ? <div className="wishlist-grid">{items.map((item) => <Card className="wishlist-item" key={`${item.contentType}:${item.contentId}`}>{item.imageUrl && <img src={apiUrl(item.imageUrl)} alt="" loading="lazy" />}<div className="wishlist-item__body"><span className="eyebrow">{item.contentType.toLowerCase()}</span><h2><Link to={item.href}>{item.title}</Link></h2><p>{item.summary}</p><div><Link className="inline-link" to={item.href}>Open details →</Link><button type="button" className="button button--quiet" disabled={removing === item.contentId} onClick={() => void remove(item)}>{removing === item.contentId ? 'Removing…' : 'Remove'}</button></div></div></Card>)}</div> : !error && <StatePanel kind="empty" title="No saved items yet" detail="Save a place, story or festival and it will appear here." />}
  </section>;
}
