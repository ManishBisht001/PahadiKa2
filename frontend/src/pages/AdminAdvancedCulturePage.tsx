import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { useAuth } from '../auth/AuthContext';
import StatePanel from '../components/ui/StatePanel';
import type { CultureCategory, Language, LanguageCategory, StoryCategory } from '../culture/types';

type Tab = 'topics' | 'culture-categories' | 'comparisons' | 'languages' | 'lesson-categories' | 'lessons' | 'stories' | 'story-categories';
type Kind = 'text' | 'textarea' | 'number' | 'boolean' | 'select' | 'multi' | 'json' | 'image' | 'audio';
interface Field { key: string; label: string; kind?: Kind; hint?: string; options?: { value: string; label: string }[] }
type Draft = Record<string, string | boolean>;
type RecordItem = Record<string, unknown> & { id: string };

const statusOptions = [{ value: 'UNVERIFIED', label: 'Unverified' }, { value: 'NEEDS_REVIEW', label: 'Needs review' }, { value: 'VERIFIED', label: 'Verified' }, { value: 'COMMUNITY_REVIEWED', label: 'Community reviewed' }];
const publicationOptions = [{ value: 'DRAFT', label: 'Draft' }, { value: 'PUBLISHED', label: 'Published' }];

const tabs: { id: Tab; label: string; endpoint: string; fields: Field[]; blank: Draft }[] = [
  { id: 'topics', label: 'Culture topics', endpoint: '/admin/culture/topics?page=0&size=50', fields: [
    { key: 'categoryId', label: 'Culture category', kind: 'select' }, { key: 'slug', label: 'URL slug', hint: 'Lowercase words joined with hyphens.' }, { key: 'title', label: 'Title' }, { key: 'introduction', label: 'Introduction', kind: 'textarea' }, { key: 'body', label: 'Topic content', kind: 'textarea' }, { key: 'coverMediaId', label: 'Cover image', kind: 'image' }, { key: 'coverAltText', label: 'Image description' }, { key: 'sourceName', label: 'Source name' }, { key: 'sourceUrl', label: 'Source URL' }, { key: 'contentStatus', label: 'Review status', kind: 'select', options: statusOptions }, { key: 'publicationState', label: 'Publication', kind: 'select', options: publicationOptions }, { key: 'featured', label: 'Featured', kind: 'boolean' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' }, { key: 'relatedTopicIds', label: 'Related topic IDs', kind: 'multi', hint: 'Use Ctrl or Command to select more than one.' },
  ], blank: { categoryId: '', slug: '', title: '', introduction: '', body: '', coverMediaId: '', coverAltText: '', sourceName: '', sourceUrl: '', contentStatus: 'UNVERIFIED', publicationState: 'DRAFT', featured: false, displayOrder: '0', active: true, relatedTopicIds: '' } },
  { id: 'culture-categories', label: 'Culture categories', endpoint: '/admin/culture/categories', fields: [ { key: 'slug', label: 'URL slug' }, { key: 'name', label: 'Name' }, { key: 'description', label: 'Description', kind: 'textarea' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { slug: '', name: '', description: '', displayOrder: '0', active: true } },
  { id: 'comparisons', label: 'Then vs Now', endpoint: '/admin/culture/comparisons?page=0&size=50', fields: [ { key: 'categoryId', label: 'Culture category (optional)', kind: 'select' }, { key: 'slug', label: 'URL slug' }, { key: 'title', label: 'Title' }, { key: 'historicalLabel', label: 'Historical side label' }, { key: 'historicalDescription', label: 'Historical description', kind: 'textarea' }, { key: 'historicalMediaId', label: 'Historical image', kind: 'image' }, { key: 'presentLabel', label: 'Present-day side label' }, { key: 'presentDescription', label: 'Present-day description', kind: 'textarea' }, { key: 'presentMediaId', label: 'Present-day image', kind: 'image' }, { key: 'evidenceNote', label: 'Documented historical evidence', kind: 'textarea', hint: 'Describe the source-backed information.' }, { key: 'editorialNote', label: 'Editorial interpretation', kind: 'textarea', hint: 'Keep interpretation separate from documented history.' }, { key: 'sourceName', label: 'Source name' }, { key: 'sourceUrl', label: 'Source URL' }, { key: 'contentStatus', label: 'Review status', kind: 'select', options: statusOptions }, { key: 'publicationState', label: 'Publication', kind: 'select', options: publicationOptions }, { key: 'featured', label: 'Featured', kind: 'boolean' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { categoryId: '', slug: '', title: '', historicalLabel: 'Then', historicalDescription: '', historicalMediaId: '', presentLabel: 'Now', presentDescription: '', presentMediaId: '', evidenceNote: '', editorialNote: '', sourceName: '', sourceUrl: '', contentStatus: 'UNVERIFIED', publicationState: 'DRAFT', featured: false, displayOrder: '0', active: true } },
  { id: 'languages', label: 'Languages', endpoint: '/admin/languages', fields: [ { key: 'slug', label: 'URL slug' }, { key: 'name', label: 'Language name' }, { key: 'context', label: 'Context and geography', kind: 'textarea' }, { key: 'writingSystemNote', label: 'Writing-system note', kind: 'textarea', hint: 'Explain any local conventions; leave blank if unknown.' }, { key: 'sourceName', label: 'Source name' }, { key: 'sourceUrl', label: 'Source URL' }, { key: 'contentStatus', label: 'Review status', kind: 'select', options: statusOptions }, { key: 'publicationState', label: 'Publication', kind: 'select', options: publicationOptions }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { slug: '', name: '', context: '', writingSystemNote: '', sourceName: '', sourceUrl: '', contentStatus: 'UNVERIFIED', publicationState: 'PUBLISHED', displayOrder: '0', active: true } },
  { id: 'lesson-categories', label: 'Lesson categories', endpoint: '/admin/language-categories', fields: [ { key: 'languageId', label: 'Language', kind: 'select' }, { key: 'slug', label: 'URL slug' }, { key: 'name', label: 'Name' }, { key: 'description', label: 'Description', kind: 'textarea' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'publicationState', label: 'Publication', kind: 'select', options: publicationOptions }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { languageId: '', slug: '', name: '', description: '', displayOrder: '0', publicationState: 'PUBLISHED', active: true } },
  { id: 'lessons', label: 'Language lessons', endpoint: '/admin/language-lessons?page=0&size=50', fields: [ { key: 'categoryId', label: 'Category', kind: 'select' }, { key: 'sentence', label: 'Sentence', kind: 'textarea' }, { key: 'hindiMeaning', label: 'Hindi meaning', kind: 'textarea' }, { key: 'englishMeaning', label: 'English meaning (optional)', kind: 'textarea' } ], blank: { categoryId: '', sentence: '', hindiMeaning: '', englishMeaning: '' } },
  { id: 'stories', label: 'Stories', endpoint: '/admin/stories?page=0&size=50', fields: [ { key: 'slug', label: 'URL slug' }, { key: 'title', label: 'Story title' }, { key: 'introduction', label: 'Introduction', kind: 'textarea' }, { key: 'content', label: 'Full story', kind: 'textarea' }, { key: 'storyType', label: 'Story type', kind: 'select', options: [{ value: 'DOCUMENTED_TRADITION', label: 'Documented traditional story' }, { value: 'COMMUNITY_SUBMITTED', label: 'Community-submitted story' }, { value: 'ADAPTED', label: 'Adapted story' }, { value: 'FICTIONAL', label: 'Fictional story' }] }, { key: 'originalLanguageId', label: 'Original language', kind: 'select' }, { key: 'originalLanguageLabel', label: 'Original language label (if not listed)' }, { key: 'originalLanguageContent', label: 'Original language content', kind: 'textarea' }, { key: 'hindiTranslation', label: 'Hindi translation', kind: 'textarea' }, { key: 'englishTranslation', label: 'English translation', kind: 'textarea' }, { key: 'attribution', label: 'Author or source attribution', kind: 'textarea' }, { key: 'sourceName', label: 'Source name' }, { key: 'sourceUrl', label: 'Source URL' }, { key: 'coverMediaId', label: 'Cover image', kind: 'image' }, { key: 'audioMediaId', label: 'Story audio', kind: 'audio' }, { key: 'coverAltText', label: 'Image description' }, { key: 'contentStatus', label: 'Review status', kind: 'select', options: statusOptions }, { key: 'publicationState', label: 'Publication', kind: 'select', options: publicationOptions }, { key: 'categoryIds', label: 'Story categories', kind: 'multi' }, { key: 'relatedStoryIds', label: 'Related story IDs', kind: 'multi' }, { key: 'featured', label: 'Featured', kind: 'boolean' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { slug: '', title: '', introduction: '', content: '', storyType: 'COMMUNITY_SUBMITTED', originalLanguageId: '', originalLanguageLabel: '', originalLanguageContent: '', hindiTranslation: '', englishTranslation: '', attribution: '', sourceName: '', sourceUrl: '', coverMediaId: '', audioMediaId: '', coverAltText: '', contentStatus: 'UNVERIFIED', publicationState: 'DRAFT', categoryIds: '', relatedStoryIds: '', featured: false, displayOrder: '0', active: true } },
  { id: 'story-categories', label: 'Story categories', endpoint: '/admin/story-categories', fields: [ { key: 'slug', label: 'URL slug' }, { key: 'name', label: 'Category name' }, { key: 'description', label: 'Description', kind: 'textarea' }, { key: 'displayOrder', label: 'Display order', kind: 'number' }, { key: 'active', label: 'Active', kind: 'boolean' } ], blank: { slug: '', name: '', description: '', displayOrder: '0', active: true } },
];

export default function AdminCulturePage() {
  const { request } = useAuth();
  const [tab, setTab] = useState<Tab>('topics');
  const [items, setItems] = useState<RecordItem[]>([]);
  const [draft, setDraft] = useState<Draft>(tabs[0].blank);
  const [editing, setEditing] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reload, setReload] = useState(0);
  const [languages, setLanguages] = useState<Language[]>([]);
  const [cultureCategories, setCultureCategories] = useState<CultureCategory[]>([]);
  const [languageCategories, setLanguageCategories] = useState<LanguageCategory[]>([]);
  const [storyCategories, setStoryCategories] = useState<StoryCategory[]>([]);
  const config = tabs.find((item) => item.id === tab)!;
  const hasPublication = tab === 'lessons' || config.fields.some((field) => field.key === 'publicationState');
  const requestUrl = config.endpoint.includes('page=0')
    ? `${config.endpoint.replace('page=0', `page=${page}`)}${search.trim() ? `&search=${encodeURIComponent(search.trim())}` : ''}`
    : config.endpoint;

  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    void (async () => {
      const [raw, lang, culture, lessonCats, stories] = await Promise.all([
        request(requestUrl), request('/admin/languages'), request('/admin/culture/categories'), request('/admin/language-categories'), request('/admin/story-categories'),
      ]);
      const [records, languageRows, cultureRows, lessonRows, storyRows] = await Promise.all([
        readPayload(raw), readPayload(lang), readPayload(culture), readPayload(lessonCats), readPayload(stories),
      ]);
      if (!active) return;
      setItems(Array.isArray(records) ? records as RecordItem[] : (records as { items?: RecordItem[] }).items ?? []);
      setTotalPages(Array.isArray(records) ? 1 : Math.max(1, (records as { totalPages?: number }).totalPages ?? 1));
      setLanguages(Array.isArray(languageRows) ? languageRows as Language[] : []);
      setCultureCategories(Array.isArray(cultureRows) ? cultureRows as CultureCategory[] : []);
      setLanguageCategories(Array.isArray(lessonRows) ? lessonRows as LanguageCategory[] : []);
      setStoryCategories(Array.isArray(storyRows) ? storyRows as StoryCategory[] : []);
    })().catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Content could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [request, requestUrl, reload]);

  const fields = useMemo(() => config.fields.map((field) => {
    if (field.key === 'categoryId' && (tab === 'topics' || tab === 'comparisons')) return { ...field, options: [{ value: '', label: 'Choose category' }, ...cultureCategories.map((row) => ({ value: row.id, label: row.name }))] };
    if (field.key === 'languageId' || field.key === 'originalLanguageId') return { ...field, options: [{ value: '', label: 'Choose language' }, ...languages.map((row) => ({ value: row.id, label: row.name }))] };
    if (tab === 'lessons' && field.key === 'categoryId') return { ...field, options: [{ value: '', label: 'Choose category' }, ...languageCategories.map((row) => ({ value: row.id, label: `${row.languageSlug} · ${row.name}` }))] };
    if (field.key === 'categoryIds') return { ...field, options: storyCategories.map((row) => ({ value: row.id, label: row.name })) };
    if (field.key === 'relatedTopicIds') return { ...field, options: items.map((row) => ({ value: row.id, label: String(row.title ?? row.slug) })) };
    if (field.key === 'relatedStoryIds') return { ...field, options: items.map((row) => ({ value: row.id, label: String(row.title ?? row.slug) })) };
    return field;
  }), [config.fields, cultureCategories, languages, languageCategories, storyCategories, items, tab]);

  const visibleItems = config.endpoint.includes('page=0') ? items : items.filter((item) => String(item.title ?? item.name ?? item.slug).toLowerCase().includes(search.toLowerCase()));
  function beginNew() { setEditing(null); setDraft(config.blank); setNotice(''); setError(''); }
  function beginEdit(item: RecordItem) {
    const next: Draft = { ...config.blank };
    for (const field of config.fields) {
      const value = field.key === 'categoryIds' && tab === 'stories'
        ? (item.categories as { id: string }[] | undefined)?.map((category) => category.id) ?? []
        : field.key === 'sentence' && tab === 'lessons' ? item.nativeScript
        : field.key === 'hindiMeaning' && tab === 'lessons' ? item.hindiTranslation
        : field.key === 'englishMeaning' && tab === 'lessons' ? item.englishTranslation
        : item[field.key];
      if (field.kind === 'multi') next[field.key] = Array.isArray(value) ? value.map((entry) => typeof entry === 'object' && entry !== null && 'id' in entry ? String((entry as { id: string }).id) : String(entry)).join(',') : '';
      else if (field.kind === 'json') next[field.key] = JSON.stringify(Array.isArray(value) ? value.map((example) => {
        const record = example as Record<string, unknown>;
        return { nativeScript: record.nativeScript ?? null, romanTransliteration: record.romanTransliteration ?? null, hindiTranslation: record.hindiTranslation ?? null, englishTranslation: record.englishTranslation ?? null };
      }) : [], null, 2);
      else if (field.kind === 'boolean') next[field.key] = Boolean(value);
      else next[field.key] = value == null ? '' : String(value);
    }
    setDraft(next); setEditing(item.id); setError(''); setNotice('');
  }
  function change(key: string, value: string | boolean) { setDraft((current) => ({ ...current, [key]: value })); }
  async function responseJson(response: Response) {
    const body = await response.json().catch(() => ({})) as { message?: string; title?: string };
    if (!response.ok) throw new Error(body.message ?? body.title ?? `Request failed (${response.status}).`);
    return body;
  }
  async function save(event?: FormEvent, forceState?: string) {
    event?.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const payload: Record<string, unknown> = tab === 'lessons' ? {
        categoryId: draft.categoryId,
        sentence: String(draft.sentence ?? '').trim(),
        hindiMeaning: String(draft.hindiMeaning ?? '').trim(),
        englishMeaning: String(draft.englishMeaning ?? '').trim() || null,
        publicationState: forceState ?? (editing ? String(items.find((item) => item.id === editing)?.publicationState ?? 'DRAFT') : 'DRAFT'),
      } : {};
      if (tab !== 'lessons') for (const field of config.fields) {
        const value = field.key === 'publicationState' && forceState ? forceState : draft[field.key];
        if (field.kind === 'number') payload[field.key] = Number(value || 0);
        else if (field.kind === 'boolean') payload[field.key] = Boolean(value);
        else if (field.kind === 'multi') payload[field.key] = String(value || '').split(',').map((entry) => entry.trim()).filter(Boolean);
        else if (field.kind === 'json') payload[field.key] = JSON.parse(String(value || '[]'));
        else payload[field.key] = value === '' ? null : value;
      }
      const response = await request(editing ? `${collectionPath()}/${editing}` : collectionPath(), { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      await responseJson(response);
      setNotice(forceState === 'PUBLISHED' ? 'Content published.' : forceState === 'DRAFT' ? 'Content returned to draft.' : editing ? 'Content saved.' : 'Content created.');
      setEditing(null); setDraft(config.blank); setReload((n) => n + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Content could not be saved.'); }
    finally { setBusy(false); }
  }
  function collectionPath() {
    return ({ topics: '/admin/culture/topics', 'culture-categories': '/admin/culture/categories', comparisons: '/admin/culture/comparisons', languages: '/admin/languages', 'lesson-categories': '/admin/language-categories', lessons: '/admin/language-lessons', stories: '/admin/stories', 'story-categories': '/admin/story-categories' } satisfies Record<Tab, string>)[tab];
  }
  async function deactivate(item: RecordItem) {
    if (!window.confirm(`Deactivate “${String(item.title ?? item.name ?? item.slug)}”? Published content will be hidden.`)) return;
    beginEdit(item); setBusy(true); setError(''); setNotice('');
    try {
      const response = await request(`${collectionPath()}/${item.id}`, { method: 'DELETE' });
      if (!response.ok && response.status !== 204) await responseJson(response);
      setEditing(null); setDraft(config.blank); setNotice('Content deactivated.'); setReload((n) => n + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Content could not be deactivated.'); }
    finally { setBusy(false); }
  }
  async function upload(fieldKey: string, file?: File, kind: 'image' | 'audio' = 'image') {
    if (!file) return;
    setBusy(true); setError(''); setNotice('');
    try {
      const body = new FormData(); body.set('file', file);
      const endpoint = kind === 'audio' ? '/media/audio' : '/media/photos';
      const response = await request(endpoint, { method: 'POST', body });
      const result = await responseJson(response) as { id: string };
      change(fieldKey, result.id); setNotice(`Uploaded and associated media ${result.id}. It becomes public when this record is published.`);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Media could not be uploaded.'); }
    finally { setBusy(false); }
  }

  return <div className="admin-page culture-admin"><p className="eyebrow">Admin desk · Culture and learning</p><h1>Culture, language &amp; stories.</h1><p className="admin-page__intro">Create and review database-backed content. Drafts remain private; publishing makes associated media public with the content.</p>
    <nav className="culture-admin__tabs" aria-label="Content type">{tabs.map((item) => <button key={item.id} className={item.id === tab ? 'is-active' : ''} onClick={() => { setTab(item.id); setPage(0); setEditing(null); setDraft(item.blank); setError(''); setNotice(''); }}>{item.label}</button>)}</nav>
    {error && <StatePanel kind="error" title="Content action failed" detail={error} />}{notice && <p className="culture-admin__notice" role="status">{notice}</p>}
    <div className="culture-admin__workspace"><section className="culture-admin__list"><div className="culture-admin__list-heading"><h2>{config.label}</h2><button className="button button--primary" onClick={beginNew}>New</button></div><label className="form-field"><span>Search this list</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Title, name, or slug" /></label>
      {loading ? <StatePanel kind="loading" title="Loading content" detail="Reading records from the PahadiKa API." /> : error && items.length === 0 ? null : visibleItems.length ? <ul className="culture-admin__records">{visibleItems.map((item) => <li key={item.id} className={editing === item.id ? 'is-selected' : ''}><button className="culture-admin__record" onClick={() => beginEdit(item)}><span><strong>{String(item.title ?? item.name ?? item.slug)}</strong><small>{String(item.slug)} · {String(item.publicationState ?? (item.active ? 'active' : 'inactive'))}</small></span><i>{item.publicationState === 'PUBLISHED' ? 'Published' : 'Edit'}</i></button></li>)}</ul> : <StatePanel kind="empty" title="No records in this view" detail="Create a record or adjust the search." />}
      {config.endpoint.includes('page=0') && totalPages > 1 && <div className="culture-admin__pagination"><button className="button button--secondary" disabled={page === 0 || loading} onClick={() => setPage((value) => value - 1)}>Previous</button><span>Page {page + 1} of {totalPages}</span><button className="button button--secondary" disabled={page + 1 >= totalPages || loading} onClick={() => setPage((value) => value + 1)}>Next</button></div>}
    </section>
    <section className="culture-admin__editor"><div className="culture-admin__list-heading"><div><p className="eyebrow">{editing ? 'Edit existing content' : 'New content'}</p><h2>{String(draft.title || draft.name || 'Content editor')}</h2></div>{editing && <button className="button button--quiet" type="button" disabled={busy} onClick={() => void deactivate(items.find((item) => item.id === editing)!)}>Deactivate</button>}</div>
      <form className="culture-admin__form" onSubmit={(event) => void save(event)}>{fields.map((field) => {
        const value = draft[field.key] ?? '';
        if (field.kind === 'boolean') return <label className="culture-admin__check" key={field.key}><input type="checkbox" checked={Boolean(value)} onChange={(event) => change(field.key, event.target.checked)} /><span>{field.label}</span></label>;
        if (field.kind === 'select') { const required = field.key === 'languageId' || (field.key === 'categoryId' && (tab === 'topics' || tab === 'lessons')) || (field.key !== 'originalLanguageId' && field.key !== 'categoryId'); return <label className="form-field" key={field.key}><span>{field.label}</span><select required={required} value={String(value)} onChange={(event) => change(field.key, event.target.value)}>{(field.options ?? []).map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}</select>{field.hint && <small>{field.hint}</small>}</label>; }
        if (field.kind === 'multi') return <label className="form-field" key={field.key}><span>{field.label}</span><select multiple size={Math.min(5, Math.max(3, field.options?.length ?? 4))} value={String(value).split(',').filter(Boolean)} onChange={(event) => change(field.key, Array.from(event.currentTarget.selectedOptions).map((option) => option.value).join(','))}>{(field.options ?? []).map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}</select>{field.hint && <small>{field.hint}</small>}</label>;
        if (field.kind === 'image' || field.kind === 'audio') return <label className="form-field" key={field.key}><span>{field.label}</span><div className="culture-admin__media"><input value={String(value)} onChange={(event) => change(field.key, event.target.value)} placeholder="Media ID or upload below" /><input type="file" accept={field.kind === 'audio' ? 'audio/mpeg,audio/mp4,audio/ogg,audio/wav,audio/webm,.mp3,.m4a,.ogg,.wav,.webm' : 'image/jpeg,image/png,.jpg,.jpeg,.png'} onChange={(event) => void upload(field.key, event.target.files?.[0], field.kind as 'image' | 'audio')} aria-label={`Upload ${field.kind}`} /></div><small>{field.kind === 'audio' ? 'MP3, M4A, OGG, WAV, or WebM · 25 MB maximum' : 'JPEG or PNG · 5 MB maximum'}</small></label>;
        if (field.kind === 'textarea' || field.kind === 'json') return <label className={`form-field ${field.kind === 'json' ? 'culture-admin__json' : ''}`} key={field.key}><span>{field.label}</span><textarea rows={field.kind === 'json' ? 6 : 4} value={String(value)} onChange={(event) => change(field.key, event.target.value)} required={field.key === 'body' || field.key === 'content' || field.key === 'sentence' || field.key === 'hindiMeaning'} />{field.hint && <small>{field.hint}</small>}</label>;
        return <label className="form-field" key={field.key}><span>{field.label}</span><input type={field.kind === 'number' ? 'number' : 'text'} min={field.kind === 'number' ? '0' : undefined} value={String(value)} onChange={(event) => change(field.key, event.target.value)} required={['slug', 'name', 'title'].includes(field.key)} />{field.hint && <small>{field.hint}</small>}</label>;
      })}
        <div className="culture-admin__actions">{hasPublication && <button className="button button--secondary" type="button" disabled={busy} onClick={() => void save(undefined, 'DRAFT')}>Save as draft</button>}<button className="button button--primary" type="submit" disabled={busy}>{busy ? 'Saving…' : editing ? 'Save changes' : 'Create content'}</button>{hasPublication && <button className="button button--secondary" type="button" disabled={busy} onClick={() => void save(undefined, 'PUBLISHED')}>Publish</button>}</div>
      </form>
      <aside className="culture-admin__preview"><span className="eyebrow">Preview before publishing</span><h3>{String(draft.title || draft.name || draft.sentence || 'Untitled')}</h3><p>{String(draft.introduction || draft.description || draft.context || draft.body || draft.content || draft.sentence || draft.nativeScript || draft.historicalDescription || '')}</p><small>{String(draft.publicationState || (editing ? items.find((item) => item.id === editing)?.publicationState : 'DRAFT') || 'DRAFT')} · {String(draft.contentStatus || 'UNVERIFIED')}</small></aside>
    </section></div>
  </div>;
}

async function readPayload(response: Response) {
  const value = await response.json().catch(() => ({})) as { message?: string; items?: unknown[] };
  if (!response.ok) throw new Error(value.message ?? `Content request failed (${response.status}).`);
  return value;
}
