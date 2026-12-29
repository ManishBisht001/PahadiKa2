import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { apiUrl, useAuth } from '../auth/AuthContext';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';

interface SearchResult { contentType: string; id: string; title: string; summary: string; href: string; imageUrl: string | null }
const labels: Record<string, string> = { PLACE: 'Places', DISTRICT: 'Districts', FESTIVAL: 'Festivals', NEWS: 'News', STORY: 'Stories', LESSON: 'Boli Sikho', CULTURE: 'Sanskriti Gyan', GALLERY: 'Gallery', COMMUNITY: 'Community' };

export default function SearchPage() {
  const { request } = useAuth();
  const [params, setParams] = useSearchParams();
  const query = params.get('q')?.trim() ?? '';
  const [items, setItems] = useState<SearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    if (query.length < 2) { setItems([]); setLoading(false); setError(''); return; }
    const controller = new AbortController(); setLoading(true); setError('');
    void request(`/search?q=${encodeURIComponent(query)}`, { signal: controller.signal }).then(async (response) => {
      const body = await response.json().catch(() => []);
      if (!response.ok) throw new Error(body.message ?? 'Search could not be completed.');
      if (!controller.signal.aborted) setItems(body as SearchResult[]);
    }).catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Search could not be completed.'); }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [query, request]);
  const groups = useMemo(() => items.reduce<Record<string, SearchResult[]>>((result, item) => { (result[item.contentType] ??= []).push(item); return result; }, {}), [items]);
  return <main id="main-content" className="page search-page"><header className="page-heading"><p className="eyebrow">Search the PahadiKa library</p><h1>Find something to explore.</h1><form className="search-page__form" onSubmit={(event) => { event.preventDefault(); const value = String(new FormData(event.currentTarget).get('q') ?? '').trim(); setParams(value ? { q: value } : {}); }}><label className="sr-only" htmlFor="global-search-input">Search published content</label><input id="global-search-input" name="q" defaultValue={query} placeholder="Try a place, story, festival or word" /><button className="button button--primary" type="submit">Search</button></form><p>Searches published destinations, culture, language learning, festivals, news and gallery contributions.</p></header>
    {query.length < 2 && <StatePanel kind="empty" title="Start with two or more characters" detail="Use the search field above to look across published content." />}
    {loading && <StatePanel kind="loading" title="Searching PahadiKa" detail="Looking through published records." />}
    {error && <StatePanel kind="error" title="Search unavailable" detail={error} />}
    {!loading && !error && query.length >= 2 && (items.length ? Object.entries(groups).map(([type, results]) => <section className="search-group" key={type}><div className="section-heading"><h2>{labels[type] ?? type}</h2><span>{results.length}</span></div><div className="search-results">{results.map((item) => <Card className="search-result" key={`${type}:${item.id}`}>{item.imageUrl && <img src={apiUrl(item.imageUrl)} alt="" loading="lazy" />}<div><h3><Link to={item.href}>{item.title}</Link></h3>{item.summary && <p>{item.summary}</p>}<Link className="inline-link" to={item.href}>Open {labels[type]?.toLowerCase() ?? 'result'} →</Link></div></Card>)}</div></section>) : <StatePanel kind="empty" title="No matches found" detail="Try another spelling or a shorter phrase." />)}
  </main>;
}
