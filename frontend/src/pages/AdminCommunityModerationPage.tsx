import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useAuth } from '../auth/AuthContext';
import Button from '../components/ui/Button';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import { AuthenticatedCommunityMedia } from '../community/CommunityPages';
import { getCommunityJson } from '../community/api';
import { statusLabels, type CommunityCategory, type PageResponse, type SubmissionDetail, type SubmissionSummary, type SubmissionWrite } from '../community/types';
import type { Language } from '../culture/types';
import type { District } from '../locations/types';

async function parseResponse<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => ({})) as { message?: string; title?: string };
  if (!response.ok) throw new Error(body.message ?? body.title ?? `Request failed (${response.status}).`);
  return body as T;
}

const statusOptions: { value: string; label: string }[] = [
  { value: 'PENDING', label: 'Pending' }, { value: 'APPROVED', label: 'Approved' },
  { value: 'CHANGES_REQUESTED', label: 'Changes requested' }, { value: 'REJECTED', label: 'Rejected' },
];

export default function AdminCommunityModerationPage() {
  const { request, user } = useAuth();
  const [status, setStatus] = useState('PENDING');
  const [district, setDistrict] = useState('');
  const [category, setCategory] = useState('');
  const [mediaType, setMediaType] = useState('');
  const [districts, setDistricts] = useState<District[]>([]);
  const [categories, setCategories] = useState<CommunityCategory[]>([]);
  const [languages, setLanguages] = useState<Language[]>([]);
  const [queue, setQueue] = useState<PageResponse<SubmissionSummary> | null>(null);
  const [queueRevision, setQueueRevision] = useState(0);
  const [selectedId, setSelectedId] = useState('');
  const [detail, setDetail] = useState<SubmissionDetail | null>(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [editing, setEditing] = useState(false);
  const [editTitle, setEditTitle] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [editCategoryId, setEditCategoryId] = useState('');
  const [editLanguageId, setEditLanguageId] = useState('');
  const [editHindi, setEditHindi] = useState('');
  const [editEnglish, setEditEnglish] = useState('');
  const canPublish = Boolean(user?.roles.some((role) => role === 'ADMIN' || role === 'SUPER_ADMIN'));

  useEffect(() => {
    const controller = new AbortController();
    void Promise.all([
      getCommunityJson<PageResponse<District>>('/districts?size=50', controller.signal),
      getCommunityJson<CommunityCategory[]>('/community/categories', controller.signal),
      getCommunityJson<Language[]>('/languages', controller.signal),
    ]).then(([result, categoryRows, languageRows]) => { setDistricts(result.items); setCategories(categoryRows); setLanguages(languageRows); })
      .catch((failure) => { if (failure?.name !== 'AbortError') setError(failure instanceof Error ? failure.message : 'Districts could not be loaded.'); });
    return () => controller.abort();
  }, []);

  const reloadKey = `${status}|${district}|${category}|${mediaType}|${queueRevision}`;
  useEffect(() => {
    let active = true;
    const query = new URLSearchParams({ status, page: '0', size: '50' });
    if (district) query.set('district', district);
    if (category) query.set('category', category);
    if (mediaType) query.set('mediaType', mediaType);
    setLoading(true); setError('');
    void request(`/admin/community/submissions?${query}`).then((response) => parseResponse<PageResponse<SubmissionSummary>>(response))
      .then((value) => { if (active) { setQueue(value); setSelectedId((current) => value.items.some((item) => item.id === current) ? current : value.items[0]?.id ?? ''); } })
      .catch((failure) => { if (active) setError(failure instanceof Error ? failure.message : 'Moderation queue could not be loaded.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [reloadKey, request]);

  useEffect(() => {
    if (!selectedId) { setDetail(null); return; }
    let active = true;
    void request(`/admin/community/submissions/${selectedId}`).then((response) => parseResponse<SubmissionDetail>(response))
      .then((value) => { if (active) { setDetail(value); setReason(''); setEditing(false); setEditTitle(value.submission.title); setEditDescription(value.description); setEditCategoryId(value.submission.categoryId ?? ''); setEditLanguageId(value.storyLanguageId ?? ''); setEditHindi(value.hindiTranslation ?? ''); setEditEnglish(value.englishTranslation ?? ''); } })
      .catch((failure) => { if (active) setError(failure instanceof Error ? failure.message : 'Submission detail could not be loaded.'); });
    return () => { active = false; };
  }, [selectedId, request]);

  async function act(action: 'approve' | 'reject' | 'request-changes' | 'publish' | 'unpublish') {
    if (!selectedId) return;
    if (!reason.trim()) {
      setError('Enter a reason before saving this moderation action.'); return;
    }
    const labels = { approve: 'approve and publish', reject: 'reject', 'request-changes': 'request changes for', publish: 'publish', unpublish: 'unpublish' };
    if (!window.confirm(`Confirm ${labels[action]} this submission?`)) return;
    setBusy(true); setError(''); setNotice('');
    try {
      const response = await request(`/admin/community/submissions/${selectedId}/${action}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ reason: reason.trim() || null }),
      });
      const value = await parseResponse<SubmissionDetail>(response);
      setDetail(value); setNotice('Moderation action saved.');
      setQueueRevision((current) => current + 1);
    } catch (failure) { setError(failure instanceof Error ? failure.message : 'Moderation action failed.'); }
    finally { setBusy(false); }
  }

  async function saveEdit() {
    if (!detail) return;
    const item = detail.submission;
    const payload: SubmissionWrite = {
      title: editTitle, description: editDescription, contributionType: item.contributionType,
      districtId: item.districtId, locationId: item.locationId, mediaId: item.mediaId,
      sourceName: detail.sourceName ?? '', sourceUrl: detail.sourceUrl ?? '',
      rightsDeclared: detail.rightsDeclared, consentConfirmed: detail.consentConfirmed,
      categoryId: editCategoryId, storyLanguageId: item.contributionType === 'STORY' ? editLanguageId : null,
      hindiTranslation: item.contributionType === 'STORY' ? editHindi : null,
      englishTranslation: item.contributionType === 'STORY' ? editEnglish : null,
      coverMediaId: detail.coverMediaId,
    };
    setBusy(true); setError(''); setNotice('');
    try {
      const response = await request(`/admin/community/submissions/${item.id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      const updated = await parseResponse<SubmissionDetail>(response);
      setDetail(updated); setEditing(false); setNotice('Edits saved and returned to the review queue.'); setQueueRevision((current) => current + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'The submission could not be edited.'); }
    finally { setBusy(false); }
  }

  return <div className="admin-page community-admin"><p className="eyebrow">Admin desk · Community</p><h1>Community moderation.</h1><p className="admin-page__intro">Review submissions before publication. Pending media stays private and only approved, published contributions enter the public gallery.</p><Link className="button button--secondary" to="/admin/community/categories">Manage gallery categories</Link>
    {error && <StatePanel kind="error" title="Moderation workspace unavailable" detail={error} />}{notice && <p className="community-notice" role="status">{notice}</p>}
    <section className="community-admin__filters" aria-label="Filter submissions">
      <label className="form-field"><span>Status</span><select value={status} onChange={(event) => setStatus(event.target.value)}><option value="">All statuses</option>{statusOptions.map((item) => <option value={item.value} key={item.value}>{item.label}</option>)}</select></label>
      <label className="form-field"><span>District</span><select value={district} onChange={(event) => setDistrict(event.target.value)}><option value="">All districts</option>{districts.map((item) => <option value={item.slug} key={item.id}>{item.name}</option>)}</select></label>
      <label className="form-field"><span>Category</span><select value={category} onChange={(event) => setCategory(event.target.value)}><option value="">All categories</option>{categories.map((item) => <option value={item.slug} key={item.id}>{item.name}</option>)}</select></label>
      <label className="form-field"><span>Media type</span><select value={mediaType} onChange={(event) => setMediaType(event.target.value)}><option value="">All media</option><option value="TEXT">Text</option><option value="PHOTO">Photo</option><option value="VIDEO">Video</option><option value="AUDIO">Audio</option></select></label>
    </section>
    <div className="community-admin__workspace"><section className="community-admin__queue"><h2>Submissions</h2>{loading ? <StatePanel kind="loading" title="Loading queue" /> : queue?.items.length ? <ul>{queue.items.map((item) => <li key={item.id}><button className={item.id === selectedId ? 'is-selected' : ''} onClick={() => setSelectedId(item.id)}><span><strong>{item.title}</strong><small>{item.contributorDisplayName} · {item.districtName}</small></span><em>{statusLabels[item.status]}</em></button></li>)}</ul> : !error && <StatePanel kind="empty" title="No submissions in this view" detail="Try another status or filter." />}</section>
      <section className="community-admin__detail">{detail ? <>
        <div className="community-admin__detail-head"><div><p className="eyebrow">{detail.submission.categoryName || detail.submission.contributionType}{detail.submission.districtName ? ` · ${detail.submission.districtName}` : ''}{detail.submission.locationName ? ` · ${detail.submission.locationName}` : ''}</p><h2>{detail.submission.title}</h2><span className={`community-status community-status--${detail.submission.status.toLowerCase().replaceAll('_', '-')}`}>{statusLabels[detail.submission.status]}{detail.submission.published ? ' · Public' : ' · Private'}</span></div><small>Contributor: {detail.submission.contributorDisplayName}</small></div>
        <p className="community-detail__description">{detail.description}</p>{detail.submission.mediaId && <AuthenticatedCommunityMedia mediaId={detail.submission.mediaId} mediaType={detail.submission.mediaType} title={detail.submission.title} />}
        {detail.submission.contributionType === 'STORY' && <div className="community-story-translations">{detail.storyLanguageName && <p>Language: {detail.storyLanguageName}</p>}{detail.hindiTranslation && <p lang="hi">Hindi: {detail.hindiTranslation}</p>}{detail.englishTranslation && <p>English: {detail.englishTranslation}</p>}</div>}
        {editing && <section className="community-admin__edit"><h3>Edit contribution</h3><label className="form-field"><span>Title</span><input maxLength={180} value={editTitle} onChange={(event) => setEditTitle(event.target.value)} /></label><label className="form-field"><span>Story or description</span><textarea rows={6} maxLength={12000} value={editDescription} onChange={(event) => setEditDescription(event.target.value)} /></label><label className="form-field"><span>Category</span><select value={editCategoryId} onChange={(event) => setEditCategoryId(event.target.value)}><option value="">Choose category</option>{categories.map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>{detail.submission.contributionType === 'STORY' && <><label className="form-field"><span>Regional language</span><select value={editLanguageId} onChange={(event) => setEditLanguageId(event.target.value)}><option value="">Choose language</option>{languages.map((item) => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label><label className="form-field"><span>Hindi translation</span><textarea rows={3} value={editHindi} onChange={(event) => setEditHindi(event.target.value)} /></label><label className="form-field"><span>English translation</span><textarea rows={3} value={editEnglish} onChange={(event) => setEditEnglish(event.target.value)} /></label></>}<div className="community-admin__actions"><Button disabled={busy} onClick={() => void saveEdit()}>Save edits for review</Button><Button variant="quiet" disabled={busy} onClick={() => setEditing(false)}>Cancel</Button></div></section>}
        {detail.sourceName && <p className="community-source">Attribution: {detail.sourceName}{detail.sourceUrl && <> · <a href={detail.sourceUrl} target="_blank" rel="noreferrer">Open source</a></>}</p>}
        <label className="form-field community-admin__reason"><span>Moderation reason or feedback</span><textarea rows={3} maxLength={2000} value={reason} onChange={(event) => setReason(event.target.value)} /></label>
        <div className="community-admin__actions">
          {!editing && <Button variant="secondary" disabled={busy} onClick={() => setEditing(true)}>Edit contribution</Button>}
          {detail.submission.status === 'PENDING' && <><Button disabled={busy} onClick={() => void act('approve')}>Approve and publish</Button><Button variant="secondary" disabled={busy} onClick={() => void act('request-changes')}>Request changes</Button><Button variant="quiet" disabled={busy} onClick={() => void act('reject')}>Reject</Button></>}
          {canPublish && detail.submission.status === 'APPROVED' && (detail.submission.published
            ? <Button variant="secondary" disabled={busy} onClick={() => void act('unpublish')}>Unpublish</Button>
            : <Button disabled={busy} onClick={() => void act('publish')}>Publish</Button>)}
        </div>
        <section className="community-history"><h3>Moderation history</h3>{detail.history.length ? <ol>{detail.history.map((event) => <li key={event.id}><strong>{event.action.replaceAll('_', ' ')}</strong><span>{event.moderatorDisplayName} · {new Date(event.createdAt).toLocaleString()}</span>{event.reason && <p>{event.reason}</p>}</li>)}</ol> : <p>No history yet.</p>}</section>
      </> : <Card tone="tinted"><StatePanel kind="empty" title="Select a submission" detail="Submission details and moderation actions will appear here." /></Card>}</section>
    </div>
  </div>;
}
