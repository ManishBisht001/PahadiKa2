import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router';
import { useAuth, apiUrl } from '../auth/AuthContext';
import { getCommunityJson } from './api';
import type { District, PlaceSummary } from '../locations/types';
import Button from '../components/ui/Button';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import WishlistToggle from '../components/WishlistToggle';
import LikeButton from '../components/LikeButton';
import { contributionTypes, statusLabels, type CommunityCategory, type CommunityMediaType, type CommunityStory, type GalleryItem, type PageResponse, type SubmissionDetail, type SubmissionSummary, type SubmissionWrite } from './types';
import type { Language } from '../culture/types';

const COMMUNITY_FILE_LIMIT = 5 * 1024 * 1024;
const COMMUNITY_AUDIO_LIMIT = 25 * 1024 * 1024;
const COMMUNITY_VIDEO_LIMIT = 200 * 1024 * 1024;
const audioMimeByExtension: Record<string, string> = {
  mp3: 'audio/mpeg', m4a: 'audio/mp4', mp4: 'audio/mp4', ogg: 'audio/ogg', oga: 'audio/ogg',
  wav: 'audio/wav', wave: 'audio/wav', webm: 'audio/webm',
};
const audioExtensionByMime: Record<string, string> = {
  'audio/mpeg': 'mp3', 'audio/mp3': 'mp3', 'audio/mp4': 'm4a', 'audio/ogg': 'ogg', 'application/ogg': 'ogg',
  'audio/x-mp3': 'mp3', 'audio/x-m4a': 'm4a', 'audio/x-ogg': 'ogg',
  'audio/wav': 'wav', 'audio/x-wav': 'wav', 'audio/wave': 'wav', 'audio/vnd.wave': 'wav', 'audio/x-pn-wav': 'wav', 'audio/webm': 'webm',
};

function normalizedAudioFile(file: File): File | null {
  const mime = file.type.toLowerCase().split(';', 1)[0].trim();
  const extension = file.name.toLowerCase().split('.').pop() ?? '';
  const expectedMime = audioMimeByExtension[extension];
  const mimeExtension = audioExtensionByMime[mime];
  const genericMime = !mime || mime === 'application/octet-stream';
  const declaredMime = mimeExtension ? audioMimeByExtension[mimeExtension] : mime;
  if (expectedMime && !genericMime && declaredMime !== expectedMime) return null;
  const canonicalMime = expectedMime ?? audioMimeByExtension[mimeExtension ?? ''];
  if (!canonicalMime) return null;
  const safeName = file.name.includes('.') && expectedMime ? file.name : `recording.${mimeExtension ?? extension}`;
  return new File([file], safeName, { type: canonicalMime });
}

async function responseData<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => ({})) as { message?: string; title?: string; fieldErrors?: { field?: string; message?: string }[] };
  if (!response.ok) {
    const fields = body.fieldErrors?.map((item) => {
      const label = (item.field ?? 'value').replace(/([a-z])([A-Z])/g, '$1 $2').replaceAll('.', ' ');
      return `${label}: ${item.message ?? 'is invalid'}`;
    }).filter(Boolean) ?? [];
    throw new Error(fields.length ? fields.join(' · ') : body.message ?? body.title ?? `Request failed (${response.status}).`);
  }
  return body as T;
}

function dateLabel(value: string | null) {
  if (!value) return 'Date unavailable';
  const date = new Date(value);
  return Number.isNaN(date.valueOf()) ? 'Date unavailable' : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date);
}

function typeLabel(value: string) {
  return contributionTypes.find((item) => item.value === value)?.label ?? value;
}

function mediaIsVideo(value: string) { return value === 'VIDEO' || value.toLowerCase().startsWith('video/'); }
function mediaIsAudio(value: string) { return value === 'AUDIO' || value.toLowerCase().startsWith('audio/'); }

function PublicMedia({ item, className }: { item: GalleryItem; className?: string }) {
  if (!item.mediaId || !item.mediaUrl) return <div className="community-media-placeholder">Community note</div>;
  const src = apiUrl(item.mediaUrl);
  if (item.mediaType === 'VIDEO') return <video className={className ?? 'community-card__media'} controls preload="metadata" src={src} aria-label={item.title} />;
  if (item.mediaType === 'AUDIO') return <audio className={className ?? 'community-card__audio'} controls preload="metadata" src={src} aria-label={item.title} />;
  if (item.mediaType === 'PHOTO') return <img className={className ?? 'community-card__media'} src={src} alt={item.title} loading="lazy" />;
  return <div className="community-media-placeholder">Written experience</div>;
}

