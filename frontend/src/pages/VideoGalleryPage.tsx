import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { apiUrl, useAuth } from '../auth/AuthContext';
import { ContentEngagementActions } from '../community/CommunityPages';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';

interface VideoItem { id: string; mediaId: string; mediaUrl: string; mediaType: string; categoryName: string; caption: string; title: string; description: string; thumbnailMediaId: string | null; thumbnailUrl: string | null }
async function json<T>(response: Response): Promise<T> { const body = await response.json().catch(() => ({})) as { message?: string }; if (!response.ok) throw new Error(body.message ?? 'The video could not be loaded.'); return body as T; }

export function VideoGalleryPage() {
  const { request } = useAuth();
  const [items, setItems] = useState<VideoItem[]>([]); const [loading, setLoading] = useState(true); const [error, setError] = useState('');
  useEffect(() => { let active = true; void request('/community/managed-gallery?mediaType=VIDEO').then(json<VideoItem[]>).then((value) => { if (active) setItems(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Videos could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request]);
  return <main id="main-content" className="page video-gallery-page"><header className="public-content-hero"><p className="eyebrow">Pahadi Rang · Video gallery</p><h1>Stories in motion.</h1><p>Videos published by the PahadiKa team, stored in the site media library.</p></header>
    {error && <StatePanel kind="error" title="Video gallery unavailable" detail={error} />}{loading ? <StatePanel kind="loading" title="Loading videos" detail="Finding published video records." /> : items.length ? <div className="video-gallery-grid">{items.map((item) => <Card className="video-gallery-card" key={item.id}><Link to={`/videos/${item.id}`}><div className="video-gallery-card__image">{item.thumbnailUrl ? <img src={apiUrl(item.thumbnailUrl)} alt="" loading="lazy" /> : <video preload="metadata" src={apiUrl(item.mediaUrl)} aria-label={item.title || item.caption} />}</div><div><span className="eyebrow">{item.categoryName}</span><h2>{item.title || item.caption || 'PahadiKa video'}</h2><p>{item.description || item.caption}</p><span className="inline-link">Watch video →</span></div></Link><ContentEngagementActions contentType="GALLERY" id={item.id} /></Card>)}</div> : !error && <StatePanel kind="empty" title="No videos published yet" detail="Published videos will appear here after an admin adds them to the gallery." />}
  </main>;
}

export function VideoDetailPage() {
  const { videoId = '' } = useParams(); const { request } = useAuth();
  const [item, setItem] = useState<VideoItem | null>(null); const [loading, setLoading] = useState(true); const [error, setError] = useState('');
  useEffect(() => { let active = true; void request(`/community/managed-gallery/${encodeURIComponent(videoId)}`).then(json<VideoItem>).then((value) => { if (active) setItem(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'This video could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request, videoId]);
  return <main id="main-content" className="page video-detail-page">{loading ? <StatePanel kind="loading" title="Loading video" /> : error || !item ? <StatePanel kind="error" title="Video unavailable" detail={error || 'This video could not be found.'} /> : <article className="video-detail"><Link className="public-detail__back" to="/videos">← All videos</Link><video className="video-detail__player" controls playsInline preload="metadata" poster={item.thumbnailUrl ? apiUrl(item.thumbnailUrl) : undefined} src={apiUrl(item.mediaUrl)} aria-label={item.title || item.caption}>Video playback is not supported by this browser.</video><p className="eyebrow">{item.categoryName} · PahadiKa video</p><h1>{item.title || item.caption || 'PahadiKa video'}</h1>{item.description && <div className="public-detail__body">{item.description}</div>}<ContentEngagementActions contentType="GALLERY" id={item.id} /><Link className="inline-link" to={`/feedback?type=REPORT&targetType=GALLERY&targetId=${item.id}`}>Report this video →</Link></article>}</main>;
}
