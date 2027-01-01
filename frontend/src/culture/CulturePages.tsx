import { useEffect, useState } from 'react';
import { Link, useSearchParams, useParams } from 'react-router';
import StatePanel from '../components/ui/StatePanel';
import WishlistToggle from '../components/WishlistToggle';
import LikeButton from '../components/LikeButton';
import { apiUrl } from '../auth/AuthContext';
import { fetchApiJson } from '../locations/api';
import type { Comparison, CultureCategory, CultureTopic, Language, Page, Story, StoryCategory } from './types';

function useLoad<T>(url: string) {
  const [value, setValue] = useState<T | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    void fetchApiJson<T>(url).then((result) => { if (active) setValue(result); })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'The cultural library could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [url, reload]);
  return { value, error, loading, retry: () => setReload((n) => n + 1) };
}

function PageState({ loading, error, retry }: { loading: boolean; error: string; retry: () => void }) {
  if (loading) return <StatePanel kind="loading" title="Opening the cultural library" detail="Loading published material from the PahadiKa archive." />;
  if (error) return <div className="culture-state"><StatePanel kind="error" title="The library is unavailable" detail={error} /><button className="button button--secondary" onClick={retry}>Try again</button></div>;
  return null;
}

function Cover({ src, alt, className = '' }: { src: string | null; alt: string | null; className?: string }) {
  const [failed, setFailed] = useState(false);
  if (!src || failed) return <div className={`culture-cover culture-cover--empty ${className}`} aria-label="No photograph available"><span>Field notes · PahadiKa</span></div>;
  return <img className={`culture-cover ${className}`} src={src} alt={alt || ''} loading="lazy" onError={() => setFailed(true)} />;
}

function topicFallback(topic: CultureTopic) {
  const words = `${topic.slug} ${topic.title} ${topic.categoryName}`.toLowerCase();
  if (/architecture|home|house|custom|ritual|lifestyle|occupation/.test(words)) return '/images/demo/traditional-uttarakhand-home.jpg';
  if (/festival|temple|pilgrim|worship|celebration/.test(words)) return '/images/demo/badrinath-temple.jpg';
  if (/river|water|mana|saraswati/.test(words)) return '/images/demo/saraswati-river-mana.jpg';
  if (/mountain|himalaya|nanda|snow|landscape/.test(words)) return '/images/demo/nanda-devi-joshimath.jpg';
  if (/food|cuisine|clothing|jewellery|jewelry|folk|music|dance|art|craft|tradition/.test(words)) return '/images/demo/himalayas-uttarakhand.jpg';
  return '/images/demo/nainital-snow-peaks.jpg';
}

function CultureTopicCard({ topic, index, heading }: { topic: CultureTopic; index: number; heading: 'h2' | 'h3' }) {
  const [failed, setFailed] = useState(false);
  const src = !failed && topic.coverImageUrl ? apiUrl(topic.coverImageUrl) : topicFallback(topic);
  return <Link className="culture-topic-card" to={`/sanskriti-gyan/topics/${topic.slug}`}>
    <img className="culture-topic-card__image" src={src} alt="" aria-hidden="true" loading="lazy" onError={() => { if (topic.coverImageUrl && !failed) setFailed(true); }} />
    <span className="culture-topic-card__number">{String(topic.displayOrder > 0 ? topic.displayOrder : index + 1).padStart(2, '0')}</span>
    <div className="culture-topic-card__copy"><span className="eyebrow">{topic.categoryName}</span>{heading === 'h2' ? <h2>{topic.title}</h2> : <h3>{topic.title}</h3>}<p>{topic.introduction}</p><Status value={topic.contentStatus} /></div>
  </Link>;
}

function Status({ value }: { value: string }) {
  const label = value === 'VERIFIED' ? 'Verified' : value === 'COMMUNITY_REVIEWED' ? 'Community reviewed' : value === 'NEEDS_REVIEW' ? 'Needs review' : 'Unverified';
  return <span className={`culture-status culture-status--${value.toLowerCase().replaceAll('_', '-')}`}>{label}</span>;
}

