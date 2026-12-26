import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { apiUrl } from '../../auth/AuthContext';
import StatePanel from '../../components/ui/StatePanel';
import type { District, PageResponse } from '../../locations/types';
import { DistrictCard } from './LocationCards';

export default function ExplorePage() {
  const [search, setSearch] = useState('');
  const [districts, setDistricts] = useState<District[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (search.trim()) params.set('search', search.trim());
    setLoading(true);
    void fetch(apiUrl(`/districts?${params}`), { signal: controller.signal })
      .then(async (response) => { if (!response.ok) throw new Error('Districts could not be loaded.'); return await response.json() as PageResponse<District>; })
      .then((result) => { setDistricts(result.items); setError(''); })
      .catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'Districts could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [search]);

  return <div className="page page--explore">
    <section className="explore-hero">
      <div><p className="eyebrow">Places & districts</p><h1>Uttarakhand,<br /><em>district by district.</em></h1><p>Begin with a district, then follow its places, landscapes and local stories.</p><Link className="button button--light" to="/explore/places">Browse all places <span className="button__arrow" aria-hidden="true">↗</span></Link></div>
      <div className="explore-hero__seal" aria-hidden="true"><span>उत्तराखण्ड</span><strong>13</strong><span>districts</span></div>
    </section>
    <section className="location-section" aria-labelledby="district-list-title">
      <div className="section-heading"><div><p className="eyebrow">Find your district</p><h2 id="district-list-title">Thirteen ways into the hills.</h2></div><p className="section-heading__aside">Search by name and explore every district’s current place records.</p></div>
      <div className="location-toolbar"><label className="form-field"><span>Search districts</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Try Almora or Tehri Garhwal" /></label><span className="location-toolbar__count">{districts.length} districts</span></div>
      {error && <StatePanel kind="error" title="Districts unavailable" detail={error} />}
      {loading && <StatePanel kind="loading" title="Gathering districts" detail="Loading district records from the PahadiKa API." />}
      {!loading && !error && districts.length === 0 && <StatePanel kind="empty" title="No districts found" detail="Try another search term." />}
      {!loading && !error && districts.length > 0 && <div className="location-grid location-grid--districts">{districts.map((district) => <DistrictCard key={district.id} district={district} />)}</div>}
    </section>
  </div>;
}
