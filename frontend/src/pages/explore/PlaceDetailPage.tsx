import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router';
import { apiUrl } from '../../auth/AuthContext';
import Card from '../../components/ui/Card';
import StatePanel from '../../components/ui/StatePanel';
import { categoryLabel, type Place, verificationLabel } from '../../locations/types';
import LocationMap from './LocationMap';

function InfoBlock({ title, children }: { title: string; children: string }) {
  return <div className="place-info-block"><span>{title}</span><p>{children || 'Not yet verified.'}</p></div>;
}

export default function PlaceDetailPage() {
  const { placeSlug = '' } = useParams();
  const [place, setPlace] = useState<Place | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  useEffect(() => {
    const controller = new AbortController(); setLoading(true);
    void fetch(apiUrl(`/places/${encodeURIComponent(placeSlug)}`), { signal: controller.signal })
      .then(async (response) => { if (!response.ok) throw new Error('This place could not be found.'); return await response.json() as Place; })
      .then(setPlace)
      .catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'This place could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [placeSlug]);
  if (loading) return <div className="page"><StatePanel kind="loading" title="Opening the place" detail="Loading the destination record." /></div>;
  if (error || !place) return <div className="page"><StatePanel kind="error" title="Place unavailable" detail={error || 'This place could not be found.'} /></div>;
  const facts = place.interestingFacts.split('\n').map((fact) => fact.trim()).filter(Boolean);
  return <div className="page page--explore place-detail-page">
    <div className="location-breadcrumb"><Link to="/explore">Explore Uttarakhand</Link><span aria-hidden="true">/</span><Link to={`/explore/${place.districtSlug}`}>{place.districtName}</Link><span aria-hidden="true">/</span><span>{place.name}</span></div>
    <section className="place-detail-heading"><div><p className="eyebrow">{place.districtName} · {categoryLabel(place.category)}</p><h1>{place.name}<br /><em>in {place.districtName}.</em></h1><p>{place.summary}</p><div className="place-detail-heading__badges"><span className={`verification-badge verification-badge--${place.verificationStatus.toLowerCase().replace('_', '-')}`}>{verificationLabel(place.verificationStatus)}</span>{place.demo && <span className="demo-pill">Sample destination</span>}</div></div><Link className="button button--secondary" to={`/explore/${place.districtSlug}`}>About {place.districtName}</Link></section>
    {place.photos.length > 0 && <section className="place-photo-gallery" aria-label={`${place.name} photographs`}>{place.photos.map((photo) => <figure key={photo.id}><img src={apiUrl(photo.imageUrl)} alt={photo.altText} />{(photo.creditName || photo.licenseName) && <figcaption>{photo.creditName && photo.sourceUrl ? <a href={photo.sourceUrl} target="_blank" rel="noreferrer">Photo: {photo.creditName}</a> : photo.creditName}{photo.licenseName && <> · {photo.licenseUrl ? <a href={photo.licenseUrl} target="_blank" rel="noreferrer">{photo.licenseName}</a> : photo.licenseName}</>}</figcaption>}</figure>)}</section>}
    <div className="place-detail-columns">
      <div className="place-detail-main">
        <Card className="place-story-card"><p className="eyebrow">About this place</p><h2>What the source record says.</h2><p>{place.description || 'A detailed description is awaiting verification.'}</p>{place.sourceUrl && <a className="inline-link" href={place.sourceUrl} target="_blank" rel="noreferrer">Open source record <span aria-hidden="true">↗</span></a>}</Card>
        <Card className="place-story-card" tone="tinted"><p className="eyebrow">History</p><h2>Historical notes.</h2><p>{place.history || 'Historical details are not yet verified.'}</p></Card>
        <Card className="place-story-card"><p className="eyebrow">Interesting facts</p><h2>Notes for the curious.</h2>{facts.length ? <ul className="place-facts">{facts.map((fact, index) => <li key={`${index}-${fact}`}>{fact}</li>)}</ul> : <p>Interesting facts are awaiting a verified local source.</p>}</Card>
        <Card className="place-story-card place-map-card"><p className="eyebrow">Find the location</p><h2>Map & directions.</h2><LocationMap name={place.name} latitude={place.latitude} longitude={place.longitude} coordinateSourceUrl={place.coordinateSourceUrl} /></Card>
      </div>
      <aside className="place-detail-aside">
        <Card className="place-info-card"><p className="eyebrow">Plan with verified details</p><InfoBlock title="Address / area" children={place.address ?? ''} /><InfoBlock title="Best time to visit" children={place.bestTimeToVisit ?? ''} /><InfoBlock title="How to reach" children={place.howToReach ?? ''} /><InfoBlock title="Nearby attractions" children={place.nearbyAttractions} /></Card>
        <Card className="place-info-card place-info-card--district" tone="tinted"><p className="eyebrow">District connection</p><h2>{place.districtName}</h2><p>Explore the district profile and its other published place records.</p><Link className="inline-link" to={`/explore/${place.districtSlug}`}>View district <span aria-hidden="true">↗</span></Link></Card>
      </aside>
    </div>
    {place.demo && <div className="district-related__note"><span aria-hidden="true">✳</span><p>This is sample content drawn from the linked source. Travel guidance and historical details remain unverified and are not presented as facts.</p></div>}
  </div>;
}