function SectionTitle({ eyebrow, title, detail, to, action }: { eyebrow: string; title: string; detail?: string; to?: string; action?: string }) {
  return <div className="culture-section-heading"><div><p className="eyebrow">{eyebrow}</p><h2>{title}</h2>{detail && <p>{detail}</p>}</div>{to && <Link className="inline-link" to={to}>{action ?? 'Browse all'} <span aria-hidden="true">→</span></Link>}</div>;
}

export function CultureLandingPage() {
  const categories = useLoad<CultureCategory[]>('/culture/categories');
  const topics = useLoad<Page<CultureTopic>>('/culture/topics?featured=true&size=8');
  const comparisons = useLoad<Page<Comparison>>('/culture/comparisons?featured=true&size=4');
  const pending = categories.loading || topics.loading || comparisons.loading;
  const error = categories.error || topics.error || comparisons.error;
  const retry = () => { categories.retry(); topics.retry(); comparisons.retry(); };
  if (pending || error) return <div className="page culture-page"><PageState loading={pending} error={error} retry={retry} /></div>;
  const topicItems = topics.value?.items ?? [];
  const comparisonItems = comparisons.value?.items ?? [];
  return <div className="page culture-page">
    <section className="culture-hero">
      <div className="culture-hero__copy"><p className="eyebrow">Sanskriti Gyan · A living archive</p><h1>Discover the Culture of Uttarakhand</h1><p>Explore traditions, heritage, customs, and community knowledge through source-linked stories and learning notes.</p><div className="culture-hero__actions"><Link className="button button--primary" to="/sanskriti-gyan/topics">Explore culture topics</Link></div></div>
      <div className="culture-hero__art" aria-hidden="true"><span className="culture-hero__orbit culture-hero__orbit--one" /><span className="culture-hero__orbit culture-hero__orbit--two" /><span className="culture-hero__sun" /><span className="culture-hero__ridge culture-hero__ridge--back" /><span className="culture-hero__ridge culture-hero__ridge--front" /><span className="culture-hero__stamp">संस्कृति<br />&amp; स्मृति</span></div>
    </section>
    <section className="culture-section"><SectionTitle eyebrow="Browse by theme" title="Culture has many threads." detail="Choose a topic to explore published notes and sources." to="/sanskriti-gyan/topics" action="All topics" />
      {categories.value?.length ? <div className="culture-category-grid">{categories.value.map((category, index) => <Link className="culture-category-card" key={category.id} to={`/sanskriti-gyan/category/${category.slug}`}><span className="culture-category-card__number">{String(index + 1).padStart(2, '0')}</span><strong>{category.name}</strong><span>{category.description || 'Open published notes and community reviewed material.'}</span><i aria-hidden="true">↗</i></Link>)}</div> : <StatePanel kind="empty" title="No topics have been added yet" detail="Culture categories will appear here when the archive is ready." />}
    </section>
    <section className="culture-section"><SectionTitle eyebrow="Featured topics" title="Notes from the archive." to="/sanskriti-gyan/topics" action="See topics" />
      {topicItems.length ? <div className="culture-card-grid">{topicItems.map((topic, index) => <CultureTopicCard key={topic.id} topic={topic} index={index} heading="h3" />)}</div> : <StatePanel kind="empty" title="Featured topics are being prepared" detail="Published culture topics will appear here after editorial review." />}
    </section>
    <section className="culture-section culture-section--compare"><SectionTitle eyebrow="Then & now" title="Change, with context." detail="Historical evidence and present-day interpretation are shown separately." to="/sanskriti-gyan/then-now" action="View comparisons" />
      {comparisonItems.length ? <div className="culture-comparison-preview">{comparisonItems.map((item) => <Link to="/sanskriti-gyan/then-now" className="culture-comparison-preview__item" key={item.id}><span>{item.categoryName || 'Culture note'}</span><strong>{item.title}</strong><small>{item.historicalLabel} / {item.presentLabel}</small></Link>)}</div> : <StatePanel kind="empty" title="No comparisons published" detail="The comparison view will fill from reviewed Then vs Now records." />}
    </section>
  </div>;
}