export function AuthenticatedCommunityMedia({ mediaId, mediaType, title, className }: {
  mediaId: string; mediaType: CommunityMediaType; title: string; className?: string;
}) {
  const { request } = useAuth();
  const [source, setSource] = useState('');
  const [error, setError] = useState('');
  useEffect(() => {
    let objectUrl = '';
    let active = true;
    void request(`/media/${mediaId}`).then(async (response) => {
      if (!response.ok) throw new Error('Private media preview is unavailable.');
      objectUrl = URL.createObjectURL(await response.blob());
      if (active) setSource(objectUrl);
    }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Media preview is unavailable.'); });
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [mediaId, request]);
  if (error) return <p className="community-inline-error" role="alert">{error}</p>;
  if (!source) return <p className="community-muted" role="status">Loading private media preview…</p>;
  return mediaType === 'VIDEO'
    ? <video className={className ?? 'community-detail__media'} controls preload="metadata" src={source} aria-label={title} />
    : mediaType === 'AUDIO'
      ? <audio className={className ?? 'community-detail__audio'} controls preload="metadata" src={source} aria-label={title} />
      : mediaType === 'PHOTO'
        ? <img className={className ?? 'community-detail__media'} src={source} alt={title} />
        : <div className={className ?? 'community-media-placeholder'}>Written experience</div>;
}

export function CommunityGalleryPage() {
  const { request } = useAuth();
  const [categories, setCategories] = useState<CommunityCategory[]>([]);
  const [category, setCategory] = useState('');
  const [mediaType, setMediaType] = useState('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<PageResponse<GalleryItem> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<CommunityCategory[]>('/community/categories', controller.signal)
      .then(setCategories).catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'Categories could not be loaded.'); });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    const query = new URLSearchParams({ page: String(page), size: '12' });
    if (category) query.set('category', category);
    if (mediaType) query.set('mediaType', mediaType);
    setLoading(true); setError('');
    void getCommunityJson<PageResponse<GalleryItem>>(`/community/gallery?${query}`, controller.signal)
      .then(setResult).catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'The community gallery could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [category, mediaType, page]);

  function resetPage(update: () => void) { update(); setPage(0); }

  return <main id="main-content" className="page community-page">
    <header className="community-hero"><p className="eyebrow">Pahadi Rang · Community gallery</p><h1>Places, moments, and voices.</h1><p>Browse approved photographs and videos by community category and media type. Place details remain attached to each contribution.</p><div className="community-hero__actions"><Link className="button button--primary" to="/community/submit?type=PHOTO">Contribute</Link><Link className="button button--secondary" to="/videos">Video gallery</Link><Link className="button button--secondary" to="/wishlist">My watchlist</Link></div></header>
    <section className="community-filter-panel" aria-label="Filter community gallery">
      <label className="form-field"><span>Category</span><select value={category} onChange={(event) => resetPage(() => setCategory(event.target.value))}><option value="">All categories</option>{categories.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select></label>
      <label className="form-field"><span>Media type</span><select value={mediaType} onChange={(event) => resetPage(() => setMediaType(event.target.value))}><option value="">All media</option><option value="PHOTO">Photographs</option><option value="VIDEO">Videos</option></select></label>
    </section>
    {error && <StatePanel kind="error" title="Gallery unavailable" detail={error} />}
    {loading ? <StatePanel kind="loading" title="Loading gallery" detail="Checking approved community submissions." /> : result?.items.length ? <>
      <p className="community-results-count">{result.totalElements} approved {result.totalElements === 1 ? 'contribution' : 'contributions'}</p>
      <div className="community-gallery-grid">{result.items.map((item) => <Card key={item.id} className="community-card"><Link to={`/pahadi-rang/${item.id}`} className="community-card__link"><PublicMedia item={item} /><div className="community-card__body"><span className="eyebrow">{item.categoryName || typeLabel(item.contributionType)}{item.locationName ? ` · ${item.locationName}` : ''}</span><h2>{item.title}</h2><p>{item.description}</p><small>Shared by {item.contributorDisplayName} · {dateLabel(item.publishedAt)}</small></div></Link><CommunityLikeActions item={item} /></Card>)}</div>
      {result.totalPages > 1 && <nav className="community-pagination" aria-label="Gallery pages"><Button variant="secondary" disabled={page === 0} onClick={() => setPage((current) => current - 1)}>Previous</Button><span>Page {page + 1} of {result.totalPages}</span><Button variant="secondary" disabled={page + 1 >= result.totalPages} onClick={() => setPage((current) => current + 1)}>Next</Button></nav>}
    </> : !error && <StatePanel kind="empty" title="No approved contributions in this view" detail="Try another filter or return after a community submission has been reviewed." />}
    <ManagedGalleryMedia request={request} categoryId={categories.find((item) => item.slug === category)?.id ?? ''} mediaType={mediaType} />
  </main>;
}

function ManagedGalleryMedia({ request, categoryId, mediaType }: {
  request: (path: string, init?: RequestInit) => Promise<Response>; categoryId: string; mediaType: string;
}) {
  const [items, setItems] = useState<{ id: string; mediaUrl: string; mediaType: string; categoryName: string; caption: string; title: string; description: string }[]>([]);
  const [error, setError] = useState('');
  useEffect(() => {
    const query = new URLSearchParams(); if (categoryId) query.set('categoryId', categoryId); if (mediaType) query.set('mediaType', mediaType);
    let active = true;
    void request(`/community/managed-gallery${query.size ? `?${query}` : ''}`)
      .then((response) => responseData<typeof items>(response)).then((rows) => { if (active) setItems(rows); })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Published media could not be loaded.'); });
    return () => { active = false; };
  }, [categoryId, mediaType, request]);
  if (error) return <StatePanel kind="error" title="Published media unavailable" detail={error} />;
  if (!items.length) return null;
  return <section className="community-managed-media"><p className="eyebrow">From PahadiKa</p><h2>Published photos, videos, and audio</h2><div className="community-gallery-grid">{items.map((item) => <Card key={item.id} className="community-card"><Link className="community-card__link" to={`/pahadi-rang/managed/${item.id}`}>{mediaIsVideo(item.mediaType)
      ? <div className="community-card__media-fallback" aria-label="Video thumbnail unavailable"><span aria-hidden="true">▶</span><small>Video · open details</small></div>
      : mediaIsAudio(item.mediaType)
        ? <div className="community-card__media-fallback community-card__media-fallback--audio" aria-label="Audio thumbnail"><span aria-hidden="true">♫</span><small>Audio · open details</small></div>
        : <img className="community-card__media" src={apiUrl(item.mediaUrl)} alt={item.title || item.caption || item.categoryName} loading="lazy" />}
      <div className="community-card__body"><span className="eyebrow">{item.categoryName}</span><h3>{item.title || item.caption || item.categoryName}</h3>{item.description && <p>{item.description}</p>}</div></Link><ContentEngagementActions contentType="GALLERY" id={item.id} /></Card>)}</div></section>;
}

export function ManagedGalleryDetailPage() {
  const { itemId = '' } = useParams();
  const { request } = useAuth();
  const [item, setItem] = useState<{ id: string; title: string; description: string; mediaUrl: string; mediaType: string; categoryName: string; caption: string; thumbnailUrl: string | null } | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    void request(`/community/managed-gallery/${encodeURIComponent(itemId)}`).then((response) => responseData<typeof item>(response))
      .then((value) => { if (active) setItem(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'This published media is unavailable.'); });
    return () => { active = false; };
  }, [itemId, request]);
  if (error) return <main id="main-content" className="page community-page"><StatePanel kind="error" title="Media unavailable" detail={error} /><Link to="/pahadi-rang">Return to Pahadi Rang</Link></main>;
  if (!item) return <main id="main-content" className="page community-page"><StatePanel kind="loading" title="Loading published media" /></main>;
  return <main id="main-content" className="page community-page community-detail"><Link className="community-back-link" to="/pahadi-rang">← Pahadi Rang</Link><article><p className="eyebrow">{item.categoryName} · From PahadiKa</p>{mediaIsVideo(item.mediaType)
    ? <video className="community-detail__media" controls playsInline preload="metadata" poster={item.thumbnailUrl ? apiUrl(item.thumbnailUrl) : undefined} src={apiUrl(item.mediaUrl)} aria-label={item.title || item.caption} />
    : mediaIsAudio(item.mediaType)
      ? <audio className="community-detail__audio" controls preload="metadata" src={apiUrl(item.mediaUrl)} aria-label={item.title || item.caption || item.categoryName} />
      : <img className="community-detail__media" src={apiUrl(item.mediaUrl)} alt={item.title || item.caption || item.categoryName} />}
    <h1>{item.title || item.caption || item.categoryName}</h1>{item.description && <p className="community-detail__description">{item.description}</p>}<ContentEngagementActions contentType="GALLERY" id={item.id} /></article></main>;
}

