import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import StatePanel from '../components/ui/StatePanel';

type CatalogKind = 'gallery' | 'festivals' | 'news';
type Item = Record<string, unknown> & { id: string };
type Draft = Record<string, string>;
const emptyDraft = (): Draft => ({ mediaId: '', mediaType: 'PHOTO', categoryId: '', caption: '', name: '', region: '', districtId: '', festivalDate: '', dateNotes: '', description: '', title: '', thumbnailMediaId: '', summary: '', content: '', sourceUrl: '', coverMediaId: '', pinned: 'false' });
const MAX_VIDEO_UPLOAD_BYTES = 200 * 1024 * 1024;

async function jsonResponse<T>(response: Response): Promise<T> {
  const value = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(value.message ?? 'The request could not be completed.');
  return value as T;
}
function formValue(row: Item, key: string) { return row[key] == null ? '' : String(row[key]); }

export default function AdminCatalogPage({ kind }: { kind: CatalogKind }) {
  const { request, upload } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [items, setItems] = useState<Item[]>([]);
  const [categories, setCategories] = useState<{ id: string; name: string }[]>([]);
  const [districts, setDistricts] = useState<{ id: string; name: string }[]>([]);
  const [draft, setDraft] = useState<Draft>(emptyDraft());
  const [editing, setEditing] = useState<string | null>(null);
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [progress, setProgress] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [reload, setReload] = useState(0);
  const collection = kind === 'gallery' ? '/admin/gallery' : kind === 'festivals' ? '/admin/festivals' : '/admin/news';
  const singular = kind === 'gallery' ? 'Media item' : kind === 'festivals' ? 'Festival' : 'News item';

  useEffect(() => {
    let active = true; setLoading(true); setError('');
    const tasks: Promise<unknown>[] = [request(collection).then(jsonResponse<Item[]>)];
    if (kind === 'gallery') tasks.push(request('/admin/gallery/categories').then(jsonResponse<{ id: string; name: string }[]>));
    if (kind === 'festivals') tasks.push(request('/admin/districts?page=0&size=50').then(jsonResponse<{ items: { id: string; name: string }[] }>).then((value) => value.items));
    void Promise.all(tasks).then((values) => {
      if (!active) return;
      setItems(values[0] as Item[]); if (kind === 'gallery') setCategories(values[1] as { id: string; name: string }[]);
      if (kind === 'festivals') setDistricts(values[1] as { id: string; name: string }[]);
    }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Records could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [collection, kind, reload, request]);

  useEffect(() => {
    if (loading || open || searchParams.get('new') !== '1') return;
    setDraft({ ...emptyDraft(), categoryId: categories[0]?.id ?? '' }); setEditing(null); setOpen(true); setSearchParams({});
  }, [categories, loading, open, searchParams, setSearchParams]);

  const heading = useMemo(() => kind === 'gallery' ? 'Photos and videos' : kind === 'festivals' ? 'Festivals' : 'News', [kind]);
  function change(key: string, value: string) { setDraft((current) => ({ ...current, [key]: value })); }
  function beginNew() { setEditing(null); setOpen(true); setDraft({ ...emptyDraft(), categoryId: categories[0]?.id ?? '' }); setError(''); setNotice(''); }
  function beginEdit(item: Item) {
    const next = { ...emptyDraft() };
    for (const key of Object.keys(next)) next[key] = formValue(item, key);
    if (kind === 'gallery') { next.mediaId = formValue(item, 'mediaId'); next.mediaType = formValue(item, 'mediaType'); next.categoryId = formValue(item, 'categoryId'); }
    if (kind === 'festivals') next.festivalDate = formValue(item, 'festivalDate');
    setDraft(next); setEditing(item.id); setOpen(true); setError(''); setNotice('');
  }
  async function uploadMedia(file: File, video: boolean) {
    if (video && file.size > MAX_VIDEO_UPLOAD_BYTES) {
      setError('Choose an MP4 or WebM video that is 200 MB or smaller.'); setNotice(''); return;
    }
    setBusy(true); setProgress(0); setError(''); setNotice('');
    try {
      const body = new FormData(); body.set('file', file);
      const response = await upload(video ? '/media/admin-video' : '/media/photos', body, setProgress);
      const result = await jsonResponse<{ id: string }>(response);
      setDraft((current) => ({ ...current, ...(kind === 'gallery' ? { mediaId: result.id } : { coverMediaId: result.id }) }));
      setNotice(video ? 'Video uploaded and ready to save.' : 'Photo uploaded and ready to save.');
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The upload failed.'); }
    finally { setBusy(false); setProgress(null); }
  }
  async function save(event: FormEvent | undefined, publicationState: 'DRAFT' | 'PUBLISHED') {
    event?.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      let payload: Record<string, unknown>;
      if (kind === 'gallery') payload = { mediaId: draft.mediaId, categoryId: draft.categoryId, caption: draft.caption, title: draft.title, description: draft.description, thumbnailMediaId: draft.thumbnailMediaId || null, publicationState };
      else if (kind === 'festivals') payload = { name: draft.name, region: draft.region, districtId: draft.districtId || null, festivalDate: draft.festivalDate || null, dateNotes: draft.dateNotes, description: draft.description, coverMediaId: draft.coverMediaId || null, publicationState };
      else payload = { title: draft.title, summary: draft.summary, content: draft.content, sourceUrl: draft.sourceUrl || null, coverMediaId: draft.coverMediaId || null, pinned: draft.pinned === 'true', publicationState };
      const response = await request(editing ? `${collection}/${editing}` : collection, { method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      await jsonResponse<Item>(response); setNotice(publicationState === 'PUBLISHED' ? `${singular} published.` : 'Saved as a draft.'); setOpen(false); setEditing(null); setDraft(emptyDraft()); setReload((value) => value + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The content could not be saved.'); }
    finally { setBusy(false); }
  }
  async function deactivate(item: Item) {
    const label = String(item.name ?? item.title ?? item.caption ?? 'this item');
    if (!window.confirm(`Remove “${label}” from the public site?`)) return;
    try { const response = await request(`${collection}/${item.id}`, { method: 'DELETE' }); if (!response.ok && response.status !== 204) await jsonResponse(response); setNotice('Item removed.'); setReload((value) => value + 1); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'The item could not be removed.'); }
  }
  function field(key: string, label: string, required = false, multiline = false, type = 'text') {
    return <label className="form-field" key={key}><span>{label}</span>{multiline
      ? <textarea rows={key === 'content' || key === 'description' ? 7 : 3} required={required} value={draft[key]} onChange={(event) => change(key, event.target.value)} />
      : <input type={type} required={required} value={draft[key]} onChange={(event) => change(key, event.target.value)} />}</label>;
  }
  function mediaPicker(label: string, key: string, video = false) {
    return <div className="desk-upload"><span>{label}</span>{draft[key] && <small>{video ? 'Video selected' : 'Image selected'}</small>}<label className="button button--secondary">{draft[key] ? 'Replace file' : video ? 'Upload video' : 'Upload photo'}<input type="file" accept={video ? 'video/mp4,video/webm,.mp4,.webm' : 'image/jpeg,image/png,.jpg,.jpeg,.png'} onChange={(event) => { const file = event.target.files?.[0]; if (file) void uploadMedia(file, video); event.target.value = ''; }} /></label>{video && <small>MP4 or WebM · up to 200 MB</small>}{draft[key] && <button type="button" className="button button--quiet" onClick={() => change(key, '')}>Remove</button>}</div>;
  }

  return <div className="admin-page desk-catalog-page"><p className="eyebrow">Admin desk · {heading}</p><h1>{heading}</h1><p className="admin-page__intro">Keep the form to the details people need. Save a draft or publish when it is ready.</p>
    {error && <StatePanel kind="error" title="Could not complete that action" detail={error} />}{notice && <p className="culture-admin__notice" role="status">{notice}</p>}
    {!open && <div className="desk-content-list"><div className="desk-content-list__heading"><h2>Saved items</h2><button className="button button--primary" type="button" onClick={beginNew}>Add new</button></div>
      {loading ? <StatePanel kind="loading" title="Loading items" detail="Getting the latest records." /> : items.length ? <ul>{items.map((item) => <li key={item.id}><div><strong>{String(item.name ?? item.title ?? item.caption ?? item.categoryName ?? 'Media item')}</strong><span>{kind === 'gallery' ? `${String(item.mediaType)} · ${String(item.categoryName)}` : kind === 'festivals' ? String(item.region || item.districtName || 'Region not set') : String(item.summary ?? '')}</span><small>{item.publicationState === 'PUBLISHED' ? 'Published' : 'Saved draft'}{kind === 'news' && item.pinned === true ? ' · Pinned' : ''}</small></div><div className="desk-content-list__actions"><button type="button" className="button button--secondary" onClick={() => beginEdit(item)}>Edit</button><button type="button" className="button button--quiet" onClick={() => void deactivate(item)}>Remove</button></div></li>)}</ul> : <StatePanel kind="empty" title="No saved items yet" detail="Add the first item when you are ready." />}
    </div>}
    {open && <form className="desk-simple-form" onSubmit={(event) => void save(event, 'DRAFT')}>
      <div className="desk-content-list__heading"><div><p className="eyebrow">{editing ? 'Edit item' : 'New item'}</p><h2>{singular}</h2></div><button type="button" className="button button--quiet" onClick={() => { setOpen(false); setEditing(null); }}>Cancel</button></div>
      {kind === 'gallery' && <>
        <label className="form-field"><span>Type</span><select value={draft.mediaType} onChange={(event) => { change('mediaType', event.target.value); change('mediaId', ''); }}><option value="PHOTO">Photo</option><option value="VIDEO">Video</option></select></label>
        <label className="form-field"><span>Category</span><select required value={draft.categoryId} onChange={(event) => change('categoryId', event.target.value)}><option value="">Choose a category</option>{categories.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        {mediaPicker(draft.mediaType === 'VIDEO' ? 'Video file' : 'Photo file', 'mediaId', draft.mediaType === 'VIDEO')}
        {draft.mediaType === 'VIDEO' ? <>{field('title', 'Video title', true)}{field('description', 'Description', false, true)}{mediaPicker('Thumbnail (optional)', 'thumbnailMediaId')}</> : <>{field('title', 'Title (optional)')}{field('caption', 'Caption (optional)')}</>}
      </>}
      {kind === 'festivals' && <>
        {field('name', 'Festival name', true)}
        <label className="form-field"><span>District or region</span><select value={draft.districtId} onChange={(event) => change('districtId', event.target.value)}><option value="">Choose a district (optional)</option>{districts.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
        {field('region', 'Other region (optional)')}{field('festivalDate', 'Festival date (leave blank if unknown)', false, false, 'date')}
        {field('dateNotes', 'Date notes (optional)', false, true)}{field('description', 'Short description', true, true)}{mediaPicker('Cover image (optional)', 'coverMediaId')}
      </>}
      {kind === 'news' && <>{field('title', 'Heading', true)}{field('summary', 'Subheading (optional)', false, true)}{field('content', 'Full article', true, true)}<label className="form-field"><span>Pin this published article</span><span className="desk-checkbox"><input type="checkbox" checked={draft.pinned === 'true'} onChange={(event) => change('pinned', String(event.target.checked))} />Pin as an important update (maximum 3)</span></label>{field('sourceUrl', 'Link (optional)')}{mediaPicker('Cover image (optional)', 'coverMediaId')}</>}
      {progress !== null && <div className="desk-upload-progress" role="status"><span>Uploading file · {progress}%</span><progress max="100" value={progress} /></div>}
      <div className="culture-admin__actions"><button className="button button--secondary" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save draft'}</button><button className="button button--primary" type="button" disabled={busy} onClick={(event) => { if (event.currentTarget.form?.reportValidity()) void save(undefined, 'PUBLISHED'); }}>Publish</button></div>
    </form>}
  </div>;
}