export function CultureTopicListPage() {
  const { categorySlug } = useParams();
  const [params] = useSearchParams();
  const category = params.get('category') ?? categorySlug ?? '';
  const categories = useLoad<CultureCategory[]>('/culture/categories');
  const topics = useLoad<Page<CultureTopic>>(`/culture/topics?size=24${category ? `&category=${encodeURIComponent(category)}` : ''}`);
  const pending = categories.loading || topics.loading;
  const error = categories.error || topics.error;
  const retry = () => { categories.retry(); topics.retry(); };
  return <div className="page culture-page"><div className="culture-page-heading"><p className="eyebrow">Sanskriti Gyan · Culture topics</p><h1>Explore a topic.</h1><p>Published material is organized by theme and carries its review status and source notes.</p></div>
    <div className="culture-filter-row"><Link className={!category ? 'is-current' : ''} to="/sanskriti-gyan/topics">All topics</Link>{categories.value?.map((item) => <Link className={category === item.slug ? 'is-current' : ''} key={item.id} to={`/sanskriti-gyan/topics?category=${item.slug}`}>{item.name}</Link>)}</div>
    <PageState loading={pending} error={error} retry={retry} />
    {!pending && !error && (topics.value?.items.length ? <div className="culture-card-grid">{topics.value.items.map((topic, index) => <CultureTopicCard key={topic.id} topic={topic} index={index} heading="h2" />)}</div> : <StatePanel kind="empty" title="No published topics in this view" detail="Try another category or return to the full topic list." />)}
  </div>;
}

export function CultureTopicDetailPage() {
  const { topicSlug = '' } = useParams();
  const topic = useLoad<CultureTopic>(`/culture/topics/${encodeURIComponent(topicSlug)}`);
  const related = useLoad<Page<CultureTopic>>('/culture/topics?size=50');
  if (topic.loading) return <div className="page culture-page"><PageState loading error="" retry={topic.retry} /></div>;
  if (topic.error || !topic.value) return <div className="page culture-page"><PageState loading={false} error={topic.error || 'Topic unavailable'} retry={topic.retry} /></div>;
  const item = topic.value;
  const relatedItems = related.value?.items.filter((candidate) => item.relatedTopicIds.includes(candidate.id)) ?? [];
  return <article className="page culture-page culture-article"><nav className="culture-breadcrumb" aria-label="Breadcrumb"><Link to="/">Home</Link><span>/</span><Link to="/sanskriti-gyan">Sanskriti Gyan</Link><span>/</span><Link to={`/sanskriti-gyan/category/${item.categorySlug}`}>{item.categoryName}</Link><span>/</span><span>{item.title}</span></nav>
    <header className="culture-article__header"><span className="eyebrow">{item.categoryName}</span><h1>{item.title}</h1><p>{item.introduction}</p><Status value={item.contentStatus} /><LikeButton contentType="CULTURE" id={item.id} /></header>
    <Cover src={item.coverImageUrl} alt={item.coverAltText} className="culture-article__cover" />
    <div className="culture-article__body">{item.body.split(/\n{2,}/).filter(Boolean).map((paragraph, index) => <p key={index}>{paragraph}</p>)}</div>
    {(item.sourceName || item.sourceUrl) && <aside className="culture-source"><span className="eyebrow">Source record</span><p>{item.sourceName}{item.sourceName && item.sourceUrl ? ' · ' : ''}{item.sourceUrl && <a href={item.sourceUrl} target="_blank" rel="noreferrer">Open source ↗</a>}</p></aside>}
    {related.error && <StatePanel kind="error" title="Related topics unavailable" detail={related.error} />}
    {relatedItems.length > 0 && <section className="culture-section"><SectionTitle eyebrow="Follow another thread" title="Related topics." /> <div className="culture-related-links">{relatedItems.map((candidate) => <Link key={candidate.id} to={`/sanskriti-gyan/topics/${candidate.slug}`}>{candidate.title} <span aria-hidden="true">→</span></Link>)}</div></section>}
  </article>;
}