export function CommunityGalleryDetailPage() {
  const { submissionId } = useParams();
  const [related, setRelated] = useState<GalleryItem[]>([]);
  const [item, setItem] = useState<GalleryItem | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<GalleryItem>(`/community/gallery/${submissionId}`, controller.signal)
      .then((value) => {
        setItem(value);
        const query = new URLSearchParams({ mediaType: 'VIDEO', page: '0', size: '12' });
        if (value.categorySlug) query.set('category', value.categorySlug);
        void getCommunityJson<PageResponse<GalleryItem>>(`/community/gallery?${query}`, controller.signal)
          .then((result) => setRelated(result.items.filter((candidate) => candidate.id !== value.id)))
          .catch((reason) => { if (reason?.name !== 'AbortError') setRelated([]); });
      }).catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'This contribution is unavailable.'); });
    return () => controller.abort();
  }, [submissionId]);
  if (error) return <main id="main-content" className="page community-page"><StatePanel kind="error" title="Contribution unavailable" detail={error} /><Link to="/pahadi-rang">Return to the gallery</Link></main>;
  if (!item) return <main id="main-content" className="page community-page"><StatePanel kind="loading" title="Loading contribution" /></main>;
  return <main id="main-content" className="page community-page community-detail"><Link className="community-back-link" to="/pahadi-rang">← Community gallery</Link><article><header><p className="eyebrow">{item.categoryName || typeLabel(item.contributionType)}{item.locationName ? ` · ${item.locationName}` : ''}</p><h1>{item.title}</h1><p className="community-detail__meta">Shared by {item.contributorDisplayName} · {dateLabel(item.publishedAt)}</p></header>{item.mediaId ? <PublicMedia item={item} /> : null}<CommunityLikeActions item={item} /><p className="community-detail__description">{item.description}</p>{item.sourceName && <p className="community-source">Source or attribution: {item.sourceName}{item.sourceUrl && <> · <a href={item.sourceUrl} target="_blank" rel="noreferrer">Open source</a></>}</p>}</article>
    {related.length > 0 && <section className="community-related"><p className="eyebrow">More from this category</p><h2>Related videos</h2><div className="community-gallery-grid">{related.map((video) => <Card key={video.id} className="community-card"><Link to={`/pahadi-rang/${video.id}`} className="community-card__link"><PublicMedia item={video} /><div className="community-card__body"><h3>{video.title}</h3><p>{video.description}</p></div></Link><CommunityLikeActions item={video} /></Card>)}</div></section>}
  </main>;
}

