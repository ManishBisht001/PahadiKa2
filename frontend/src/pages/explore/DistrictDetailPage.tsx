import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { fetchApiJson } from '../../locations/api';
import Card from '../../components/ui/Card';
import StatePanel from '../../components/ui/StatePanel';
import { placeCategories, type District, type PageResponse, type PlaceSummary } from '../../locations/types';
import { LocationImage, PlaceCard } from './LocationCards';
import { Pagination } from './PlacesPage';

export default function DistrictDetailPage() {
  const { districtSlug = '' } = useParams();
  const [district, setDistrict] = useState<District | null>(null);
  const [places, setPlaces] = useState<PageResponse<PlaceSummary> | null>(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [placeLoading, setPlaceLoading] = useState(true);
  const [placeError, setPlaceError] = useState('');
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('');
    void fetchApiJson<District>(`/districts/${encodeURIComponent(districtSlug)}`, { signal: controller.signal })
      .then(setDistrict)
      .catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'This district could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [districtSlug]);
  useEffect(() => {
    const controller = new AbortController(); const params = new URLSearchParams({ page: String(page), size: '12' });
    if (search.trim()) params.set('search', search.trim()); if (category) params.set('category', category);
    setPlaceLoading(true); setPlaceError('');
    void fetchApiJson<PageResponse<PlaceSummary>>(`/districts/${encodeURIComponent(districtSlug)}/places?${params}`, { signal: controller.signal })
      .then(setPlaces)
      .catch((reason) => { if (!controller.signal.aborted) { setPlaces(null); setPlaceError(reason instanceof Error ? reason.message : 'Places for this district could not be loaded.'); } })
      .finally(() => { if (!controller.signal.aborted) setPlaceLoading(false); });
    return () => controller.abort();
  }, [districtSlug, search, category, page]);

  if (loading) return <div className="page"><StatePanel kind="loading" title="Opening the district" detail="Loading the district profile from the PahadiKa API." /></div>;
  if (error || !district) return <div className="page"><StatePanel kind="error" title="District unavailable" detail={error || 'This district could not be found.'} /></div>;
  return <div className="page page--explore">
    <div className="location-breadcrumb"><Link to="/explore">Explore Uttarakhand</Link><span aria-hidden="true">/</span><span>{district.name}</span></div>
    <section className="district-hero">
      <LocationImage src={district.coverImageUrl} imageClassName="district-hero__image" alt={district.coverAltText ?? `Illustrative Uttarakhand photograph for ${district.name}`} fallback="✳" loading="eager" />
      <div className="district-hero__content"><p className="eyebrow">District profile · {district.placeCount} published {district.placeCount === 1 ? 'place' : 'places'}</p><h1>{district.name}<br /><em>in Uttarakhand.</em></h1><p>{district.introduction}</p><span className={`verification-badge verification-badge--${district.verificationStatus.toLowerCase().replace('_', '-')}`}>{district.verificationStatus === 'VERIFIED' ? 'Verified profile' : 'Demo content · review needed'}</span></div>
      {district.coverCreditName && district.coverSourceUrl && <p className="district-hero__credit">Temporary demo photo · <a href={district.coverSourceUrl} target="_blank" rel="noreferrer">{district.coverCreditName}</a>{district.coverLicenseName && ` · ${district.coverLicenseName}`}</p>}
    </section>
    <section className="district-story-grid" aria-label={`${district.name} district information`}>
      <Card className="district-story-card"><p className="eyebrow">About the district</p><h2>A profile taking shape.</h2><p>{district.introduction}</p><p className="district-story-card__source">District notes are marked by the current verification status. <a href={district.sourceUrl ?? '#district-places'}>{district.sourceUrl ? 'Open source record ↗' : 'Browse place records ↓'}</a></p></Card>
      <Card className="district-story-card" tone="tinted"><p className="eyebrow">History</p><h2>Shared with care.</h2><p>{district.history || 'Historical details are not yet verified.'}</p><p className="district-story-card__source">Local history will be published after source review.</p></Card>
      <Card className="district-story-card"><p className="eyebrow">Famous places & things</p><h2>Start with a place.</h2><p>{district.famousThings || 'Destination notes are being prepared for review.'}</p><Link className="inline-link" to="#district-places">See places <span aria-hidden="true">↓</span></Link></Card>
      <Card className="district-story-card district-story-card--culture" tone="tinted"><p className="eyebrow">Culture & local specialties</p><h2>Community notes belong here.</h2><p>{district.culturalHighlights || 'Cultural highlights and local specialties are awaiting review with district contributors.'}</p></Card>
    </section>
    <section className="location-section district-places" id="district-places" aria-labelledby="district-places-title">
      <div className="section-heading"><div><p className="eyebrow">Explore {district.name}</p><h2 id="district-places-title">Places connected to this district.</h2></div><Link className="inline-link" to="/explore/places">All places <span aria-hidden="true">↗</span></Link></div>
      <div className="location-toolbar location-toolbar--filters"><label className="form-field"><span>Search places</span><input value={search} onChange={(event) => { setSearch(event.target.value); setPage(0); }} placeholder="Search this district" /></label><label className="form-field"><span>Category</span><select value={category} onChange={(event) => { setCategory(event.target.value); setPage(0); }}><option value="">All categories</option>{placeCategories.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</select></label></div>
      {placeLoading && <StatePanel kind="loading" title="Loading places" detail="Reading published destination records for this district." />}
      {placeError && <StatePanel kind="error" title="District places unavailable" detail={placeError} />}
      {!placeLoading && !placeError && !places?.items.length && <StatePanel kind="empty" title="No places match" detail="Try another search or category." />}
      {!placeLoading && !!places?.items.length && <><div className="location-grid">{places.items.map((place) => <PlaceCard key={place.id} place={place} />)}</div><Pagination page={page} totalPages={places.totalPages} onChange={setPage} /></>}
    </section>
    <section className="district-related" aria-label="More districts"><div className="section-heading"><div><p className="eyebrow">Keep exploring</p><h2>There are more districts to know.</h2></div><Link className="inline-link" to="/explore">See all districts <span aria-hidden="true">↗</span></Link></div><div className="district-related__note"><span aria-hidden="true">✳</span><p>District and place notes with “review needed” labels are temporary examples. Source records are available on each destination profile.</p></div></section>
  </div>;
}
