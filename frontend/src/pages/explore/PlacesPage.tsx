import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { fetchApiJson } from '../../locations/api';
import StatePanel from '../../components/ui/StatePanel';
import { placeCategories, type District, type PageResponse, type PlaceSummary } from '../../locations/types';
import { PlaceCard } from './LocationCards';

export default function PlacesPage({ hiddenOnly = false }: { hiddenOnly?: boolean }) {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState(() => new URLSearchParams(window.location.search).get('category') ?? '');
  const [district, setDistrict] = useState('');
  const [page, setPage] = useState(0);
  const [places, setPlaces] = useState<PageResponse<PlaceSummary> | null>(null);
  const [districts, setDistricts] = useState<District[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [districtError, setDistrictError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void fetchApiJson<PageResponse<District>>('/districts?page=0&size=50', { signal: controller.signal })
      .then((payload) => setDistricts(payload.items))
      .catch((reason) => { if (!controller.signal.aborted) setDistrictError(reason instanceof Error ? reason.message : 'Districts could not be loaded.'); });
    return () => controller.abort();
  }, []);
  useEffect(() => {
    const controller = new AbortController(); const params = new URLSearchParams({ page: String(page), size: '12' });
    if (hiddenOnly) params.set('hidden', 'true');
    if (search.trim()) params.set('search', search.trim()); if (category) params.set('category', category); if (district) params.set('district', district);
    setLoading(true);
    setError('');
    void fetchApiJson<PageResponse<PlaceSummary>>(`/places?${params}`, { signal: controller.signal })
      .then((result) => { setPlaces(result); setError(''); })
      .catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Tourist places could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [search, category, district, page, hiddenOnly]);
  function resetFilters() { setSearch(''); setCategory(''); setDistrict(''); setPage(0); }

  return <div className="page page--explore">
    <div className="page-heading"><p className="eyebrow">{hiddenOnly ? 'Explore Uttarakhand · Hidden Places' : 'A place in every direction'}</p><h1>{hiddenOnly ? <>Find a quieter<br /><em>corner.</em></> : <>Find a place<br /><em>to follow.</em></>}</h1><p>{hiddenOnly ? 'Discover published places selected for the Hidden Places collection.' : 'Search the published destination records across Uttarakhand’s districts.'}</p></div>
    <div className="location-breadcrumb"><Link to="/explore">Explore Uttarakhand</Link><span aria-hidden="true">/</span><span>{hiddenOnly ? 'Hidden Places' : 'All places'}</span></div>
    <section className="location-section">
      <div className="section-heading"><div><p className="eyebrow">{hiddenOnly ? 'Hidden Places' : 'Tourist places'}</p><h2>{hiddenOnly ? 'Places worth finding.' : 'Browse by name, district or kind.'}</h2></div></div>
      <div className="location-toolbar location-toolbar--filters">
        <label className="form-field"><span>Search places</span><input value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} placeholder="A temple, lake or destination" /></label>
        <label className="form-field"><span>District</span><select value={district} onChange={(event) => { setDistrict(event.target.value); setPage(0); }}><option value="">All districts</option>{districts.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select></label>
        <label className="form-field"><span>Category</span><select value={category} onChange={(event) => { setCategory(event.target.value); setPage(0); }}><option value="">All categories</option><option value="TREKKING,ADVENTURE">Trekking & adventure</option>{placeCategories.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</select></label>
        <button className="button button--quiet location-toolbar__reset" type="button" onClick={resetFilters}>Clear filters</button>
      </div>
      {districtError && <StatePanel kind="error" title="District filter unavailable" detail={districtError} />}
      {error && <StatePanel kind="error" title="Places unavailable" detail={error} />}
      {loading && <StatePanel kind="loading" title="Loading places" detail="Reading published destination records." />}
      {!loading && !error && places?.items.length === 0 && <StatePanel kind="empty" title="No places match" detail="Change the search or filters to see more destinations." />}
      {!loading && !error && !!places?.items.length && <><div className="location-grid">{places.items.map((item) => <PlaceCard key={item.id} place={item} />)}</div><Pagination page={page} totalPages={places.totalPages} onChange={setPage} /></>}
    </section>
  </div>;
}

export function Pagination({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null;
  return <nav className="location-pagination" aria-label="Results pages"><button type="button" disabled={page === 0} onClick={() => onChange(page - 1)}>← Previous</button><span>Page {page + 1} of {totalPages}</span><button type="button" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>Next →</button></nav>;
}
