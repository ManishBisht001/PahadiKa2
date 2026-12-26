import { useEffect, useMemo, useState, type FormEvent } from 'react';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import { useAuth } from '../auth/AuthContext';
import { placeCategories, type District, type PageResponse, type Place, type PlacePhoto, type PlaceSummary } from '../locations/types';

interface DistrictDraft {
  slug: string; name: string; introduction: string; history: string; famousThings: string; culturalHighlights: string;
  coverMediaId: string | null; coverAltText: string; coverCreditName: string; coverSourceUrl: string;
  coverLicenseName: string; coverLicenseUrl: string; sourceUrl: string; verificationStatus: string;
  publicationState: string; active: boolean;
}

interface PlaceDraft {
  districtId: string; slug: string; name: string; category: string; summary: string; description: string;
  history: string; interestingFacts: string; address: string; latitude: string; longitude: string;
  coordinateSourceUrl: string; bestTimeToVisit: string; howToReach: string; nearbyAttractions: string;
  sourceUrl: string; verificationStatus: string; publicationState: string; active: boolean;
}

interface PhotoDraft {
  key: string; mediaId: string | null; file: File | null; previewUrl: string | null; altText: string;
  creditName: string; sourceUrl: string; licenseName: string; licenseUrl: string;
}

const emptyDistrict: DistrictDraft = { slug: '', name: '', introduction: '', history: '', famousThings: '', culturalHighlights: '', coverMediaId: null, coverAltText: '', coverCreditName: '', coverSourceUrl: '', coverLicenseName: '', coverLicenseUrl: '', sourceUrl: '', verificationStatus: 'NEEDS_REVIEW', publicationState: 'DRAFT', active: true };
const emptyPlace: PlaceDraft = { districtId: '', slug: '', name: '', category: 'NATURE', summary: '', description: '', history: '', interestingFacts: '', address: '', latitude: '', longitude: '', coordinateSourceUrl: '', bestTimeToVisit: '', howToReach: '', nearbyAttractions: '', sourceUrl: '', verificationStatus: 'NEEDS_REVIEW', publicationState: 'DRAFT', active: true };

async function jsonResponse<T>(response: Response): Promise<T> {
  const payload = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(payload.message ?? 'The location request could not be completed.');
  return payload as T;
}

function Field({ label, value, onChange, type = 'text', required = false, min, max, hint }: {
  label: string; value: string; onChange: (value: string) => void; type?: string; required?: boolean;
  min?: string; max?: string; hint?: string;
}) {
  return <label className="form-field"><span>{label}</span><input type={type} value={value} required={required} min={min} max={max} onChange={(event) => onChange(event.target.value)} />{hint && <small className="form-field__hint">{hint}</small>}</label>;
}

function TextArea({ label, value, onChange, rows = 4, required = false }: { label: string; value: string; onChange: (value: string) => void; rows?: number; required?: boolean }) {
  return <label className="form-field"><span>{label}</span><textarea rows={rows} value={value} required={required} onChange={(event) => onChange(event.target.value)} /></label>;
}

function SelectField({ label, value, onChange, options }: { label: string; value: string; onChange: (value: string) => void; options: { value: string; label: string }[] }) {
  return <label className="form-field"><span>{label}</span><select value={value} onChange={(event) => onChange(event.target.value)}>{options.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}</select></label>;
}

