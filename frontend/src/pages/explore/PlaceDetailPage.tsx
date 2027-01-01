import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { useAuth } from '../../auth/AuthContext';
import { fetchApiJson } from '../../locations/api';
import { apiUrl } from '../../auth/AuthContext';
import Card from '../../components/ui/Card';
import StatePanel from '../../components/ui/StatePanel';
import WishlistToggle from '../../components/WishlistToggle';
import { CommunityLikeActions, SubmissionEditor } from '../../community/CommunityPages';
import LikeButton from '../../components/LikeButton';
import type { GalleryItem, PageResponse as CommunityPage } from '../../community/types';
import { categoryLabel, type Place, verificationLabel } from '../../locations/types';
import LocationMap from './LocationMap';
import { LocationImage } from './LocationCards';

function InfoBlock({ title, children }: { title: string; children: string }) {
  return <div className="place-info-block"><span>{title}</span><p>{children || 'Not yet verified.'}</p></div>;
}

export default function PlaceDetailPage() {
  const { placeSlug = '' } = useParams();
  const { user, ready } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [experienceReload, setExperienceReload] = useState(0);
  const [place, setPlace] = useState<Place | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [experiences, setExperiences] = useState<CommunityPage<GalleryItem> | null>(null);
  const [experienceError, setExperienceError] = useState('');
  const [experienceSort, setExperienceSort] = useState<'LATEST' | 'MOST_LIKED'>('LATEST');
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('');
    void fetchApiJson<Place>(`/places/${encodeURIComponent(placeSlug)}`, { signal: controller.signal })
      .then(setPlace)
      .catch((reason) => { if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : 'This place could not be loaded.'); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [placeSlug]);
  const requestedContribution = searchParams.get('contribute');
  const selectedContribution = requestedContribution === 'PHOTO' || requestedContribution === 'VIDEO' || requestedContribution === 'EXPERIENCE'
    ? requestedContribution : null;
  function selectContribution(type: 'PHOTO' | 'VIDEO' | 'EXPERIENCE') {
    setSearchParams((current) => { const next = new URLSearchParams(current); next.set('contribute', type); return next; }, { replace: true });
  }
  function closeContribution() {
    setSearchParams((current) => { const next = new URLSearchParams(current); next.delete('contribute'); return next; }, { replace: true });
  }
  useEffect(() => {
    const controller = new AbortController();
    void fetchApiJson<CommunityPage<GalleryItem>>(`/community/places/${encodeURIComponent(placeSlug)}/experiences?size=8&sort=${experienceSort}`, { signal: controller.signal })
      .then(setExperiences)
      .catch((reason) => { if (!controller.signal.aborted) setExperienceError(reason instanceof Error ? reason.message : 'Visitor experiences could not be loaded.'); });
    return () => controller.abort();
  }, [placeSlug, experienceReload, experienceSort]);
  if (loading) return <div className="page"><StatePanel kind="loading" title="Opening the place" detail="Loading the destination record." /></div>;
  if (error || !place) return <div className="page"><StatePanel kind="error" title="Place unavailable" detail={error || 'This place could not be found.'} /></div>;
  const facts = place.interestingFacts.split('\n').map((fact) => fact.trim()).filter(Boolean);
  return <div className="page page--explore place-detail-page">
    <div className="location-breadcrumb"><Link to="/explore">Explore Uttarakhand</Link><span aria-hidden="true">/</span><Link to={`/explore/${place.districtSlug}`}>{place.districtName}</Link><span aria-hidden="true">/</span><span>{place.name}</span></div>
    <section className="place-detail-heading"><div><p className="eyebrow">{place.districtName} · {categoryLabel(place.category)}</p><h1>{place.name}<br /><em>in {place.districtName}.</em></h1><p>{place.summary}</p><div className="place-detail-heading__badges"><span className={`verification-badge verification-badge--${place.verificationStatus.toLowerCase().replace('_', '-')}`}>{verificationLabel(place.verificationStatus)}</span>{place.demo && <span className="demo-pill">Sample destination</span>}</div></div><div className="place-detail-heading__actions"><LikeButton contentType="PLACE" id={place.id} /><WishlistToggle type="PLACE" id={place.id} /><Link className="button button--secondary" to={`/explore/${place.districtSlug}`}>About {place.districtName}</Link></div></section>
    {place.photos.length > 0 && <section className="place-photo-gallery" aria-label={`${place.name} photographs`}>{place.photos.map((photo) => <figure key={photo.id}><LocationImage src={photo.imageUrl} imageClassName="place-photo-gallery__image" alt={photo.altText} fallback="Photo unavailable" />{(photo.creditName || photo.licenseName) && <figcaption>{photo.creditName && photo.sourceUrl ? <a href={photo.sourceUrl} target="_blank" rel="noreferrer">Photo: {photo.creditName}</a> : photo.creditName}{photo.licenseName && <> · {photo.licenseUrl ? <a href={photo.licenseUrl} target="_blank" rel="noreferrer">{photo.licenseName}</a> : photo.licenseName}</>}</figcaption>}</figure>)}</section>}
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
    <section className="place-experiences" aria-labelledby="place-experiences-title">
      <div className="section-heading"><div><p className="eyebrow">Visitor experiences</p><h2 id="place-experiences-title">What visitors shared.</h2></div><label className="place-experience-sort"><span>Sort</span><select value={experienceSort} onChange={(event) => setExperienceSort(event.target.value as 'LATEST' | 'MOST_LIKED')}><option value="LATEST">Latest</option><option value="MOST_LIKED">Most liked</option></select></label></div>
      {experienceError && <StatePanel kind="error" title="Experiences unavailable" detail={experienceError} />}
      {experiences?.items.length ? <div className="community-gallery-grid">{experiences.items.map((item) => <Card className="community-card community-experience-card" key={item.id}>
        <Link to={`/explore/places/${placeSlug}/experiences/${item.id}`} className="community-experience-card__link">
          {item.mediaId && item.mediaUrl ? item.mediaType === 'VIDEO'
            ? <video className="community-card__media" preload="metadata" src={apiUrl(item.mediaUrl)} aria-label={item.title} />
            : item.mediaType === 'PHOTO' ? <img className="community-card__media" src={apiUrl(item.mediaUrl)} alt={item.title} loading="lazy" />
              : item.mediaType === 'AUDIO' ? <div className="community-experience-card__audio"><span>Audio experience</span><audio controls preload="metadata" src={apiUrl(item.mediaUrl)} aria-label={item.title} /></div>
                : <div className="community-media-placeholder">Written experience</div>
            : <div className="community-media-placeholder">Written experience</div>}
          <div className="community-card__body"><span className="eyebrow">{item.locationName || place.name} · Shared by {item.contributorDisplayName}</span><h3>{item.title}</h3><p className="community-experience-card__preview">{item.description}</p><small>{new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(item.publishedAt))} · Read experience</small></div>
        </Link>
        <CommunityLikeActions item={item} />
      </Card>)}</div> : !experienceError && experiences && <p className="community-muted">No visitor experiences have been published for this place yet.</p>}
      <div className="place-experience-share"><div><p className="eyebrow">Share your experience</p><h3>Add a moment from {place.name}.</h3><p>Photos, videos, and written experiences are reviewed before they appear here.</p></div>
        <div className="place-experience-share__actions" aria-label="Choose a contribution type"><button type="button" className="button button--secondary" aria-pressed={selectedContribution === 'PHOTO'} onClick={() => selectContribution('PHOTO')}>Add Photos</button><button type="button" className="button button--secondary" aria-pressed={selectedContribution === 'VIDEO'} onClick={() => selectContribution('VIDEO')}>Add Videos</button><button type="button" className="button button--primary" aria-pressed={selectedContribution === 'EXPERIENCE'} onClick={() => selectContribution('EXPERIENCE')}>Write an Experience</button></div>
      </div>
      {selectedContribution && <Card className="place-experience-editor"><div className="place-experience-editor__heading"><div><p className="eyebrow">{selectedContribution === 'PHOTO' ? 'Add photos' : selectedContribution === 'VIDEO' ? 'Add videos' : 'Write an experience'}</p><h3>Share with the {place.name} community.</h3></div><button type="button" className="place-experience-editor__close" onClick={closeContribution} aria-label="Close contribution form">Close</button></div>
        {!ready ? <StatePanel kind="loading" title="Checking your session" /> : !user ? <p className="community-muted">Sign in to send a contribution for review. <Link to={`/login?returnTo=${encodeURIComponent(`/explore/${placeSlug}?contribute=${selectedContribution}`)}`}>Sign in</Link></p> : <SubmissionEditor key={`${place.id}:${selectedContribution}`} initialType={selectedContribution} presetDistrictId={place.districtId} presetLocationId={place.id} contextualPlace placeName={place.name} onSubmitted={() => setExperienceReload((value) => value + 1)} />}
      </Card>}
    </section>
  </div>;
}
