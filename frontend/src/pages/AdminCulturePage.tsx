import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import StatePanel from '../components/ui/StatePanel';
import type { Language, LanguageCategory } from '../culture/types';

type Section = 'lessons' | 'stories' | 'topics';
type Row = Record<string, unknown> & { id: string };
type ExampleDraft = { nativeScript: string; romanTransliteration: string; hindiTranslation: string; englishTranslation: string; audioMediaId: string };
type Draft = {
  languageId: string; categoryId: string; sentence: string; hindiMeaning: string; englishMeaning: string;
  storyText: string; audioMediaId: string; coverMediaId: string; title: string; content: string;
  examples: ExampleDraft[];
};
const emptyDraft: Draft = { languageId: '', categoryId: '', sentence: '', hindiMeaning: '', englishMeaning: '', storyText: '', audioMediaId: '', coverMediaId: '', title: '', content: '', examples: [] };
const emptyExample = (): ExampleDraft => ({ nativeScript: '', romanTransliteration: '', hindiTranslation: '', englishTranslation: '', audioMediaId: '' });
const sectionOptions: { id: Section; label: string; addLabel: string }[] = [
  { id: 'lessons', label: 'Boli Sikho', addLabel: 'Add a lesson' },
  { id: 'stories', label: 'Stories', addLabel: 'Add a story' },
  { id: 'topics', label: 'Sanskriti Gyan', addLabel: 'Add a topic' },
];

async function responseBody<T>(response: Response): Promise<T> {
  const payload = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(payload.message ?? 'The content could not be saved.');
  return payload as T;
}
function recordsFrom<T>(value: T[] | { items?: T[] }): T[] { return Array.isArray(value) ? value : value.items ?? []; }