function PrivatePhoto({ photo, request }: { photo: PlacePhoto; request: (path: string, init?: RequestInit) => Promise<Response> }) {
  const [source, setSource] = useState('');
  useEffect(() => {
    let objectUrl = '';
    void request(photo.imageUrl).then(async (response) => { if (response.ok) { objectUrl = URL.createObjectURL(await response.blob()); setSource(objectUrl); } }).catch(() => undefined);
    return () => { if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [photo.imageUrl, request]);
  return source ? <img src={source} alt={photo.altText} /> : <span className="admin-photo-placeholder">Photo preview unavailable</span>;
}

export default function AdminLocationManagementPage() {
  const { request } = useAuth();
  const [tab, setTab] = useState<'districts' | 'places'>('districts');
  const [search, setSearch] = useState('');
  const [districts, setDistricts] = useState<District[]>([]);
  const [places, setPlaces] = useState<PlaceSummary[]>([]);
  const [districtEdit, setDistrictEdit] = useState<DistrictDraft | null>(null);
  const [editingDistrictId, setEditingDistrictId] = useState<string | null>(null);
  const [districtCoverFile, setDistrictCoverFile] = useState<File | null>(null);
  const [placeEdit, setPlaceEdit] = useState<PlaceDraft | null>(null);
  const [editingPlaceId, setEditingPlaceId] = useState<string | null>(null);
  const [photoDrafts, setPhotoDrafts] = useState<PhotoDraft[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [reload, setReload] = useState(0);
  const [placeFilter, setPlaceFilter] = useState('');
  const [placeCategory, setPlaceCategory] = useState('');

  useEffect(() => {
    let active = true;
    void request('/admin/districts?page=0&size=50').then((response) => jsonResponse<PageResponse<District>>(response)).then((result) => { if (active) setDistricts(result.items); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Districts could not be loaded.'); });
    return () => { active = false; };
  }, [request, reload]);
  useEffect(() => {
    if (tab !== 'places') return;
    let active = true; const params = new URLSearchParams({ page: '0', size: '50' });
    if (search.trim()) params.set('search', search.trim()); if (placeFilter) params.set('district', placeFilter); if (placeCategory) params.set('category', placeCategory);
    void request(`/admin/places?${params}`).then((response) => jsonResponse<PageResponse<PlaceSummary>>(response)).then((result) => { if (active) setPlaces(result.items); }).catch((reason) => { if (active) setError(reason instanceof Error ? reason.message : 'Places could not be loaded.'); });
    return () => { active = false; };
  }, [request, reload, tab, search, placeFilter, placeCategory]);

  const districtOptions = useMemo(() => districts.map((district) => ({ value: district.id, label: district.name })), [districts]);
  async function uploadPhoto(file: File) {
    const form = new FormData(); form.set('file', file);
    const response = await request('/media/photos', { method: 'POST', body: form });
    const payload = await jsonResponse<{ id: string }>(response);
    return payload.id;
  }
  function clearStatus() { setError(''); setMessage(''); }
  function closeForms() { photoDrafts.forEach((photo) => { if (photo.previewUrl) URL.revokeObjectURL(photo.previewUrl); }); setDistrictEdit(null); setEditingDistrictId(null); setDistrictCoverFile(null); setPlaceEdit(null); setEditingPlaceId(null); setPhotoDrafts([]); }

  async function saveDistrict(event: FormEvent) {
    event.preventDefault(); if (!districtEdit) return;
    setBusy(true); clearStatus();
    try {
      const coverMediaId = districtCoverFile ? await uploadPhoto(districtCoverFile) : districtEdit.coverMediaId;
      const response = await request(editingDistrictId ? `/admin/districts/${editingDistrictId}` : '/admin/districts', {
        method: editingDistrictId ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ ...districtEdit, coverMediaId }),
      });
      await jsonResponse<District>(response); setMessage(editingDistrictId ? 'District updated.' : 'District created.'); closeForms(); setReload((value) => value + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'District could not be saved.'); } finally { setBusy(false); }
  }

  async function editDistrict(district: District) {
    setEditingDistrictId(district.id); setDistrictCoverFile(null); setError(''); setMessage('');
    setDistrictEdit({ slug: district.slug, name: district.name, introduction: district.introduction, history: district.history, famousThings: district.famousThings, culturalHighlights: district.culturalHighlights, coverMediaId: district.coverMediaId, coverAltText: district.coverAltText ?? '', coverCreditName: district.coverCreditName ?? '', coverSourceUrl: district.coverSourceUrl ?? '', coverLicenseName: district.coverLicenseName ?? '', coverLicenseUrl: district.coverLicenseUrl ?? '', sourceUrl: district.sourceUrl ?? '', verificationStatus: district.verificationStatus, publicationState: district.publicationState, active: district.active });
  }

  async function deactivateDistrict(district: District) {
    if (!window.confirm(`Deactivate ${district.name} and hide its places from public pages?`)) return;
    clearStatus();
    try { await jsonResponse(await request(`/admin/districts/${district.id}`, { method: 'DELETE' })); setMessage(`${district.name} deactivated.`); setReload((value) => value + 1); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'District could not be deactivated.'); }
  }

  function addPhotoFiles(files: FileList | null) {
    if (!files) return;
    const additions = Array.from(files).slice(0, Math.max(0, 10 - photoDrafts.length)).map((file) => ({
      key: crypto.randomUUID(), mediaId: null, file, previewUrl: URL.createObjectURL(file), altText: file.name.replace(/\.[^.]+$/, ''),
      creditName: '', sourceUrl: '', licenseName: '', licenseUrl: '',
    }));
    setPhotoDrafts((current) => [...current, ...additions]);
  }

  async function editPlace(summary: PlaceSummary) {
    setBusy(true); clearStatus();
    try {
      const place = await jsonResponse<Place>(await request(`/admin/places/${summary.id}`));
      photoDrafts.forEach((photo) => { if (photo.previewUrl) URL.revokeObjectURL(photo.previewUrl); }); setEditingPlaceId(place.id);
      setPlaceEdit({ districtId: place.districtId, slug: place.slug, name: place.name, category: place.category, summary: place.summary, description: place.description, history: place.history, interestingFacts: place.interestingFacts, address: place.address ?? '', latitude: place.latitude == null ? '' : String(place.latitude), longitude: place.longitude == null ? '' : String(place.longitude), coordinateSourceUrl: place.coordinateSourceUrl ?? '', bestTimeToVisit: place.bestTimeToVisit ?? '', howToReach: place.howToReach ?? '', nearbyAttractions: place.nearbyAttractions, sourceUrl: place.sourceUrl ?? '', verificationStatus: place.verificationStatus, publicationState: place.publicationState, active: place.active });
      setPhotoDrafts(place.photos.map((photo) => ({ key: photo.id, mediaId: photo.mediaId, file: null, previewUrl: null, altText: photo.altText, creditName: photo.creditName ?? '', sourceUrl: photo.sourceUrl ?? '', licenseName: photo.licenseName ?? '', licenseUrl: photo.licenseUrl ?? '' })));
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Place details could not be loaded.'); } finally { setBusy(false); }
  }

  async function savePlace(event: FormEvent) {
    event.preventDefault(); if (!placeEdit) return;
    setBusy(true); clearStatus();
    try {
      const photos = [];
      for (const photo of photoDrafts) {
        const mediaId = photo.mediaId ?? (photo.file ? await uploadPhoto(photo.file) : null);
        if (mediaId) photos.push({ mediaId, altText: photo.altText, creditName: photo.creditName, sourceUrl: photo.sourceUrl, licenseName: photo.licenseName, licenseUrl: photo.licenseUrl });
      }
      const payload = { ...placeEdit, latitude: placeEdit.latitude === '' ? null : Number(placeEdit.latitude), longitude: placeEdit.longitude === '' ? null : Number(placeEdit.longitude), photos };
      const response = await request(editingPlaceId ? `/admin/places/${editingPlaceId}` : '/admin/places', { method: editingPlaceId ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) });
      await jsonResponse<Place>(response); setMessage(editingPlaceId ? 'Place updated.' : 'Place created.'); closeForms(); setReload((value) => value + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Place could not be saved.'); } finally { setBusy(false); }
  }

  async function deactivatePlace(place: PlaceSummary) {
    if (!window.confirm(`Deactivate ${place.name}? It will be hidden from public place listings.`)) return;
    clearStatus();
    try { await jsonResponse(await request(`/admin/places/${place.id}`, { method: 'DELETE' })); setMessage(`${place.name} deactivated.`); setReload((value) => value + 1); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'Place could not be deactivated.'); }
  }

  return <div className="admin-page admin-locations-page">
    <p className="eyebrow">Locations · content management</p><h1>Districts & places.</h1><p className="admin-page__intro">Manage source-linked Uttarakhand profiles and destination records. Public pages only show active, published content.</p>
    {error && <p className="account-error" role="alert">{error}</p>}{message && <p className="account-success" role="status">{message}</p>}
    <div className="admin-location-tabs" role="tablist" aria-label="Location management"><button type="button" role="tab" aria-selected={tab === 'districts'} onClick={() => { setTab('districts'); closeForms(); }}>Districts <span>{districts.length}</span></button><button type="button" role="tab" aria-selected={tab === 'places'} onClick={() => { setTab('places'); closeForms(); }}>Tourist places</button></div>
    {!districtEdit && !placeEdit && <div className="admin-location-tools"><label className="form-field"><span>Search records</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder={tab === 'districts' ? 'Search districts' : 'Search places'} /></label>{tab === 'places' && <><label className="form-field"><span>District</span><select value={placeFilter} onChange={(event) => setPlaceFilter(event.target.value)}><option value="">All districts</option>{districtOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}</select></label><label className="form-field"><span>Category</span><select value={placeCategory} onChange={(event) => setPlaceCategory(event.target.value)}><option value="">All categories</option>{placeCategories.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}</select></label></>}
      <button className="button button--primary" type="button" onClick={() => { clearStatus(); setDistrictEdit(tab === 'districts' ? { ...emptyDistrict } : null); setPlaceEdit(tab === 'places' ? { ...emptyPlace, districtId: districts[0]?.id ?? '' } : null); setEditingDistrictId(null); setEditingPlaceId(null); setPhotoDrafts([]); }}>Add {tab === 'districts' ? 'district' : 'place'}</button></div>}

    {tab === 'districts' && !districtEdit && <div className="admin-location-list">{districts.filter((item) => `${item.name} ${item.slug}`.toLowerCase().includes(search.toLowerCase())).map((district) => <Card className="admin-location-row" key={district.id}><div><span className="eyebrow">{district.publicationState} · {district.verificationStatus}</span><h2>{district.name}</h2><p>{district.placeCount} places · {district.active ? 'Active' : 'Inactive'}{district.demo ? ' · sample record' : ''}</p></div><div className="admin-location-row__actions"><button className="button button--secondary" type="button" onClick={() => void editDistrict(district)}>Edit</button>{district.active && <button className="button button--quiet" type="button" onClick={() => void deactivateDistrict(district)}>Deactivate</button>}</div></Card>)}{districts.length === 0 && <StatePanel kind="empty" title="No districts yet" detail="Create the first district record to begin building Explore Uttarakhand." />}</div>}

    {tab === 'places' && !placeEdit && <div className="admin-location-list">{places.map((place) => <Card className="admin-location-row" key={place.id}><div><span className="eyebrow">{place.districtName} · {place.category}</span><h2>{place.name}</h2><p>{place.summary}{place.demo ? ' · sample record' : ''}</p></div><div className="admin-location-row__actions"><button className="button button--secondary" type="button" onClick={() => void editPlace(place)} disabled={busy}>Edit</button><button className="button button--quiet" type="button" onClick={() => void deactivatePlace(place)}>Deactivate</button></div></Card>)}{places.length === 0 && <StatePanel kind="empty" title="No places match" detail="Create a place or adjust the filters." />}</div>}

    {districtEdit && <DistrictForm draft={districtEdit} setDraft={setDistrictEdit} coverFile={districtCoverFile} setCoverFile={setDistrictCoverFile} busy={busy} editing={Boolean(editingDistrictId)} request={request} onSubmit={saveDistrict} onCancel={closeForms} />}
    {placeEdit && <PlaceForm draft={placeEdit} setDraft={setPlaceEdit} districts={districts} photoDrafts={photoDrafts} setPhotoDrafts={setPhotoDrafts} busy={busy} editing={Boolean(editingPlaceId)} request={request} onFiles={addPhotoFiles} onSubmit={savePlace} onCancel={closeForms} />}
  </div>;
}

function DistrictForm({ draft, setDraft, coverFile, setCoverFile, busy, editing, request, onSubmit, onCancel }: {
  draft: DistrictDraft; setDraft: (value: DistrictDraft) => void; coverFile: File | null; setCoverFile: (file: File | null) => void;
  busy: boolean; editing: boolean; request: (path: string, init?: RequestInit) => Promise<Response>; onSubmit: (event: FormEvent) => void; onCancel: () => void;
}) {
  const [preview, setPreview] = useState('');
  useEffect(() => { if (!coverFile) { setPreview(''); return; } const url = URL.createObjectURL(coverFile); setPreview(url); return () => URL.revokeObjectURL(url); }, [coverFile]);
  const set = (key: keyof DistrictDraft, value: string | boolean | null) => setDraft({ ...draft, [key]: value });
  return <Card className="location-editor-card"><form className="location-editor-form" onSubmit={onSubmit}><div className="location-editor-heading"><div><p className="eyebrow">{editing ? 'Edit district' : 'New district'}</p><h2>{draft.name || 'District details'}</h2></div><button className="button button--quiet" type="button" onClick={onCancel}>Close</button></div>
    <div className="location-form-grid"><Field label="District name" value={draft.name} required onChange={(value) => set('name', value)} /><Field label="URL slug" value={draft.slug} required onChange={(value) => set('slug', value.toLowerCase().replace(/[^a-z0-9-]/g, '-'))} hint="Lowercase letters, numbers and hyphens." /><SelectField label="Verification" value={draft.verificationStatus} onChange={(value) => set('verificationStatus', value)} options={[{ value: 'UNVERIFIED', label: 'Unverified' }, { value: 'NEEDS_REVIEW', label: 'Needs review' }, { value: 'VERIFIED', label: 'Verified' }]} /><SelectField label="Publication" value={draft.publicationState} onChange={(value) => set('publicationState', value)} options={[{ value: 'DRAFT', label: 'Draft' }, { value: 'PUBLISHED', label: 'Published' }]} />
      <TextArea label="Introduction" value={draft.introduction} onChange={(value) => set('introduction', value)} /><TextArea label="History" value={draft.history} onChange={(value) => set('history', value)} /><TextArea label="Famous places & things" value={draft.famousThings} onChange={(value) => set('famousThings', value)} /><TextArea label="Cultural highlights" value={draft.culturalHighlights} onChange={(value) => set('culturalHighlights', value)} /><Field label="District source URL" value={draft.sourceUrl} onChange={(value) => set('sourceUrl', value)} />
    </div>
    <div className="location-upload-row"><label className="form-field"><span>District cover photograph</span><input type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" onChange={(event) => setCoverFile(event.target.files?.[0] ?? null)} /></label>{preview ? <img className="location-upload-preview" src={preview} alt="Selected district cover preview" /> : draft.coverMediaId ? <PrivatePhoto photo={{ id: draft.coverMediaId, mediaId: draft.coverMediaId, imageUrl: `/media/${draft.coverMediaId}`, altText: draft.coverAltText || `${draft.name} cover`, creditName: draft.coverCreditName, sourceUrl: draft.coverSourceUrl, licenseName: draft.coverLicenseName, licenseUrl: draft.coverLicenseUrl }} request={request} /> : null}</div>
    <div className="location-form-grid"><Field label="Image alt text" value={draft.coverAltText} onChange={(value) => set('coverAltText', value)} /><Field label="Photographer / creator" value={draft.coverCreditName} onChange={(value) => set('coverCreditName', value)} /><Field label="Photo source URL" value={draft.coverSourceUrl} onChange={(value) => set('coverSourceUrl', value)} /><Field label="License" value={draft.coverLicenseName} onChange={(value) => set('coverLicenseName', value)} /><Field label="License URL" value={draft.coverLicenseUrl} onChange={(value) => set('coverLicenseUrl', value)} /></div>
    <label className="location-checkbox"><input type="checkbox" checked={draft.active} onChange={(event) => set('active', event.target.checked)} /> Active</label>
    <div className="location-editor-actions"><button className="button button--primary" type="submit" disabled={busy}>{busy ? 'Saving…' : editing ? 'Save district' : 'Create district'}</button><button className="button button--quiet" type="button" onClick={onCancel}>Cancel</button></div>
  </form></Card>;
}

function PlaceForm({ draft, setDraft, districts, photoDrafts, setPhotoDrafts, busy, editing, request, onFiles, onSubmit, onCancel }: {
  draft: PlaceDraft; setDraft: (value: PlaceDraft) => void; districts: District[]; photoDrafts: PhotoDraft[];
  setPhotoDrafts: (value: PhotoDraft[] | ((current: PhotoDraft[]) => PhotoDraft[])) => void; busy: boolean; editing: boolean;
  request: (path: string, init?: RequestInit) => Promise<Response>; onFiles: (files: FileList | null) => void;
  onSubmit: (event: FormEvent) => void; onCancel: () => void;
}) {
  const set = (key: keyof PlaceDraft, value: string | boolean) => setDraft({ ...draft, [key]: value });
  function updatePhoto(key: string, field: keyof PhotoDraft, value: string) { setPhotoDrafts((current) => current.map((photo) => photo.key === key ? { ...photo, [field]: value } : photo)); }
  function removePhoto(key: string) {
    setPhotoDrafts((current) => { const removed = current.find((photo) => photo.key === key); if (removed?.previewUrl) URL.revokeObjectURL(removed.previewUrl); return current.filter((photo) => photo.key !== key); });
  }
  return <Card className="location-editor-card"><form className="location-editor-form" onSubmit={onSubmit}><div className="location-editor-heading"><div><p className="eyebrow">{editing ? 'Edit tourist place' : 'New tourist place'}</p><h2>{draft.name || 'Place details'}</h2></div><button className="button button--quiet" type="button" onClick={onCancel}>Close</button></div>
    <div className="location-form-grid"><SelectField label="District" value={draft.districtId} onChange={(value) => set('districtId', value)} options={districts.filter((district) => district.active || district.id === draft.districtId).map((district) => ({ value: district.id, label: district.name }))} /><Field label="Place name" value={draft.name} required onChange={(value) => set('name', value)} /><Field label="URL slug" value={draft.slug} required onChange={(value) => set('slug', value.toLowerCase().replace(/[^a-z0-9-]/g, '-'))} /><SelectField label="Category" value={draft.category} onChange={(value) => set('category', value)} options={placeCategories.map((category) => ({ value: category.value, label: category.label }))} /><TextArea label="Short description" value={draft.summary} onChange={(value) => set('summary', value)} required /><TextArea label="Description" value={draft.description} onChange={(value) => set('description', value)} /><TextArea label="History" value={draft.history} onChange={(value) => set('history', value)} /><TextArea label="Interesting facts · one per line" value={draft.interestingFacts} onChange={(value) => set('interestingFacts', value)} /><Field label="Address / location" value={draft.address} onChange={(value) => set('address', value)} /><Field label="Latitude" type="number" min="-90" max="90" value={draft.latitude} onChange={(value) => set('latitude', value)} /><Field label="Longitude" type="number" min="-180" max="180" value={draft.longitude} onChange={(value) => set('longitude', value)} /><Field label="Coordinate source URL" value={draft.coordinateSourceUrl} onChange={(value) => set('coordinateSourceUrl', value)} hint="Required when coordinates are entered." /><Field label="Best time to visit" value={draft.bestTimeToVisit} onChange={(value) => set('bestTimeToVisit', value)} /><TextArea label="How to reach" value={draft.howToReach} onChange={(value) => set('howToReach', value)} /><TextArea label="Nearby attractions · one per line" value={draft.nearbyAttractions} onChange={(value) => set('nearbyAttractions', value)} /><Field label="Place source URL" value={draft.sourceUrl} onChange={(value) => set('sourceUrl', value)} /><SelectField label="Verification" value={draft.verificationStatus} onChange={(value) => set('verificationStatus', value)} options={[{ value: 'UNVERIFIED', label: 'Unverified' }, { value: 'NEEDS_REVIEW', label: 'Needs review' }, { value: 'VERIFIED', label: 'Verified' }]} /><SelectField label="Publication" value={draft.publicationState} onChange={(value) => set('publicationState', value)} options={[{ value: 'DRAFT', label: 'Draft' }, { value: 'PUBLISHED', label: 'Published' }]} /></div>
    <section className="admin-photo-editor"><div><p className="eyebrow">Photographs</p><h3>Add and credit up to ten photos.</h3><p>Images upload through the existing private media endpoint. They become public only when attached to a published place.</p></div><label className="form-field"><span>Add photographs</span><input type="file" accept="image/jpeg,image/png,.jpg,.jpeg,.png" multiple onChange={(event) => { onFiles(event.target.files); event.target.value = ''; }} /></label>
      {photoDrafts.length > 0 && <div className="admin-photo-grid">{photoDrafts.map((photo) => <div className="admin-photo-editor__item" key={photo.key}>{photo.previewUrl ? <img src={photo.previewUrl} alt={photo.altText} /> : photo.mediaId ? <PrivatePhoto photo={{ id: photo.key, mediaId: photo.mediaId, imageUrl: `/media/${photo.mediaId}`, altText: photo.altText, creditName: photo.creditName, sourceUrl: photo.sourceUrl, licenseName: photo.licenseName, licenseUrl: photo.licenseUrl }} request={request} /> : null}<Field label="Alt text" value={photo.altText} onChange={(value) => updatePhoto(photo.key, 'altText', value)} /><Field label="Credit name" value={photo.creditName} onChange={(value) => updatePhoto(photo.key, 'creditName', value)} /><Field label="Source URL" value={photo.sourceUrl} onChange={(value) => updatePhoto(photo.key, 'sourceUrl', value)} /><Field label="License" value={photo.licenseName} onChange={(value) => updatePhoto(photo.key, 'licenseName', value)} /><Field label="License URL" value={photo.licenseUrl} onChange={(value) => updatePhoto(photo.key, 'licenseUrl', value)} /><button className="button button--quiet" type="button" onClick={() => removePhoto(photo.key)}>Remove photo</button></div>)}</div>}
    </section>
    <label className="location-checkbox"><input type="checkbox" checked={draft.active} onChange={(event) => set('active', event.target.checked)} /> Active</label>
    <div className="location-editor-actions"><button className="button button--primary" type="submit" disabled={busy || !districts.length}>{busy ? 'Saving…' : editing ? 'Save place' : 'Create place'}</button><button className="button button--quiet" type="button" onClick={onCancel}>Cancel</button></div>
  </form></Card>;
}