export function CommunityExperienceDetailPage() {
  const { placeSlug = '', experienceId = '' } = useParams();
  const [item, setItem] = useState<GalleryItem | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<GalleryItem>(`/community/gallery/${experienceId}`, controller.signal)
      .then((value) => {
        if (value.locationSlug !== placeSlug) throw new Error('This place contribution is unavailable.');
        setItem(value);
      })
      .catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'This experience is unavailable.'); });
    return () => controller.abort();
  }, [experienceId]);
  if (error) return <main id="main-content" className="page community-page"><StatePanel kind="error" title="Experience unavailable" detail={error} /><Link to={`/explore/places/${placeSlug}`}>Return to this place</Link></main>;
  if (!item) return <main id="main-content" className="page community-page"><StatePanel kind="loading" title="Loading experience" /></main>;
  return <main id="main-content" className="page community-page community-experience-detail">
    <Link className="community-back-link" to={`/explore/places/${placeSlug}`}>← Back to {item.locationName || 'the place'}</Link>
    <article><header><p className="eyebrow">Visitor experience{item.locationName ? ` · ${item.locationName}` : ''}</p><h1>{item.title}</h1><p className="community-detail__meta">Shared by {item.contributorDisplayName} · {dateLabel(item.publishedAt)}</p></header>
      <PublicMedia item={item} className="community-experience-detail__media" />
      <CommunityLikeActions item={item} />
      <p className="community-detail__description community-experience-detail__text">{item.description}</p>
      {item.sourceName && <p className="community-source">Attribution: {item.sourceName}{item.sourceUrl && <> · <a href={item.sourceUrl} target="_blank" rel="noreferrer">Open source</a></>}</p>}
      {item.locationName && <p className="community-experience-detail__location">Place: <Link to={`/explore/places/${placeSlug}`}>{item.locationName}</Link>{item.districtName ? ` · ${item.districtName}` : ''}</p>}
    </article>
  </main>;
}

export function ContentEngagementActions({ contentType, id }: { contentType: 'GALLERY' | 'COMMUNITY'; id: string }) {
  return <div className="community-engagement"><LikeButton contentType={contentType} id={id} /><WishlistToggle type={contentType} id={id} /></div>;
}

export function CommunityLikeActions({ item }: { item: Pick<GalleryItem, 'id'> }) {
  return <ContentEngagementActions contentType="COMMUNITY" id={item.id} />;
}

export function CommunityReelsPage() {
  const [videos, setVideos] = useState<GalleryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<PageResponse<GalleryItem>>('/community/gallery?mediaType=VIDEO&page=0&size=50', controller.signal)
      .then((result) => setVideos(result.items))
      .catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'Videos could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, []);
  return <main id="main-content" className="page community-page community-reels"><header className="community-hero"><p className="eyebrow">Pahadi Rang · Reels</p><h1>Short views of the hills.</h1><p>Scroll vertically through approved community videos. Like or save a video with your PahadiKa account.</p><Link className="button button--secondary" to="/pahadi-rang">Browse all contributions</Link></header>
    {error && <StatePanel kind="error" title="Reels unavailable" detail={error} />}{loading && <StatePanel kind="loading" title="Loading reels" detail="Finding published community videos." />}
    {!loading && !error && (videos.length ? <div className="community-reel-feed">{videos.map((item, index) => <article className="community-reel" id={`reel-${item.id}`} key={item.id}><video controls playsInline preload="metadata" src={apiUrl(item.mediaUrl ?? '')} aria-label={item.title} /><div className="community-reel__shade" /><div className="community-reel__copy"><span className="eyebrow">{item.categoryName || typeLabel(item.contributionType)}{item.locationName ? ` · ${item.locationName}` : ''}</span><h2>{item.title}</h2><p>{item.description}</p><small>Shared by {item.contributorDisplayName}</small><Link to={`/pahadi-rang/${item.id}`}>Open contribution details →</Link><CommunityLikeActions item={item} /></div><nav className="community-reel__nav" aria-label={`Navigate videos from ${item.title}`}>{index > 0 && <a href={`#reel-${videos[index - 1].id}`} aria-label="Previous video">↑</a>}{index + 1 < videos.length && <a href={`#reel-${videos[index + 1].id}`} aria-label="Next video">↓</a>}</nav></article>)}</div> : !error && <StatePanel kind="empty" title="No videos published yet" detail="Approved community videos will appear here." />)}
  </main>;
}