export function ThenNowPage() {
  const comparisons = useLoad<Page<Comparison>>('/culture/comparisons?size=50');
  return <div className="page culture-page"><div className="culture-page-heading"><p className="eyebrow">Culture · Then & Now</p><h1>Change, with context.</h1><p>Each comparison keeps sourced historical notes distinct from present-day editorial interpretation.</p></div>
    <PageState loading={comparisons.loading} error={comparisons.error} retry={comparisons.retry} />
    {!comparisons.loading && !comparisons.error && (comparisons.value?.items.length ? <div className="culture-comparison-list">{comparisons.value.items.map((item) => <article className="culture-comparison" key={item.id}><header><span className="eyebrow">{item.categoryName || 'Culture comparison'}</span><h2>{item.title}</h2><Status value={item.contentStatus} /></header><div className="culture-comparison__columns"><section><Cover src={item.historicalImageUrl} alt={item.historicalLabel} /><span className="culture-comparison__label">{item.historicalLabel}</span><p>{item.historicalDescription}</p></section><section><Cover src={item.presentImageUrl} alt={item.presentLabel} /><span className="culture-comparison__label">{item.presentLabel}</span><p>{item.presentDescription}</p></section></div>{item.evidenceNote && <div className="culture-comparison__evidence"><strong>Documented context</strong><p>{item.evidenceNote}</p>{item.sourceUrl && <a href={item.sourceUrl} target="_blank" rel="noreferrer">{item.sourceName || 'Open source'} ↗</a>}</div>}{item.editorialNote && <div className="culture-comparison__editorial"><strong>Editorial interpretation</strong><p>{item.editorialNote}</p></div>}</article>)}</div> : <StatePanel kind="empty" title="No comparisons published" detail="Reviewed comparisons will appear here with their evidence and editorial notes separated." />)}
  </div>;
}

