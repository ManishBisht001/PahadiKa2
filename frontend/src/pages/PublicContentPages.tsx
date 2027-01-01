import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router';
import { apiUrl, useAuth } from '../auth/AuthContext';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import WishlistToggle from '../components/WishlistToggle';
import LikeButton from '../components/LikeButton';

interface Festival { id: string; slug: string; name: string; region: string; districtName: string | null; festivalDate: string | null; dateNotes: string; description: string; coverMediaId: string | null }
interface NewsItem { id: string; slug: string; title: string; summary: string; content: string; sourceUrl: string | null; coverMediaId: string | null; pinned: boolean }
interface Category { id: string; name: string }
interface Option { id: string; text: string }
interface Question { id: string; categoryName: string; difficulty: string; question: string; options: Option[] }
interface SessionStart { sessionId: string | null; requestedQuestionCount: number; totalQuestions: number; message: string | null; questions: Question[] }
interface AnswerOption { text: string; correct: boolean; selected: boolean }
interface AnswerResult { questionId: string; question: string; selectedOption: string | null; correctOption: string; answered: boolean; correct: boolean; explanation: string; options: AnswerOption[] }
interface Attempt { attemptId: string; score: number; total: number; correct: number; incorrect: number; unanswered: number; percentage: number; performanceMessage: string; answers: AnswerResult[] }

async function readJson<T>(response: Response): Promise<T> {
  const value = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(value.message ?? 'The content could not be loaded.');
  return value as T;
}

function festivalDateLabel(value: string | null, notes: string) {
  return value ? new Intl.DateTimeFormat(undefined, { dateStyle: 'long', timeZone: 'UTC' }).format(new Date(`${value}T00:00:00Z`)) : notes || 'Date not listed';
}