export function CommunityWatchlistPage() {
  const { request } = useAuth();
  const [result, setResult] = useState<PageResponse<GalleryItem> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    let active = true;
    void request('/community/watchlist?page=0&size=50').then((response) => responseData<PageResponse<GalleryItem>>(response))
      .then((value) => { if (active) setResult(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Saved videos could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [request]);
  return <main id="main-content" className="page community-page"><p className="eyebrow">Pahadi Rang · Your videos</p><h1>Saved videos.</h1><p className="community-page__intro">Your watchlist is saved to your account and stays available when you return.</p>
    {error && <StatePanel kind="error" title="Watchlist unavailable" detail={error} />}{loading && <StatePanel kind="loading" title="Loading watchlist" />}
    {!loading && !error && (result?.items.length ? <div className="community-gallery-grid">{result.items.map((item) => <Card key={item.id} className="community-card"><Link to={`/pahadi-rang/${item.id}`} className="community-card__link"><PublicMedia item={item} /><div className="community-card__body"><span className="eyebrow">{item.categoryName || typeLabel(item.contributionType)}</span><h2>{item.title}</h2><p>{item.description}</p></div></Link><CommunityLikeActions item={item} /></Card>)}</div> : <StatePanel kind="empty" title="No saved videos yet" detail="Save a video from the gallery to add it here." />)}
  </main>;
}

export function CommunityStoriesPage() {
  const [languages, setLanguages] = useState<Language[]>([]);
  const [language, setLanguage] = useState('');
  const [stories, setStories] = useState<PageResponse<CommunityStory> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<Language[]>('/languages', controller.signal).then(setLanguages)
      .catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'Languages could not be loaded.'); });
    return () => controller.abort();
  }, []);
  useEffect(() => {
    const controller = new AbortController();
    const query = new URLSearchParams({ page: '0', size: '24' });
    if (language) query.set('language', language);
    setLoading(true);
    void getCommunityJson<PageResponse<CommunityStory>>(`/community/stories?${query}`, controller.signal)
      .then(setStories).catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'Regional stories could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [language]);
  return <main id="main-content" className="page community-page"><p className="eyebrow">Boli Sikho · Regional stories</p><h1>Stories in our languages.</h1><p className="community-page__intro">Read community stories in Kumauni, Garhwali, and other regional languages, with optional Hindi or English translations and audio.</p><div className="community-hero__actions"><Link className="button button--primary" to="/community/submit?type=STORY">Contribute a story</Link><Link className="button button--secondary" to="/boli-sikho">Back to language lessons</Link></div>
    <label className="form-field"><span>Language</span><select value={language} onChange={(event) => setLanguage(event.target.value)}><option value="">All regional languages</option>{languages.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select></label>
    {error && <StatePanel kind="error" title="Stories unavailable" detail={error} />}{loading && <StatePanel kind="loading" title="Loading stories" />}
    {!loading && !error && (stories?.items.length ? <div className="community-story-grid">{stories.items.map((story) => <Card key={story.id} className="community-story-card"><Link to={`/boli-sikho/stories/${story.id}`}><span className="eyebrow">{story.languageName} · Shared by {story.contributorDisplayName}</span><h2>{story.title}</h2><p>{story.storyText}</p></Link>{story.hindiTranslation && <p lang="hi"><strong>Hindi:</strong> {story.hindiTranslation}</p>}{story.englishTranslation && <p><strong>English:</strong> {story.englishTranslation}</p>}{story.audioUrl && <audio controls preload="none" src={apiUrl(story.audioUrl)} aria-label={`Audio for ${story.title}`} />}<ContentEngagementActions contentType="COMMUNITY" id={story.id} /></Card>)}</div> : <StatePanel kind="empty" title="No stories published yet" detail="Stories appear after a moderator approves the submission." />)}
  </main>;
}

export function CommunityStoryDetailPage() {
  const { submissionId = '' } = useParams();
  const [story, setStory] = useState<CommunityStory | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void getCommunityJson<CommunityStory>(`/community/stories/${submissionId}`, controller.signal)
      .then(setStory).catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'This story is unavailable.'); });
    return () => controller.abort();
  }, [submissionId]);
  if (error) return <main id="main-content" className="page community-page"><StatePanel kind="error" title="Story unavailable" detail={error} /><Link to="/boli-sikho/stories">Return to regional stories</Link></main>;
  if (!story) return <main id="main-content" className="page community-page"><StatePanel kind="loading" title="Loading story" /></main>;
  return <article id="main-content" className="page community-page community-story-detail"><Link className="community-back-link" to="/boli-sikho/stories">← Regional stories</Link><p className="eyebrow">{story.languageName} · Shared by {story.contributorDisplayName}</p><h1>{story.title}</h1><ContentEngagementActions contentType="COMMUNITY" id={story.id} /><p lang={story.languageSlug} className="community-story-detail__text">{story.storyText}</p>{story.audioUrl && <audio controls preload="metadata" src={apiUrl(story.audioUrl)} aria-label={`Audio for ${story.title}`} />}{story.hindiTranslation && <section><h2>Hindi meaning</h2><p lang="hi">{story.hindiTranslation}</p></section>}{story.englishTranslation && <section><h2>English translation</h2><p>{story.englishTranslation}</p></section>}</article>;
}