export function StoriesPage() {
  const [params, setParams] = useSearchParams();
  const search = params.get('search') ?? '';
  const category = params.get('category') ?? '';
  const language = params.get('language') ?? '';
  const [query, setQuery] = useState(search);
  const categories = useLoad<StoryCategory[]>('/stories/categories');
  const languages = useLoad<Language[]>('/languages');
  const stories = useLoad<Page<Story>>(`/stories?size=24${search ? `&search=${encodeURIComponent(search)}` : ''}${category ? `&category=${encodeURIComponent(category)}` : ''}${language ? `&language=${encodeURIComponent(language)}` : ''}`);
  useEffect(() => setQuery(search), [search]);
  const update = (key: string, value: string) => { const next = new URLSearchParams(params); if (value) next.set(key, value); else next.delete(key); setParams(next); };
  const pending = categories.loading || languages.loading || stories.loading;
  const error = categories.error || languages.error || stories.error;
  const retry = () => { categories.retry(); languages.retry(); stories.retry(); };
  return <div className="page culture-page"><div className="culture-page-heading"><p className="eyebrow">Traditional stories · Sources & voices</p><h1>Stories from the hills.</h1><p>Traditional, adapted, community-submitted, and fictional stories are identified clearly and carry attribution.</p></div>
    <div className="culture-story-filters"><label className="form-field"><span>Search stories</span><input value={query} onChange={(event) => setQuery(event.target.value)} onKeyDown={(event) => { if (event.key === 'Enter') update('search', query.trim()); }} placeholder="Search title or introduction" /></label><label className="form-field"><span>Story category</span><select value={category} onChange={(event) => update('category', event.target.value)}><option value="">All categories</option>{categories.value?.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select></label><label className="form-field"><span>Language</span><select value={language} onChange={(event) => update('language', event.target.value)}><option value="">All languages</option>{languages.value?.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select></label><button className="button button--secondary" type="button" onClick={() => update('search', query.trim())}>Search</button></div>
    <PageState loading={pending} error={error} retry={retry} />
    {!pending && !error && (stories.value?.items.length ? <div className="culture-card-grid culture-card-grid--stories">{stories.value.items.map((story) => <article className="culture-story-card" key={story.id}><Link to={`/stories/${story.slug}`}><Cover src={story.coverImageUrl} alt={story.coverAltText} /><div><span className="eyebrow">{story.categories.map((item) => item.name).join(' · ') || story.storyType.replaceAll('_', ' ')}</span><h2>{story.title}</h2><p>{story.introduction}</p><small>{story.attribution}</small></div></Link><LikeButton contentType="STORY" id={story.id} /></article>)}</div> : <StatePanel kind="empty" title="No stories match this filter" detail="Clear the filter or check back after more stories are published." />)}
  </div>;
}

export function StoryDetailPage() {
  const { storySlug = '' } = useParams();
  const story = useLoad<Story>(`/stories/${encodeURIComponent(storySlug)}`);
  const related = useLoad<Page<Story>>('/stories?size=50');
  if (story.loading) return <div className="page culture-page"><PageState loading error="" retry={story.retry} /></div>;
  if (story.error || !story.value) return <div className="page culture-page"><PageState loading={false} error={story.error || 'Story unavailable'} retry={story.retry} /></div>;
  const item = story.value;
  const relatedItems = related.value?.items.filter((candidate) => item.relatedStoryIds.includes(candidate.id)) ?? [];
  return <article className="page culture-page culture-article"><nav className="culture-breadcrumb" aria-label="Breadcrumb"><Link to="/">Home</Link><span>/</span><Link to="/stories">Stories</Link><span>/</span><span>{item.title}</span></nav><header className="culture-article__header"><span className="eyebrow">{item.categories.map((category) => category.name).join(' · ') || item.storyType.replaceAll('_', ' ')}</span><h1>{item.title}</h1><p>{item.introduction}</p><Status value={item.contentStatus} /><p className="culture-story-type">{item.storyType.replaceAll('_', ' ').toLowerCase()} · {item.attribution}</p><LikeButton contentType="STORY" id={item.id} /><WishlistToggle type="STORY" id={item.id} /></header><Cover src={item.coverImageUrl} alt={item.coverAltText} className="culture-article__cover" />
    {item.audioUrl && <section className="lesson-audio"><span className="eyebrow">Story audio</span><audio controls preload="metadata" src={apiUrl(item.audioUrl)}>Audio playback is not supported by this browser.</audio></section>}
    {item.originalLanguageContent && <section className="culture-translation"><span className="eyebrow">Original language{item.originalLanguageName ? ` · ${item.originalLanguageName}` : item.originalLanguageLabel ? ` · ${item.originalLanguageLabel}` : ''}</span><div>{item.originalLanguageContent}</div></section>}
    <div className="culture-article__body">{item.content.split(/\n{2,}/).filter(Boolean).map((paragraph, index) => <p key={index}>{paragraph}</p>)}</div>
    {item.hindiTranslation && <section className="culture-translation"><span className="eyebrow">Hindi translation</span><div>{item.hindiTranslation}</div></section>}{item.englishTranslation && <section className="culture-translation"><span className="eyebrow">English translation</span><div>{item.englishTranslation}</div></section>}
    {(item.sourceName || item.sourceUrl) && <aside className="culture-source"><span className="eyebrow">Source</span><p>{item.sourceName}{item.sourceName && item.sourceUrl ? ' · ' : ''}{item.sourceUrl && <a href={item.sourceUrl} target="_blank" rel="noreferrer">Open source ↗</a>}</p></aside>}
    {relatedItems.length > 0 && <section className="culture-section"><SectionTitle eyebrow="Story shelf" title="Related stories." /> <div className="culture-related-links">{relatedItems.map((candidate) => <Link key={candidate.id} to={`/stories/${candidate.slug}`}>{candidate.title} <span aria-hidden="true">→</span></Link>)}</div></section>}
    {related.error && <StatePanel kind="error" title="Related stories unavailable" detail={related.error} />}
  </article>;
}
