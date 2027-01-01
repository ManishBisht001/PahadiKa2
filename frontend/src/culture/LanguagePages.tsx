import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import StatePanel from '../components/ui/StatePanel';
import { fetchApiJson } from '../locations/api';
import { apiUrl } from '../auth/AuthContext';
import LikeButton from '../components/LikeButton';
import type { Language, LanguageCategory, Lesson, Page } from './types';

export function LanguageLandingPage() {
  const [languages, setLanguages] = useState<Language[]>([]);
  const [lessons, setLessons] = useState<Lesson[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    void fetchApiJson<Language[]>('/languages').then(async (items) => {
      const featured = await Promise.all(items.map((language) => fetchApiJson<Page<Lesson>>(`/languages/${language.slug}/lessons?featured=true&size=4`)));
      if (active) { setLanguages(items); setLessons(featured.flatMap((page) => page.items)); }
    }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Languages could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [reload]);
  const retry = () => setReload((n) => n + 1);
  return <div className="page language-page"><section className="language-hero"><div><p className="eyebrow">Boli Sikho · Language learning</p><h1>Learn through the voices of Uttarakhand.</h1><p>Choose a language to explore lessons and expressions entered by the PahadiKa editorial team and community contributors.</p><Link className="button button--primary language-hero__stories-link" to="/boli-sikho/stories">Listen to regional stories</Link></div><div className="language-hero__script" aria-hidden="true">बोलि<br /><span>बात · शब्द · अर्थ</span></div></section>
    {loading && <StatePanel kind="loading" title="Loading language library" detail="Finding published languages and lessons." />}{error && <div className="culture-state"><StatePanel kind="error" title="Language library unavailable" detail={error} /><button className="button button--secondary" onClick={retry}>Try again</button></div>}
    {!loading && !error && (languages.length ? <section className="culture-section"><div className="culture-section-heading"><div><p className="eyebrow">Choose a language</p><h2>Start with a boli.</h2><p>Language context and writing-system notes are managed by the content team.</p></div></div><div className="language-card-grid">{languages.map((language) => <Link className="language-card" key={language.id} to={`/boli-sikho/${language.slug}`}><span className="eyebrow">Regional language</span><h2>{language.name}</h2><p>{language.context || 'Lessons and context will be added as reviewed material becomes available.'}</p>{language.writingSystemNote && <small>{language.writingSystemNote}</small>}<span className="language-card__arrow" aria-hidden="true">→</span></Link>)}</div></section> : <StatePanel kind="empty" title="No languages are published yet" detail="Admins can add regional languages and lesson categories in the content workspace." />)}
    {!loading && !error && <section className="culture-section"><div className="culture-section-heading"><div><p className="eyebrow">Featured lessons</p><h2>Small steps into a language.</h2></div></div>{lessons.length ? <div className="lesson-card-grid">{lessons.map((lesson) => <article className="lesson-card" key={lesson.id}><Link to={`/boli-sikho/${lesson.languageSlug}/lessons/${lesson.slug}`}><span className="eyebrow">{lesson.languageName} · {lesson.categoryName}</span><h3>{lesson.title}</h3><p>{lesson.description}</p><span className="lesson-level">{lesson.difficulty.toLowerCase()}</span></Link><LikeButton contentType="LESSON" id={lesson.id} /></article>)}</div> : <StatePanel kind="empty" title="No featured lessons yet" detail="Published lessons will appear here when language material is ready." />}</section>}
  </div>;
}

export function LanguageDetailPage() {
  const { languageSlug = '' } = useParams();
  const [params, setParams] = useSearchParams();
  const selectedCategory = params.get('category') ?? '';
  const [language, setLanguage] = useState<Language | null>(null);
  const [categories, setCategories] = useState<LanguageCategory[]>([]);
  const [lessons, setLessons] = useState<Page<Lesson> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    const lessonUrl = `/languages/${languageSlug}/lessons?size=24${selectedCategory ? `&category=${encodeURIComponent(selectedCategory)}` : ''}`;
    void Promise.all([fetchApiJson<Language>(`/languages/${languageSlug}`), fetchApiJson<LanguageCategory[]>(`/languages/${languageSlug}/categories`), fetchApiJson<Page<Lesson>>(lessonUrl)])
      .then(([lang, cats, page]) => { if (active) { setLanguage(lang); setCategories(cats); setLessons(page); } })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Language content could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [languageSlug, selectedCategory, reload]);
  const retry = () => setReload((n) => n + 1);
  const chooseCategory = (value: string) => { const next = new URLSearchParams(params); if (value) next.set('category', value); else next.delete('category'); setParams(next); };
  return <div className="page language-page"><nav className="culture-breadcrumb" aria-label="Breadcrumb"><Link to="/">Home</Link><span>/</span><Link to="/boli-sikho">Boli Sikho</Link>{language && <><span>/</span><span>{language.name}</span></>}</nav>
    {loading && <StatePanel kind="loading" title="Opening language space" detail="Loading published categories and lessons." />}{error && <div className="culture-state"><StatePanel kind="error" title="Language content unavailable" detail={error} /><button className="button button--secondary" onClick={retry}>Try again</button></div>}
    {!loading && !error && language && <><header className="language-detail-heading"><span className="eyebrow">Regional language · {language.contentStatus.toLowerCase().replaceAll('_', ' ')}</span><h1>{language.name}</h1><p>{language.context || 'Language context is being prepared by the editorial team.'}</p>{language.writingSystemNote && <aside>{language.writingSystemNote}</aside>}</header>
      {categories.length > 0 && <nav className="culture-filter-row" aria-label="Lesson categories"><button className={!selectedCategory ? 'is-current' : ''} onClick={() => chooseCategory('')}>All lessons</button>{categories.map((category) => <button className={selectedCategory === category.slug ? 'is-current' : ''} key={category.id} onClick={() => chooseCategory(category.slug)}>{category.name}</button>)}</nav>}
      {lessons?.items.length ? <div className="lesson-card-grid">{lessons.items.map((lesson) => <article className="lesson-card" key={lesson.id}><Link to={`/boli-sikho/${languageSlug}/lessons/${lesson.slug}`}><span className="eyebrow">{lesson.categoryName}</span><h2>{lesson.title}</h2><p>{lesson.description}</p><span className="lesson-level">{lesson.difficulty.toLowerCase()}</span></Link><LikeButton contentType="LESSON" id={lesson.id} /></article>)}</div> : <StatePanel kind="empty" title="No lessons in this category yet" detail="Choose another lesson category or return after more material has been reviewed." />}
    </>}
  </div>;
}