export function PublicFestivalPage() {
  const { request } = useAuth();
  const [items, setItems] = useState<Festival[]>([]); const [error, setError] = useState(''); const [loading, setLoading] = useState(true);
  const [month, setMonth] = useState(() => new Date(new Date().getFullYear(), new Date().getMonth(), 1));
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  useEffect(() => { let active = true; void request('/festivals').then(readJson<Festival[]>).then((value) => { if (active) setItems(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Festivals could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request]);
  const datedItems = useMemo(() => items.filter((item) => item.festivalDate), [items]);
  const monthLabel = new Intl.DateTimeFormat(undefined, { month: 'long', year: 'numeric' }).format(month);
  const firstDay = new Date(month.getFullYear(), month.getMonth(), 1);
  const gridStart = new Date(firstDay.getFullYear(), firstDay.getMonth(), -firstDay.getDay());
  const calendarDays = Array.from({ length: 42 }, (_, index) => new Date(gridStart.getFullYear(), gridStart.getMonth(), gridStart.getDate() + index));
  const monthKey = `${month.getFullYear()}-${String(month.getMonth() + 1).padStart(2, '0')}`;
  const visibleEvents = selectedDate ? datedItems.filter((item) => item.festivalDate === selectedDate) : datedItems.filter((item) => item.festivalDate?.startsWith(monthKey));
  const undatedItems = items.filter((item) => !item.festivalDate);
  function dateKey(date: Date) { return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`; }
  return <main id="main-content" className="page public-content-page"><header className="public-content-hero"><p className="eyebrow">Lok Utsav · Festival calendar</p><h1>Festivals and traditions.</h1><p>Explore regional celebrations and see published dates on the calendar.</p></header>
    {error && <StatePanel kind="error" title="Festival list unavailable" detail={error} />}{loading ? <StatePanel kind="loading" title="Loading festivals" /> : items.length ? <>
      <section className="festival-calendar" aria-label="Festival calendar"><div className="festival-calendar__heading"><div><p className="eyebrow">Calendar</p><h2>{monthLabel}</h2></div><div className="festival-calendar__controls"><button type="button" aria-label="Previous month" onClick={() => { setMonth(new Date(month.getFullYear(), month.getMonth() - 1, 1)); setSelectedDate(null); }}>‹</button><button type="button" onClick={() => { const now = new Date(); setMonth(new Date(now.getFullYear(), now.getMonth(), 1)); setSelectedDate(null); }}>Today</button><button type="button" aria-label="Next month" onClick={() => { setMonth(new Date(month.getFullYear(), month.getMonth() + 1, 1)); setSelectedDate(null); }}>›</button></div></div>
        <div className="festival-calendar__grid" role="group" aria-label={monthLabel}><div className="festival-calendar__weekdays">{['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'].map((day) => <span key={day}>{day}</span>)}</div><div className="festival-calendar__days">{calendarDays.map((date) => { const key = dateKey(date); const count = datedItems.filter((item) => item.festivalDate === key).length; const inMonth = date.getMonth() === month.getMonth(); return <button className={`${inMonth ? '' : 'is-outside '}${count ? 'has-events ' : ''}${selectedDate === key ? 'is-selected' : ''}`} type="button" aria-label={`${date.toLocaleDateString()}${count ? `, ${count} festival${count === 1 ? '' : 's'}` : ''}`} aria-pressed={selectedDate === key} key={key} onClick={() => setSelectedDate((current) => current === key ? null : key)}><span>{date.getDate()}</span>{count > 0 && <i aria-hidden="true">{count}</i>}</button>; })}</div></div>
        <div className="festival-calendar__events"><h3>{selectedDate ? festivalDateLabel(selectedDate, '') : `Festivals in ${monthLabel}`}</h3>{visibleEvents.length ? visibleEvents.map((item) => <Link className="festival-calendar__event" key={item.id} to={`/lok-utsav/${item.slug}`}><span><strong>{item.name}</strong><small>{item.districtName || item.region || 'Uttarakhand'}</small></span><b aria-hidden="true">→</b></Link>) : <p>No published festivals for this date range.</p>}</div>
      </section>
      <section className="public-content-section"><div className="culture-section-heading"><div><p className="eyebrow">Published festivals</p><h2>Explore the celebrations.</h2></div><p>{items.length} festival{items.length === 1 ? '' : 's'} from the Admin Desk</p></div><div className="public-content-grid">{items.map((item) => <Card className="public-content-card public-content-card--compact" key={item.id}>{item.coverMediaId && <img src={apiUrl(`/media/${item.coverMediaId}`)} alt="" loading="lazy" />}<div><p className="eyebrow">{item.districtName || item.region || 'Uttarakhand'}</p><h2>{item.name}</h2><p className="public-content-card__date">{festivalDateLabel(item.festivalDate, item.dateNotes)}</p><p className="public-content-card__preview">{item.description}</p><Link className="public-content-card__link" to={`/lok-utsav/${item.slug}`}>Festival details <span aria-hidden="true">→</span></Link><LikeButton contentType="FESTIVAL" id={item.id} /></div></Card>)}</div></section>
      {undatedItems.length > 0 && <section className="festival-undated"><h2>Dates announced separately</h2><p>{undatedItems.map((item) => item.name).join(' · ')}</p></section>}
    </> : !error && <StatePanel kind="empty" title="No published festivals yet" detail="Festival information will appear here after it has been reviewed and published." />}</main>;
}

export function PublicFestivalDetailPage() {
  const { slug = '' } = useParams(); const { request } = useAuth();
  const [item, setItem] = useState<Festival | null>(null); const [error, setError] = useState(''); const [loading, setLoading] = useState(true);
  useEffect(() => { let active = true; void request(`/festivals/${encodeURIComponent(slug)}`).then(readJson<Festival>).then((value) => { if (active) setItem(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Festival details could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request, slug]);
  return <main id="main-content" className="page public-content-page">{loading ? <StatePanel kind="loading" title="Loading festival" /> : error || !item ? <StatePanel kind="error" title="Festival unavailable" detail={error || 'This festival could not be found.'} /> : <article className="public-detail"><Link className="public-detail__back" to="/lok-utsav">← All festivals</Link>{item.coverMediaId && <img className="public-detail__cover" src={apiUrl(`/media/${item.coverMediaId}`)} alt="" /> }<p className="eyebrow">{item.districtName || item.region || 'Uttarakhand'} · Lok Utsav</p><h1>{item.name}</h1><LikeButton contentType="FESTIVAL" id={item.id} /><WishlistToggle type="FESTIVAL" id={item.id} /><p className="public-detail__date">{festivalDateLabel(item.festivalDate, item.dateNotes)}</p>{item.dateNotes && item.festivalDate && <p className="public-detail__date-notes">{item.dateNotes}</p>}<div className="public-detail__body">{item.description}</div></article>}</main>;
}

export function PublicNewsPage() {
  const { request } = useAuth();
  const [items, setItems] = useState<NewsItem[]>([]); const [error, setError] = useState(''); const [loading, setLoading] = useState(true);
  useEffect(() => { let active = true; void request('/news').then(readJson<NewsItem[]>).then((value) => { if (active) setItems(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'News could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request]);
  return <main id="main-content" className="page public-content-page"><header className="public-content-hero"><p className="eyebrow">Pahadi Samachar · News and updates</p><h1>News from PahadiKa.</h1><p>Updates and announcements shared by the PahadiKa team.</p></header>{error && <StatePanel kind="error" title="News unavailable" detail={error} />}{loading ? <StatePanel kind="loading" title="Loading news" /> : items.length ? <div className="public-content-grid">{items.map((item) => <Card className={`public-content-card public-news-card ${item.pinned ? 'is-pinned' : ''}`} key={item.id}>{item.coverMediaId && <img src={apiUrl(`/media/${item.coverMediaId}`)} alt="" loading="lazy" />}<div>{item.pinned && <span className="public-news-card__pin">Pinned update</span>}<h2>{item.title}</h2>{item.summary && <p className="public-content-card__summary">{item.summary}</p>}<p className="public-content-card__preview">{item.content}</p><Link className="public-content-card__link" to={`/pahadi-samachar/${item.slug}`}>Read full update <span aria-hidden="true">→</span></Link><LikeButton contentType="NEWS" id={item.id} /></div></Card>)}</div> : !error && <StatePanel kind="empty" title="No published news yet" detail="Published updates will appear here." />}</main>;
}

export function PublicNewsDetailPage() {
  const { slug = '' } = useParams(); const { request } = useAuth();
  const [item, setItem] = useState<NewsItem | null>(null); const [error, setError] = useState(''); const [loading, setLoading] = useState(true);
  useEffect(() => { let active = true; void request(`/news/${encodeURIComponent(slug)}`).then(readJson<NewsItem>).then((value) => { if (active) setItem(value); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'News details could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request, slug]);
  return <main id="main-content" className="page public-content-page">{loading ? <StatePanel kind="loading" title="Loading update" /> : error || !item ? <StatePanel kind="error" title="News update unavailable" detail={error || 'This update could not be found.'} /> : <article className="public-detail"> <Link className="public-detail__back" to="/pahadi-samachar">← All news</Link>{item.coverMediaId && <img className="public-detail__cover" src={apiUrl(`/media/${item.coverMediaId}`)} alt="" />}<p className="eyebrow">Pahadi Samachar{item.pinned ? ' · Pinned update' : ''}</p><h1>{item.title}</h1><LikeButton contentType="NEWS" id={item.id} />{item.summary && <p className="public-detail__summary">{item.summary}</p>}<div className="public-detail__body">{item.content}</div>{item.sourceUrl && <a className="public-detail__source" href={item.sourceUrl} target="_blank" rel="noreferrer">Read the source ↗</a>}</article>}</main>;
}

export function PublicQuizPage() {
  const { request } = useAuth();
  const [categories, setCategories] = useState<Category[]>([]); const [categoryId, setCategoryId] = useState(''); const [difficulty, setDifficulty] = useState('MIX');
  const [session, setSession] = useState<SessionStart | null>(null); const [answers, setAnswers] = useState<Record<string, string>>({}); const [result, setResult] = useState<Attempt | null>(null); const [showReview, setShowReview] = useState(false);
  const [error, setError] = useState(''); const [loading, setLoading] = useState(true); const [busy, setBusy] = useState(false);
  useEffect(() => { let active = true; void request('/quizzes/categories').then(readJson<Category[]>).then((rows) => { if (active) setCategories(rows); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Quiz categories could not be loaded.'); }).finally(() => { if (active) setLoading(false); }); return () => { active = false; }; }, [request]);
  async function startQuiz(nextDifficulty = difficulty, nextCategory = categoryId) {
    setBusy(true); setError(''); setResult(null); setShowReview(false); setAnswers({});
    try { const response = await request('/quizzes/sessions', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ difficulty: nextDifficulty, categoryId: nextCategory || null }) }); setSession(await readJson<SessionStart>(response)); }
    catch (reason) { setSession(null); setError(reason instanceof Error ? reason.message : 'A quiz could not be started.'); }
    finally { setBusy(false); }
  }
  async function submit(event: FormEvent) {
    event.preventDefault(); if (!session?.sessionId) return; setBusy(true); setError('');
    try { const response = await request('/quizzes/attempts', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ sessionId: session.sessionId, answers: Object.entries(answers).map(([questionId, optionId]) => ({ questionId, optionId })) }) }); setResult(await readJson<Attempt>(response)); setShowReview(false); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'The quiz could not be submitted.'); }
    finally { setBusy(false); }
  }
  const answeredCount = Object.keys(answers).length;
  return <main id="main-content" className="page public-content-page public-quiz-page"><header className="public-content-hero"><p className="eyebrow">Gyan Pariksha · Quiz</p><h1>Learn about Uttarakhand.</h1><p>Each round picks up to ten questions from the published quiz bank. Correct answers are shown after you submit.</p></header>
    {error && <StatePanel kind="error" title="Quiz unavailable" detail={error} />}{loading ? <StatePanel kind="loading" title="Loading quiz options" /> : <>
      {!session && !result && <section className="quiz-setup"><label><span>Difficulty</span><select value={difficulty} onChange={(event) => setDifficulty(event.target.value)}><option value="MIX">Mixed</option><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option></select></label><label><span>Category</span><select value={categoryId} onChange={(event) => setCategoryId(event.target.value)}><option value="">All categories</option>{categories.map((category) => <option value={category.id} key={category.id}>{category.name}</option>)}</select></label><button className="button button--primary" type="button" disabled={busy} onClick={() => void startQuiz()}>{busy ? 'Preparing questions…' : 'Start quiz'}</button></section>}
      {session && !result && !session.questions.length && <section className="quiz-empty"><h2>No questions match these filters yet.</h2><p>{session.message || 'Try another difficulty or category.'}</p><button className="button button--secondary" type="button" onClick={() => setSession(null)}>Change filters</button></section>}
      {session && !result && session.questions.length > 0 && <form className="public-quiz-form" onSubmit={(event) => void submit(event)}><div className="public-quiz-form__heading"><div><p className="eyebrow">Your round</p><h2>{session.totalQuestions} question{session.totalQuestions === 1 ? '' : 's'}</h2></div><button className="button button--secondary" type="button" disabled={busy} onClick={() => { setSession(null); setAnswers({}); }}>Change filters</button></div>{session.message && <p className="quiz-round-message">{session.message}</p>}<p className="quiz-answer-progress">{answeredCount} of {session.totalQuestions} answered</p>{session.questions.map((item, index) => <fieldset className="public-quiz-question" key={item.id}><legend>{index + 1}. {item.question}</legend><small>{item.categoryName} · {item.difficulty.toLowerCase()}</small>{item.options.map((option) => <label key={option.id}><input type="radio" name={item.id} checked={answers[item.id] === option.id} onChange={() => setAnswers((current) => ({ ...current, [item.id]: option.id }))} />{option.text}</label>)}</fieldset>)}<button className="button button--primary" disabled={busy || answeredCount === 0}>{busy ? 'Saving your result…' : 'Submit answers'}</button></form>}
      {result && <section className="quiz-result"><div className="quiz-result__board"><p className="eyebrow">Quiz result</p><h2>{result.score} <span>of {result.total}</span></h2><p className="quiz-result__percentage">{result.percentage}%</p><p>{result.performanceMessage}</p><dl><div><dt>Correct</dt><dd>{result.correct}</dd></div><div><dt>Incorrect</dt><dd>{result.incorrect}</dd></div><div><dt>Unanswered</dt><dd>{result.unanswered}</dd></div></dl></div><div className="quiz-result__actions"><button className="button button--primary" type="button" onClick={() => setShowReview((value) => !value)}>{showReview ? 'Hide result details' : 'View result'}</button><button className="button button--secondary" type="button" disabled={busy} onClick={() => void startQuiz()}>Retake quiz</button></div>{showReview && <div className="quiz-result__answers">{result.answers.map((answer, index) => <article key={answer.questionId}><p className="eyebrow">Question {index + 1} · {answer.correct ? 'Correct' : answer.answered ? 'Incorrect' : 'Unanswered'}</p><h3>{answer.question}</h3><div className="quiz-result__options">{answer.options.map((option, optionIndex) => <p className={`${option.correct ? 'is-correct' : ''} ${option.selected && !option.correct ? 'is-incorrect' : ''}`} key={`${answer.questionId}-${optionIndex}`}>{option.selected ? 'Your answer · ' : ''}{option.text}{option.correct ? ' · Correct answer' : ''}</p>)}</div>{answer.explanation && <small>{answer.explanation}</small>}</article>)}</div>}</section>}
    </>}</main>;
}

export function ComingSoonPage({ title }: { title: string }) { return <main id="main-content" className="page public-content-page"><header className="public-content-hero"><p className="eyebrow">PahadiKa</p><h1>{title}</h1><p>Published content will appear here as it is added to the Admin Desk.</p></header><Link className="button button--secondary" to="/">Back to PahadiKa</Link></main>; }