function AdminAudioPreview({ mediaId }: { mediaId: string }) {
  const { request } = useAuth(); const [source, setSource] = useState('');
  useEffect(() => {
    if (!mediaId) { setSource(''); return; }
    let active = true; let objectUrl = '';
    void request(`/media/${mediaId}`).then(async (response) => { if (!response.ok) throw new Error(); objectUrl = URL.createObjectURL(await response.blob()); if (active) setSource(objectUrl); }).catch(() => { if (active) setSource(''); });
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [mediaId, request]);
  return source ? <audio controls preload="none" src={source} aria-label="Preview uploaded pronunciation" /> : <small>Audio preview loads after the upload is saved.</small>;
}

function AdminImagePreview({ mediaId }: { mediaId: string }) {
  const { request } = useAuth(); const [source, setSource] = useState(''); const [unavailable, setUnavailable] = useState(false);
  useEffect(() => {
    setSource(''); setUnavailable(false);
    if (!mediaId) return;
    let active = true; let objectUrl = '';
    void request(`/media/${mediaId}`).then(async (response) => { if (!response.ok) throw new Error(); objectUrl = URL.createObjectURL(await response.blob()); if (active) setSource(objectUrl); }).catch(() => { if (active) { setSource(''); setUnavailable(true); } });
    return () => { active = false; if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [mediaId, request]);
  if (source) return <img className="desk-topic-image-preview" src={source} alt="Sanskriti Gyan topic background preview" />;
  return <div className="desk-topic-image-preview__fallback"><img className="desk-topic-image-preview" src="/images/demo/traditional-uttarakhand-home.jpg" alt="Illustrative Uttarakhand topic image" /><small>{unavailable ? 'The saved image could not be loaded. Replace it to attach an available image.' : 'Loading saved image preview…'}</small></div>;
}

export default function AdminCulturePage() {
  const { request, upload } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const requested = searchParams.get('section');
  const section: Section = requested === 'stories' || requested === 'topics' ? requested : 'lessons';
  const config = sectionOptions.find((item) => item.id === section)!;
  const [items, setItems] = useState<Row[]>([]);
  const [languages, setLanguages] = useState<Language[]>([]);
  const [categories, setCategories] = useState<LanguageCategory[]>([]);
  const [cultureCategories, setCultureCategories] = useState<{ id: string; name: string; active: boolean }[]>([]);
  const [draft, setDraft] = useState<Draft>(emptyDraft);
  const [editing, setEditing] = useState<string | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [progress, setProgress] = useState<number | null>(null);
  const [reload, setReload] = useState(0);
  const [recordingTarget, setRecordingTarget] = useState<string | null>(null);
  const recorder = useRef<MediaRecorder | null>(null);
  const recordingStream = useRef<MediaStream | null>(null);

  useEffect(() => () => { recorder.current?.stop(); recordingStream.current?.getTracks().forEach((track) => track.stop()); }, []);

  useEffect(() => {
    let active = true;
    setLoading(true); setError('');
    const path = section === 'lessons' ? '/admin/language-lessons?page=0&size=50'
      : section === 'stories' ? '/admin/stories?page=0&size=50' : '/admin/culture/topics?page=0&size=50';
    void Promise.all([
      request(path).then(responseBody<Row[] | { items: Row[] }>),
      request('/admin/languages').then(responseBody<Language[]>),
      request('/admin/language-categories').then(responseBody<LanguageCategory[]>),
      request('/admin/culture/categories').then(responseBody<{ id: string; name: string; active: boolean }[]>),
    ]).then(([rows, languageRows, categoryRows, cultureRows]) => {
      if (!active) return;
      setItems(recordsFrom(rows)); setLanguages(languageRows); setCategories(categoryRows); setCultureCategories(cultureRows);
    }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Content could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [request, section, reload]);

  useEffect(() => {
    if (loading || showForm || searchParams.get('new') !== '1') return;
    beginNew(); setSearchParams({ section });
  }, [loading, searchParams, section, setSearchParams, showForm]);

  const visibleCategories = useMemo(() => categories.filter((item) => item.active && item.languageId === draft.languageId), [categories, draft.languageId]);
  function change(key: keyof Draft, value: string) { setDraft((current) => ({ ...current, [key]: value })); }
  function beginNew() { const languageId = languages.find((item) => item.active)?.id ?? ''; setEditing(null); setShowForm(true); setDraft({ ...emptyDraft, languageId, categoryId: categories.find((item) => item.active && item.languageId === languageId)?.id ?? '' }); setError(''); setMessage(''); }
  function beginEdit(item: Row) {
    const next = { ...emptyDraft };
    if (section === 'lessons') {
      next.languageId = String(item.languageId ?? ''); next.categoryId = String(item.categoryId ?? '');
      next.sentence = String(item.nativeScript ?? ''); next.hindiMeaning = String(item.hindiTranslation ?? '');
      next.englishMeaning = String(item.englishTranslation ?? '');
      next.audioMediaId = String(item.audioMediaId ?? '');
      next.examples = Array.isArray(item.examples) ? (item.examples as Record<string, unknown>[]).map((example) => ({ nativeScript: String(example.nativeScript ?? ''), romanTransliteration: String(example.romanTransliteration ?? ''), hindiTranslation: String(example.hindiTranslation ?? ''), englishTranslation: String(example.englishTranslation ?? ''), audioMediaId: String(example.audioMediaId ?? '') })) : [];
    } else if (section === 'stories') {
      next.languageId = String(item.originalLanguageId ?? ''); next.storyText = String(item.content ?? '');
      next.audioMediaId = String(item.audioMediaId ?? ''); next.coverMediaId = String(item.coverMediaId ?? '');
    } else {
      next.categoryId = String(item.categoryId ?? ''); next.title = String(item.title ?? '');
      next.content = String(item.body ?? ''); next.coverMediaId = String(item.coverMediaId ?? '');
    }
    setEditing(item.id); setShowForm(true); setDraft(next); setError(''); setMessage('');
  }
  async function uploadFile(file: File, kind: 'image' | 'audio') {
    setBusy(true); setProgress(0); setError(''); setMessage('');
    try {
      const form = new FormData(); form.set('file', file);
      const result = await responseBody<{ id: string }>(await upload(kind === 'audio' ? '/media/audio' : '/media/photos', form, setProgress));
      setDraft((current) => ({ ...current, [kind === 'audio' ? 'audioMediaId' : 'coverMediaId']: result.id }));
      setMessage(kind === 'audio' ? 'Audio uploaded and ready to attach.' : 'Cover uploaded and ready to attach.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The file upload failed.'); }
    finally { setBusy(false); setProgress(null); }
  }
  function updateExample(index: number, key: keyof ExampleDraft, value: string) {
    setDraft((current) => ({ ...current, examples: current.examples.map((example, row) => row === index ? { ...example, [key]: value } : example) }));
  }
  async function uploadExampleAudio(index: number, file: File) {
    setBusy(true); setProgress(0); setError(''); setMessage('');
    try { const form = new FormData(); form.set('file', file); const result = await responseBody<{ id: string }>(await upload('/media/audio', form, setProgress)); updateExample(index, 'audioMediaId', result.id); setMessage('Example pronunciation uploaded and ready to attach.'); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'The audio upload failed.'); }
    finally { setBusy(false); setProgress(null); }
  }
  async function recordAudio(target: string, index = -1) {
    if (recordingTarget === target) { recorder.current?.stop(); return; }
    if (!navigator.mediaDevices?.getUserMedia || !('MediaRecorder' in window)) { setError('This browser does not support audio recording. Upload an audio file instead.'); return; }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true }); recordingStream.current = stream;
      const preferred = MediaRecorder.isTypeSupported('audio/webm;codecs=opus') ? 'audio/webm;codecs=opus' : 'audio/webm';
      const activeRecorder = new MediaRecorder(stream, { mimeType: preferred }); recorder.current = activeRecorder;
      const chunks: BlobPart[] = []; activeRecorder.ondataavailable = (event) => { if (event.data.size) chunks.push(event.data); };
      activeRecorder.onstop = () => { stream.getTracks().forEach((track) => track.stop()); recordingStream.current = null; recorder.current = null; setRecordingTarget(null); if (chunks.length) { const file = new File(chunks, `pronunciation-${Date.now()}.webm`, { type: activeRecorder.mimeType || 'audio/webm' }); if (index < 0) void uploadFile(file, 'audio'); else void uploadExampleAudio(index, file); } };
      activeRecorder.start(); setRecordingTarget(target); setError(''); setMessage('Recording audio. Select Stop recording when you are finished.');
    } catch { setError('Microphone access is unavailable. Allow microphone access or upload an audio file.'); }
  }
  async function save(event: FormEvent | undefined, publicationState: 'DRAFT' | 'PUBLISHED') {
    event?.preventDefault(); setBusy(true); setError(''); setMessage('');
    try {
      let collection: string; let payload: Record<string, unknown>; let path: string;
      if (section === 'lessons') {
        collection = '/admin/language-lessons';
        payload = { categoryId: draft.categoryId, sentence: draft.sentence.trim(), hindiMeaning: draft.hindiMeaning.trim(), englishMeaning: draft.englishMeaning.trim() || null, audioMediaId: draft.audioMediaId || null, examples: draft.examples.filter((example) => Object.values(example).some(Boolean)).map((example) => ({ nativeScript: example.nativeScript || null, romanTransliteration: example.romanTransliteration || null, hindiTranslation: example.hindiTranslation || null, englishTranslation: example.englishTranslation || null, audioMediaId: example.audioMediaId || null })), publicationState };
      } else if (section === 'stories') {
        collection = '/admin/stories'; path = editing ? `${collection}/${editing}/simple` : `${collection}/simple`;
        payload = { languageId: draft.languageId, storyText: draft.storyText.trim() || null, audioMediaId: draft.audioMediaId || null, coverMediaId: draft.coverMediaId || null, publicationState };
        const response = await request(path, { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
        await responseBody<Row>(response); setMessage(publicationState === 'PUBLISHED' ? 'Story published.' : 'Story saved as a draft.'); setEditing(null); setShowForm(false); setDraft(emptyDraft); setReload((n) => n + 1); return;
      } else {
        collection = '/admin/culture/topics'; path = editing ? `${collection}/${editing}/simple` : `${collection}/simple`;
        payload = { categoryId: draft.categoryId, title: draft.title.trim(), content: draft.content.trim(), coverMediaId: draft.coverMediaId || null, publicationState };
        const response = await request(path, { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
        await responseBody<Row>(response); setMessage(publicationState === 'PUBLISHED' ? 'Topic published.' : 'Topic saved as a draft.'); setEditing(null); setShowForm(false); setDraft(emptyDraft); setReload((n) => n + 1); return;
      }
      path = editing ? `${collection}/${editing}` : collection;
      const response = await request(path, { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      await responseBody<Row>(response); setMessage(publicationState === 'PUBLISHED' ? 'Lesson published.' : 'Lesson saved as a draft.'); setEditing(null); setShowForm(false); setDraft(emptyDraft); setReload((n) => n + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The content could not be saved.'); }
    finally { setBusy(false); }
  }
  async function deactivate(item: Row) {
    const label = String(item.title ?? item.nativeScript ?? item.content ?? 'this item');
    if (!window.confirm(`Remove “${label}” from public content?`)) return;
    const collection = section === 'lessons' ? '/admin/language-lessons' : section === 'stories' ? '/admin/stories' : '/admin/culture/topics';
    try {
      const response = await request(`${collection}/${item.id}`, { method: 'DELETE' });
      if (!response.ok && response.status !== 204) await responseBody(response);
      setMessage('Content removed.'); setEditing(null); setShowForm(false); setDraft(emptyDraft); setReload((n) => n + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The content could not be removed.'); }
  }

  return <div className="admin-page desk-content-page">
    <p className="eyebrow">Admin desk · Content</p><h1>{config.label}</h1>
    <p className="admin-page__intro">Add a few clear details. PahadiKa fills in the record information in the background.</p>
    <div className="desk-section-tabs" role="tablist" aria-label="Content sections">
      {sectionOptions.map((item) => <button key={item.id} type="button" role="tab" aria-selected={section === item.id} onClick={() => { setSearchParams({ section: item.id }); setEditing(null); setShowForm(false); setDraft(emptyDraft); setError(''); setMessage(''); }}>{item.label}</button>)}
    </div>
    {error && <StatePanel kind="error" title="Could not complete that action" detail={error} />}
    {message && <p className="culture-admin__notice" role="status">{message}</p>}
    {!showForm && <div className="desk-content-list">
      <div className="desk-content-list__heading"><h2>Saved content</h2><button className="button button--primary" type="button" onClick={beginNew}>{config.addLabel}</button></div>
      {loading ? <StatePanel kind="loading" title="Loading content" detail="Getting the latest records." /> : items.length ? <ul>{items.map((item) => {
        const title = section === 'lessons' ? String(item.nativeScript ?? item.title ?? 'Language lesson') : String(item.title ?? item.nativeScript ?? 'Story');
        const sub = section === 'lessons' ? `${String(item.languageName ?? '')} · ${String(item.categoryName ?? '')}` : section === 'stories' ? String(item.originalLanguageName ?? 'Language not set') : String(item.categoryName ?? '');
        return <li key={item.id}><div><strong>{title}</strong><span>{sub}</span><small>{item.publicationState === 'PUBLISHED' ? 'Published' : 'Saved draft'}</small></div><div className="desk-content-list__actions"><button type="button" className="button button--secondary" onClick={() => beginEdit(item)}>Edit</button><button type="button" className="button button--quiet" onClick={() => void deactivate(item)}>Remove</button></div></li>;
      })}</ul> : <StatePanel kind="empty" title="No content here yet" detail="Add your first item to get started." />}
    </div>}
    {!showForm && items.length > 0 && !loading && !error && <Link className="desk-advanced-link" to="/admin/content/advanced">More content tools: categories and Then vs Now</Link>}
    {showForm && <form className="desk-simple-form" onSubmit={(event) => void save(event, 'DRAFT')}>
      <div className="desk-content-list__heading"><div><p className="eyebrow">{editing ? 'Edit content' : 'New content'}</p><h2>{section === 'lessons' ? 'Language lesson' : section === 'stories' ? 'Story' : 'Sanskriti Gyan topic'}</h2></div><button type="button" className="button button--quiet" onClick={() => { setEditing(null); setShowForm(false); setDraft(emptyDraft); }}>Cancel</button></div>
      {section === 'lessons' && <>
        <label className="form-field"><span>Language</span><select required value={draft.languageId} onChange={(event) => { const languageId = event.target.value; setDraft((current) => ({ ...current, languageId, categoryId: categories.find((item) => item.active && item.languageId === languageId)?.id ?? '' })); }}><option value="">Choose a language</option>{languages.filter((item) => item.active).map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        <label className="form-field"><span>Category</span><select required value={draft.categoryId} onChange={(event) => change('categoryId', event.target.value)}><option value="">Choose a category</option>{visibleCategories.map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        <label className="form-field"><span>Language sentence</span><textarea required rows={3} value={draft.sentence} onChange={(event) => change('sentence', event.target.value)} /></label>
        <label className="form-field"><span>Hindi meaning</span><textarea required rows={3} value={draft.hindiMeaning} onChange={(event) => change('hindiMeaning', event.target.value)} /></label>
        <label className="form-field"><span>English meaning (optional)</span><textarea rows={2} value={draft.englishMeaning} onChange={(event) => change('englishMeaning', event.target.value)} /></label>
        <div className="desk-upload"><span>Lesson pronunciation audio (optional)</span><label className="button button--secondary">{draft.audioMediaId ? 'Replace audio' : 'Upload audio'}<input type="file" accept="audio/mpeg,audio/mp4,audio/ogg,audio/wav,audio/webm,.mp3,.m4a,.ogg,.wav,.webm" onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadFile(file, 'audio'); event.target.value = ''; }} /></label>{draft.audioMediaId && <button type="button" className="button button--quiet" onClick={() => change('audioMediaId', '')}>Remove audio</button>}{draft.audioMediaId && <AdminAudioPreview mediaId={draft.audioMediaId} />}<button type="button" className="button button--quiet" onClick={() => void recordAudio('lesson')}>{recordingTarget === 'lesson' ? 'Stop recording' : 'Record audio'}</button></div>
        <section className="lesson-example-editor"><div className="desk-content-list__heading"><div><h3>Words, phrases and sentence examples</h3><p>Add clear examples with their own pronunciation recording.</p></div><button type="button" className="button button--secondary" onClick={() => setDraft((current) => ({ ...current, examples: [...current.examples, emptyExample()] }))}>Add example</button></div>
          {draft.examples.map((example, index) => <fieldset className="lesson-example-editor__row" key={index}><legend>Example {index + 1}</legend><button type="button" className="button button--quiet" onClick={() => setDraft((current) => ({ ...current, examples: current.examples.filter((_, row) => row !== index) }))}>Remove example</button>
            {([['nativeScript', 'Word, phrase or sentence'], ['romanTransliteration', 'Roman transliteration'], ['hindiTranslation', 'Hindi meaning'], ['englishTranslation', 'English meaning']] as const).map(([key, label]) => <label className="form-field" key={key}><span>{label}</span><textarea rows={2} maxLength={4000} value={example[key]} onChange={(event) => updateExample(index, key, event.target.value)} /></label>)}
            <div className="desk-upload"><span>Example pronunciation audio (optional)</span><label className="button button--secondary">{example.audioMediaId ? 'Replace audio' : 'Upload audio'}<input type="file" accept="audio/mpeg,audio/mp4,audio/ogg,audio/wav,audio/webm,.mp3,.m4a,.ogg,.wav,.webm" onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadExampleAudio(index, file); event.target.value = ''; }} /></label>{example.audioMediaId && <button type="button" className="button button--quiet" onClick={() => updateExample(index, 'audioMediaId', '')}>Remove audio</button>}{example.audioMediaId && <AdminAudioPreview mediaId={example.audioMediaId} />}<button type="button" className="button button--quiet" onClick={() => void recordAudio(`example-${index}`, index)}>{recordingTarget === `example-${index}` ? 'Stop recording' : 'Record audio'}</button></div>
          </fieldset>)}
        </section>
      </>}
      {section === 'stories' && <>
        <label className="form-field"><span>Language</span><select required value={draft.languageId} onChange={(event) => change('languageId', event.target.value)}><option value="">Choose a language</option>{languages.filter((item) => item.active).map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        <label className="form-field"><span>Story text (optional when audio is uploaded)</span><textarea rows={8} value={draft.storyText} onChange={(event) => change('storyText', event.target.value)} /></label>
        <div className="desk-upload"><span>Audio recording (optional)</span><label className="button button--secondary">{draft.audioMediaId ? 'Replace audio' : 'Upload audio'}<input type="file" accept="audio/mpeg,audio/mp4,audio/ogg,audio/wav,audio/webm,.mp3,.m4a,.ogg,.wav,.webm" onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadFile(file, 'audio'); event.target.value = ''; }} /></label>{draft.audioMediaId && <button type="button" className="button button--quiet" onClick={() => change('audioMediaId', '')}>Remove audio</button>}</div>
        <div className="desk-upload"><span>Cover image (optional)</span><label className="button button--secondary">{draft.coverMediaId ? 'Replace image' : 'Upload image'}<input type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadFile(file, 'image'); event.target.value = ''; }} /></label>{draft.coverMediaId && <button type="button" className="button button--quiet" onClick={() => change('coverMediaId', '')}>Remove image</button>}</div>
      </>}
      {section === 'topics' && <>
        <label className="form-field"><span>Category</span><select required value={draft.categoryId} onChange={(event) => change('categoryId', event.target.value)}><option value="">Choose a category</option>{cultureCategories.filter((item) => item.active).map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
        <label className="form-field"><span>Title</span><input required maxLength={180} value={draft.title} onChange={(event) => change('title', event.target.value)} /></label>
        <label className="form-field"><span>Main content</span><textarea required rows={9} value={draft.content} onChange={(event) => change('content', event.target.value)} /></label>
        <div className="desk-upload"><span>Background image</span><label className="button button--secondary">{draft.coverMediaId ? 'Replace image' : 'Upload image'}<input type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadFile(file, 'image'); event.target.value = ''; }} /></label>{draft.coverMediaId && <button type="button" className="button button--quiet" onClick={() => change('coverMediaId', '')}>Remove image</button>}{draft.coverMediaId && <AdminImagePreview mediaId={draft.coverMediaId} />}</div>
      </>}
      {progress !== null && <div className="desk-upload-progress" role="status"><span>Uploading file · {progress}%</span><progress max="100" value={progress} /></div>}
      <div className="culture-admin__actions"><button className="button button--secondary" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save draft'}</button><button className="button button--primary" type="button" disabled={busy} onClick={(event) => { if (event.currentTarget.form?.reportValidity()) void save(undefined, 'PUBLISHED'); }}>Publish</button></div>
    </form>}
  </div>;
}