export function LessonDetailPage() {
  const { languageSlug = '', lessonSlug = '' } = useParams();
  const [lesson, setLesson] = useState<Lesson | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [audioError, setAudioError] = useState(false);
  const [unavailableExamples, setUnavailableExamples] = useState<string[]>([]);
  const [reload, setReload] = useState(0);
  useEffect(() => {
    let active = true;
    setLoading(true); setError(''); setAudioError(false); setUnavailableExamples([]);
    void fetchApiJson<Lesson>(`/languages/${languageSlug}/lessons/${lessonSlug}`).then((value) => { if (active) setLesson(value); })
      .catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Lesson could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [languageSlug, lessonSlug, reload]);
  if (loading) return <div className="page language-page"><StatePanel kind="loading" title="Opening lesson" detail="Loading lesson content." /></div>;
  if (error || !lesson) return <div className="page language-page"><StatePanel kind="error" title="Lesson unavailable" detail={error || 'The lesson was not found.'} /><button className="button button--secondary" onClick={() => setReload((n) => n + 1)}>Try again</button></div>;
  return <article className="page language-page lesson-detail"><nav className="culture-breadcrumb" aria-label="Breadcrumb"><Link to="/">Home</Link><span>/</span><Link to="/boli-sikho">Boli Sikho</Link><span>/</span><Link to={`/boli-sikho/${languageSlug}`}>{lesson.languageName}</Link><span>/</span><span>{lesson.title}</span></nav><header><span className="eyebrow">{lesson.languageName} · {lesson.categoryName} · {lesson.difficulty.toLowerCase()}</span><h1>{lesson.title}</h1><p>{lesson.description}</p><span className={`culture-status culture-status--${lesson.contentStatus.toLowerCase().replaceAll('_', '-')}`}>{lesson.contentStatus === 'VERIFIED' ? 'Verified lesson' : lesson.contentStatus === 'COMMUNITY_REVIEWED' ? 'Community reviewed lesson' : 'Unverified lesson'}</span></header>
    <LikeButton contentType="LESSON" id={lesson.id} />
    <div className="lesson-phrase-grid">{lesson.nativeScript && <section><span className="eyebrow">Native script</span><p lang="und">{lesson.nativeScript}</p></section>}{lesson.romanTransliteration && <section><span className="eyebrow">Roman transliteration</span><p>{lesson.romanTransliteration}</p></section>}{lesson.hindiTranslation && <section><span className="eyebrow">Hindi</span><p lang="hi">{lesson.hindiTranslation}</p></section>}{lesson.englishTranslation && <section><span className="eyebrow">English</span><p>{lesson.englishTranslation}</p></section>}</div>
    {lesson.audioUrl && !audioError ? <section className="lesson-audio"><span className="eyebrow">Pronunciation audio</span><audio controls preload="metadata" src={apiUrl(lesson.audioUrl)} onError={() => setAudioError(true)}>Audio playback is not supported by this browser.</audio><p>Use the player to listen and follow along.</p></section> : !lesson.audioUrl && <p className="lesson-audio-fallback">Lesson level audio has not been added yet. Check the examples below for pronunciation recordings.</p>}{audioError && <p className="lesson-audio-fallback" role="status">Lesson audio could not be played. The lesson text remains available.</p>}
    {lesson.examples.length > 0 && <section className="lesson-examples"><h2>Examples</h2>{lesson.examples.map((example, index) => <div className="lesson-example" key={example.id || index}><div className="lesson-example__text">{example.nativeScript && <p lang="und">{example.nativeScript}</p>}{example.romanTransliteration && <p>{example.romanTransliteration}</p>}{example.hindiTranslation && <p lang="hi">{example.hindiTranslation}</p>}{example.englishTranslation && <p>{example.englishTranslation}</p>}</div>{example.audioUrl && !unavailableExamples.includes(example.id ?? String(index)) ? <audio className="lesson-example__audio" controls preload="none" src={apiUrl(example.audioUrl)} aria-label={`Pronunciation: ${example.nativeScript || example.romanTransliteration || `example ${index + 1}`}`} onError={() => setUnavailableExamples((current) => [...current, example.id ?? String(index)])}>Audio playback is not supported by this browser.</audio> : <small className="lesson-audio-fallback">Pronunciation audio is not available for this example.</small>}</div>)}</section>}
    {(lesson.sourceName || lesson.sourceUrl) && <aside className="culture-source"><span className="eyebrow">Lesson source</span><p>{lesson.sourceName}{lesson.sourceName && lesson.sourceUrl ? ' · ' : ''}{lesson.sourceUrl && <a href={lesson.sourceUrl} target="_blank" rel="noreferrer">Open source ↗</a>}</p></aside>}
  </article>;
}
