import { useEffect, useState, type FormEvent } from 'react';
import { useAuth } from '../auth/AuthContext';
import Button from '../components/ui/Button';
import Card from '../components/ui/Card';
import StatePanel from '../components/ui/StatePanel';
import type { CommunityCategory } from '../community/types';

async function read<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => ({})) as { message?: string };
  if (!response.ok) throw new Error(body.message ?? `Request failed (${response.status}).`);
  return body as T;
}

export default function AdminCommunityCategoriesPage() {
  const { request } = useAuth();
  const [items, setItems] = useState<CommunityCategory[]>([]);
  const [editing, setEditing] = useState<string | null>(null);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [displayOrder, setDisplayOrder] = useState('0');
  const [active, setActive] = useState(true);
  const [reload, setReload] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    let current = true;
    void request('/admin/community/categories').then(read<CommunityCategory[]>)
      .then((value) => { if (current) setItems(value); })
      .catch((reason) => { if (current) setError(reason instanceof Error ? reason.message : 'Categories could not be loaded.'); });
    return () => { current = false; };
  }, [request, reload]);

  function reset() { setEditing(null); setName(''); setDescription(''); setDisplayOrder('0'); setActive(true); }
  function edit(item: CommunityCategory) { setEditing(item.id); setName(item.name); setDescription(item.description); setDisplayOrder(String(item.displayOrder)); setActive(item.active); setError(''); setNotice(''); }
  async function save(event: FormEvent) {
    event.preventDefault(); setBusy(true); setError(''); setNotice('');
    try {
      const response = await request(editing ? `/admin/community/categories/${editing}` : '/admin/community/categories', {
        method: editing ? 'PUT' : 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name, description, displayOrder: Number(displayOrder || 0), active }),
      });
      await read(response); reset(); setNotice('Category saved.'); setReload((value) => value + 1);
    } catch (reason) { setError(reason instanceof Error ? reason.message : 'Category could not be saved.'); }
    finally { setBusy(false); }
  }
  async function deactivate(item: CommunityCategory) {
    if (!window.confirm(`Deactivate “${item.name}”? Existing submissions stay intact.`)) return;
    setBusy(true); setError(''); setNotice('');
    try { await read(await request(`/admin/community/categories/${item.id}`, { method: 'DELETE' })); setNotice('Category deactivated.'); setReload((value) => value + 1); if (editing === item.id) reset(); }
    catch (reason) { setError(reason instanceof Error ? reason.message : 'Category could not be deactivated.'); }
    finally { setBusy(false); }
  }

  return <div className="admin-page community-category-admin"><p className="eyebrow">Admin desk · Pahadi Rang</p><h1>Gallery categories.</h1><p className="admin-page__intro">Names are enough. PahadiKa creates category links automatically.</p>
    {error && <StatePanel kind="error" title="Category action failed" detail={error} />}{notice && <p className="community-notice" role="status">{notice}</p>}
    <div className="community-category-admin__layout"><Card><div className="community-category-admin__heading"><h2>Categories</h2><Button onClick={reset}>Add category</Button></div>{items.length ? <ul className="community-category-admin__list">{items.map((item) => <li key={item.id}><div><strong>{item.name}</strong><small>{item.active ? 'Active' : 'Inactive'}</small></div><div><Button variant="secondary" onClick={() => edit(item)}>Edit</Button>{item.active && <Button variant="quiet" onClick={() => void deactivate(item)}>Deactivate</Button>}</div></li>)}</ul> : <StatePanel kind="empty" title="No categories yet" detail="Add a category to make it available on community submissions." />}</Card>
      <Card><form className="community-category-admin__form" onSubmit={(event) => void save(event)}><h2>{editing ? 'Edit category' : 'New category'}</h2><label className="form-field"><span>Category name</span><input required maxLength={140} value={name} onChange={(event) => setName(event.target.value)} /></label><label className="form-field"><span>Description (optional)</span><textarea rows={3} maxLength={800} value={description} onChange={(event) => setDescription(event.target.value)} /></label><label className="form-field"><span>Display order</span><input type="number" min="0" value={displayOrder} onChange={(event) => setDisplayOrder(event.target.value)} /></label><label className="community-consent"><input type="checkbox" checked={active} onChange={(event) => setActive(event.target.checked)} /><span>Available to contributors</span></label><div className="community-category-admin__actions"><Button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save category'}</Button><Button type="button" variant="quiet" disabled={busy} onClick={reset}>Clear</Button></div></form></Card>
    </div>
  </div>;
}