export function SubmissionEditor({ existing, initialType = 'STORY', presetDistrictId = '', presetLocationId = '', contextualPlace = false, placeName, onSubmitted }: {
  existing?: SubmissionDetail; initialType?: SubmissionWrite['contributionType']; presetDistrictId?: string; presetLocationId?: string;
  contextualPlace?: boolean; placeName?: string; onSubmitted?: (detail: SubmissionDetail) => void;
}) {
  const { request, upload } = useAuth();
  const navigate = useNavigate();
  const initial = existing?.submission;
  const [title, setTitle] = useState(initial?.title ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [contributionType, setContributionType] = useState<SubmissionWrite['contributionType']>(initial?.contributionType ?? initialType);
  const [districtId, setDistrictId] = useState(initial?.districtId ?? presetDistrictId);
  const [locationId, setLocationId] = useState(initial?.locationId ?? presetLocationId);
  const [categoryId, setCategoryId] = useState(initial?.categoryId ?? '');
  const [storyLanguageId, setStoryLanguageId] = useState(existing?.storyLanguageId ?? '');
  const [hindiTranslation, setHindiTranslation] = useState(existing?.hindiTranslation ?? '');
  const [englishTranslation, setEnglishTranslation] = useState(existing?.englishTranslation ?? '');
  const [sourceName, setSourceName] = useState(existing?.sourceName ?? '');
  const [sourceUrl, setSourceUrl] = useState(existing?.sourceUrl ?? '');
  const [rightsDeclared, setRightsDeclared] = useState(existing?.rightsDeclared ?? false);
  const [consentConfirmed, setConsentConfirmed] = useState(existing?.consentConfirmed ?? false);
  const [file, setFile] = useState<File | null>(null);
  const [uploaded, setUploaded] = useState<{ file: File; id: string } | null>(null);
  const [progress, setProgress] = useState(0);
  const [districts, setDistricts] = useState<District[]>([]);
  const [places, setPlaces] = useState<PlaceSummary[]>([]);
  const [categories, setCategories] = useState<CommunityCategory[]>([]);
  const [languages, setLanguages] = useState<Language[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    void Promise.all([
      getCommunityJson<PageResponse<District>>('/districts?size=50', controller.signal),
      getCommunityJson<CommunityCategory[]>('/community/categories', controller.signal),
      getCommunityJson<Language[]>('/languages', controller.signal),
    ]).then(([districtResult, categoryResult, languageResult]) => { setDistricts(districtResult.items); setCategories(categoryResult); setLanguages(languageResult); })
      .catch((reason) => { if (reason?.name !== 'AbortError') setError(reason instanceof Error ? reason.message : 'Districts could not be loaded.'); });
    return () => controller.abort();
  }, []);
  useEffect(() => {
    if (!districtId) { setPlaces([]); return; }
    const controller = new AbortController();
    void getCommunityJson<PageResponse<PlaceSummary>>(`/places?district=${encodeURIComponent(districts.find((item) => item.id === districtId)?.slug ?? '')}&size=50`, controller.signal)
      .then((result) => setPlaces(result.items)).catch((reason) => { if (reason?.name !== 'AbortError') setPlaces([]); });
    return () => controller.abort();
  }, [districtId, districts]);

  async function submit(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      if (contributionType === 'EXPERIENCE' && (!districtId || !locationId)) throw new Error('Choose the existing place this experience is about.');
      if (!categoryId) throw new Error('Choose a community category.');
      if (contributionType === 'STORY' && !storyLanguageId) throw new Error('Choose the regional language for this story.');
      const needsMedia = contributionType === 'PHOTO' || contributionType === 'VIDEO';
      if (needsMedia && !file && !initial?.mediaId) throw new Error('Choose a photo or video for this contribution.');
      let mediaId = initial?.mediaId ?? null;
      if (file) {
        const audioFile = contributionType === 'STORY' ? normalizedAudioFile(file) : null;
        const baseMime = file.type.toLowerCase().split(';', 1)[0].trim();
        const isAudio = audioFile !== null;
        const isImage = baseMime === 'image/jpeg' || baseMime === 'image/png';
        const isVideo = baseMime === 'video/mp4' || baseMime === 'video/webm';
        if (contributionType === 'STORY' && !audioFile) throw new Error('Choose an MP3, M4A, OGG, WAV, or WebM audio recording.');
        if (!isAudio && !isImage && !isVideo) throw new Error('Choose a JPEG, PNG, MP4, WebM, or supported audio file.');
        if (isAudio && contributionType !== 'STORY') throw new Error('Audio uploads are available for regional stories.');
        const uploadFile = audioFile ?? file;
        const maxBytes = isAudio ? COMMUNITY_AUDIO_LIMIT : isVideo ? COMMUNITY_VIDEO_LIMIT : COMMUNITY_FILE_LIMIT;
        if (file.size > maxBytes) throw new Error(`The selected file exceeds the ${Math.floor(maxBytes / (1024 * 1024))} MB upload limit.`);
        if (!uploaded || uploaded.file !== file) {
          const body = new FormData(); body.set('file', uploadFile);
          const uploadResponse = await upload(isAudio ? '/media/community-audio' : '/media/community', body, setProgress);
          const uploadedMedia = await responseData<{ id: string; mediaType: CommunityMediaType }>(uploadResponse);
          setUploaded({ file, id: uploadedMedia.id });
          mediaId = uploadedMedia.id;
        } else mediaId = uploaded.id;
      }
      const payload: SubmissionWrite = { title, description: description.trim() || title.trim(), contributionType: contributionType as SubmissionWrite['contributionType'],
        districtId: districtId || null, locationId: locationId || null, mediaId, sourceName, sourceUrl, rightsDeclared, consentConfirmed,
        categoryId, storyLanguageId: contributionType === 'STORY' ? storyLanguageId : null,
        hindiTranslation: contributionType === 'STORY' ? hindiTranslation : null,
        englishTranslation: contributionType === 'STORY' ? englishTranslation : null };
      const path = initial ? `/community/submissions/${initial.id}` : '/community/submissions';
      const response = await request(path, { method: initial ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      const result = await responseData<SubmissionDetail>(response);
      setNotice('Submission sent for review. It remains private while pending.');
      if (onSubmitted) onSubmitted(result);
      else navigate(`/community/submissions/${result.submission.id}`);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The submission could not be saved.'); }
    finally { setBusy(false); }
  }

  return <form className="community-form" onSubmit={(event) => void submit(event)}>
    <label className="form-field"><span>{contextualPlace ? 'Experience title' : 'Title'}</span><input required maxLength={180} value={title} onChange={(event) => setTitle(event.target.value)} /></label>
    <label className="form-field"><span>{contextualPlace ? 'Short caption or description (optional)' : 'Description'}</span><textarea required={!contextualPlace} maxLength={12000} rows={5} value={description} onChange={(event) => setDescription(event.target.value)} /></label>
    {contextualPlace ? <p className="community-muted">{typeLabel(contributionType)} for {placeName ?? 'this place'}.</p> : <label className="form-field"><span>Contribution type</span><select value={contributionType} onChange={(event) => setContributionType(event.target.value as SubmissionWrite['contributionType'])}>{contributionTypes.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</select></label>}
    <label className="form-field"><span>Community category</span><select required value={categoryId} onChange={(event) => setCategoryId(event.target.value)}><option value="">Choose a category</option>{categories.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
    {!contextualPlace && <><label className="form-field"><span>District (optional)</span><select required={contributionType === 'EXPERIENCE'} value={districtId} onChange={(event) => { setDistrictId(event.target.value); setLocationId(''); }}><option value="">{contributionType === 'EXPERIENCE' ? 'Choose a district' : 'No district selected'}</option>{districts.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
    <label className="form-field"><span>Existing place {contributionType === 'EXPERIENCE' ? '(required for experiences)' : '(optional)'}</span><select required={contributionType === 'EXPERIENCE'} value={locationId} onChange={(event) => setLocationId(event.target.value)} disabled={!districtId}><option value="">Choose a place</option>{places.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label></>}
    {contributionType === 'STORY' && <><label className="form-field"><span>Story language</span><select required value={storyLanguageId} onChange={(event) => setStoryLanguageId(event.target.value)}><option value="">Choose a language</option>{languages.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label><label className="form-field"><span>Hindi translation (optional)</span><textarea rows={3} maxLength={50000} value={hindiTranslation} onChange={(event) => setHindiTranslation(event.target.value)} /></label><label className="form-field"><span>English translation (optional)</span><textarea rows={3} maxLength={50000} value={englishTranslation} onChange={(event) => setEnglishTranslation(event.target.value)} /></label></>}
    <label className="form-field"><span>{contributionType === 'STORY' ? 'Audio recording (optional)' : contributionType === 'PHOTO' ? 'Photograph' : contributionType === 'VIDEO' ? 'Video' : 'Photo or video (optional)'}</span><input type="file" accept={contributionType === 'STORY' ? 'audio/mpeg,audio/mp4,audio/ogg,audio/wav,audio/webm,.mp3,.m4a,.ogg,.wav,.webm' : contributionType === 'PHOTO' ? 'image/jpeg,image/png,.jpg,.jpeg,.png' : contributionType === 'VIDEO' ? 'video/mp4,video/webm,.mp4,.webm' : 'image/jpeg,image/png,video/mp4,video/webm,.jpg,.jpeg,.png,.mp4,.webm'} onChange={(event) => { setFile(event.target.files?.[0] ?? null); setUploaded(null); setProgress(0); }} /><small>{contributionType === 'STORY' ? 'MP3, M4A, OGG, WAV, or WebM · 25 MB maximum. Upload an oral reading or narration.' : 'JPEG or PNG up to 5 MB · MP4 or WebM video up to 200 MB. Content and dimensions are checked by the server.'}</small></label>
    {initial?.mediaId && !file && <p className="community-muted">The current media attachment will be kept.</p>}
    {busy && file && <div className="community-progress" role="status"><progress max="100" value={progress} /><span>Uploading {progress}%</span></div>}
    <label className="form-field"><span>Source or attribution name (optional)</span><input maxLength={180} value={sourceName} onChange={(event) => setSourceName(event.target.value)} /></label>
    <label className="form-field"><span>Source URL (optional)</span><input type="url" maxLength={800} value={sourceUrl} onChange={(event) => setSourceUrl(event.target.value)} /></label>
    <label className="community-consent"><input type="checkbox" checked={rightsDeclared} onChange={(event) => setRightsDeclared(event.target.checked)} required /><span>I own this content or have permission to submit it.</span></label>
    <label className="community-consent"><input type="checkbox" checked={consentConfirmed} onChange={(event) => setConsentConfirmed(event.target.checked)} required /><span>I consent to review and publication if the submission is approved.</span></label>
    <p className="community-muted">New submissions start as pending and are not publicly visible until a moderator approves them.</p>
    {error && <StatePanel kind="error" title="Submission could not be saved" detail={error} />}{notice && <p role="status" className="community-notice">{notice}</p>}
    <Button type="submit" disabled={busy}>{busy ? 'Sending…' : initial ? 'Resubmit for review' : 'Submit for review'}</Button>
  </form>;
}

export function CommunitySubmitPage() {
  const [params] = useSearchParams();
  const requestedType = params.get('type')?.toUpperCase() ?? 'STORY';
  const initialType = contributionTypes.some((item) => item.value === requestedType) ? requestedType as SubmissionWrite['contributionType'] : 'STORY';
  return <main id="main-content" className="page community-page"><p className="eyebrow">Community contribution</p><h1>Share something you know.</h1><p className="community-page__intro">Describe the contribution and its source. A moderator reviews every submission before it appears in the public gallery.</p><Card className="community-form-card"><SubmissionEditor initialType={initialType} presetDistrictId={params.get('district') ?? ''} presetLocationId={params.get('location') ?? ''} /></Card></main>;
}

export function MyCommunitySubmissionsPage() {
  const { request } = useAuth();
  const [result, setResult] = useState<PageResponse<SubmissionSummary> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<'APPROVED' | 'PENDING' | 'NEEDS_ATTENTION' | 'ALL'>('APPROVED');
  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    void request(`/community/submissions/mine?page=${page}&size=12&status=${status}`).then((response) => responseData<PageResponse<SubmissionSummary>>(response))
      .then((value) => { if (active) setResult(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Submissions could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [page, request, status]);
  function chooseStatus(next: 'APPROVED' | 'PENDING' | 'NEEDS_ATTENTION' | 'ALL') { setStatus(next); setPage(0); }
  const statusTabs: { value: 'APPROVED' | 'PENDING' | 'NEEDS_ATTENTION' | 'ALL'; label: string }[] = [
    { value: 'APPROVED', label: 'Approved' }, { value: 'PENDING', label: 'Pending' },
    { value: 'NEEDS_ATTENTION', label: 'Needs changes / rejected' }, { value: 'ALL', label: 'All' },
  ];
  const emptyCopy = status === 'APPROVED' ? 'Approved contributions will appear here.'
    : status === 'PENDING' ? 'You do not have any submissions waiting for review.'
      : status === 'NEEDS_ATTENTION' ? 'No submissions need changes or have been rejected.' : 'Your submissions and review feedback will appear here.';
  return <main id="main-content" className="page community-page"><p className="eyebrow">Your space · Contributions</p><h1>My submissions.</h1><p className="community-page__intro">Review your submission status and any feedback from the moderation team.</p><Link className="button button--primary" to="/community/submit">New contribution</Link>
    <nav className="community-submission-tabs" aria-label="Filter submissions">{statusTabs.map((tab) => <button key={tab.value} type="button" aria-pressed={status === tab.value} onClick={() => chooseStatus(tab.value)}>{tab.label}</button>)}</nav>
    {error && <StatePanel kind="error" title="Submissions unavailable" detail={error} />}{loading ? <StatePanel kind="loading" title="Loading submissions" /> : result?.items.length ? <div className="community-submission-grid">{result.items.map((item) => <Card key={item.id} className="community-submission-tile">
      <Link className="community-submission-tile__link" to={`/community/submissions/${item.id}`}>
        <div className="community-submission-tile__preview">{item.mediaId && item.mediaType !== 'TEXT'
          ? <AuthenticatedCommunityMedia mediaId={item.mediaId} mediaType={item.mediaType} title={item.title} className="community-submission-tile__media" />
          : <span className="community-media-placeholder">Written contribution</span>}</div>
        <div className="community-submission-tile__body"><span className={`community-status community-status--${item.status.toLowerCase().replaceAll('_', '-')}`}>{statusLabels[item.status]}</span><h2>{item.title}</h2><p className="community-submission-tile__meta">{typeLabel(item.contributionType)} · {item.locationName || item.districtName || 'Location not set'} · {dateLabel(item.createdAt)}</p>{item.description && <p className="community-submission-tile__description">{item.description}</p>}{item.moderationFeedback && <blockquote>{item.moderationFeedback}</blockquote>}</div>
      </Link>
    </Card>)}</div> : !error && <StatePanel kind="empty" title="Nothing in this view yet" detail={emptyCopy} />}
    {result && result.totalPages > 1 && <nav className="community-pagination" aria-label="Submission pages"><Button variant="secondary" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Previous</Button><span>Page {page + 1} of {result.totalPages}</span><Button variant="secondary" disabled={page + 1 >= result.totalPages} onClick={() => setPage((value) => value + 1)}>Next</Button></nav>}
  </main>;
}

export function MyCommunitySubmissionDetailPage() {
  const { submissionId } = useParams();
  const { request } = useAuth();
  const [detail, setDetail] = useState<SubmissionDetail | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    void request(`/community/submissions/${submissionId}`).then((response) => responseData<SubmissionDetail>(response))
      .then((value) => { if (active) setDetail(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'This submission is unavailable.'); });
    return () => { active = false; };
  }, [request, submissionId]);
  if (error) return <main id="main-content" className="page community-page"><StatePanel kind="error" title="Submission unavailable" detail={error} /><Link to="/community/submissions">Return to my submissions</Link></main>;
  if (!detail) return <main id="main-content" className="page community-page"><StatePanel kind="loading" title="Loading submission" /></main>;
  const item = detail.submission;
  return <main id="main-content" className="page community-page community-detail"><Link className="community-back-link" to="/community/submissions">← My submissions</Link><article><p className="eyebrow">{typeLabel(item.contributionType)} · {item.districtName}</p><h1>{item.title}</h1><span className={`community-status community-status--${item.status.toLowerCase().replaceAll('_', '-')}`}>{statusLabels[item.status]}</span><p className="community-detail__description">{detail.description}</p>{item.mediaId && <AuthenticatedCommunityMedia mediaId={item.mediaId} mediaType={item.mediaType} title={item.title} />}{item.moderationFeedback && <blockquote className="community-feedback">Latest feedback: {item.moderationFeedback}</blockquote>}
      <section className="community-history"><h2>Review history</h2>{detail.history.length ? <ol>{detail.history.map((event) => <li key={event.id}><strong>{event.action.replaceAll('_', ' ')}</strong><span>{event.moderatorDisplayName} · {dateLabel(event.createdAt)}</span>{event.reason && <p>{event.reason}</p>}</li>)}</ol> : <p>No review events yet.</p>}</section>
      {item.status === 'CHANGES_REQUESTED' && <section className="community-edit"><h2>Update and resubmit</h2><p>Editing sends the submission back to the pending queue.</p><SubmissionEditor existing={detail} />
      </section>}
    </article></main>;
}
