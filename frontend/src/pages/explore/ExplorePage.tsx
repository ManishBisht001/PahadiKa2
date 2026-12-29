import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import StatePanel from '../../components/ui/StatePanel';
import { fetchApiJson } from '../../locations/api';
import type { District, PageResponse, PlaceSummary } from '../../locations/types';
import { apiUrl } from '../../auth/AuthContext';
import { DistrictCard, LocationImage, PlaceCard } from './LocationCards';

interface HeroSlide {
  id: string;
  eyebrow: string;
  title: string;
  description: string;
  alt: string;
  photographer: string;
  sourceUrl: string;
  license: string;
  licenseUrl: string;
  imageUrl: string;
}

const experiences = [
  { category: 'TEMPLE', number: '01', mark: 'ॐ', title: 'Temples & spiritual places', description: 'Sacred spaces, pilgrimage routes and places of quiet reflection.' },
  { category: 'LAKE', number: '02', mark: '≈', title: 'Lakes & waterfalls', description: 'Follow the water from high mountain lakes to river valleys.' },
  { category: 'TREKKING,ADVENTURE', number: '03', mark: '⌁', title: 'Trekking & adventure', description: 'Find trailheads, high country and journeys through the hills.' },
  { category: 'NATURE', number: '04', mark: '✳', title: 'Nature & wildlife', description: 'Explore forests, alpine landscapes and the living wild.' },
  { category: 'HERITAGE', number: '05', mark: '⌂', title: 'Heritage & culture', description: 'Discover architecture, local histories and cultural landmarks.' },
] as const;

export default function ExplorePage() {
  const [search, setSearch] = useState('');
  const [districts, setDistricts] = useState<District[]>([]);
  const [districtLoading, setDistrictLoading] = useState(true);
  const [districtError, setDistrictError] = useState('');
  const [places, setPlaces] = useState<PlaceSummary[]>([]);
  const [placesLoading, setPlacesLoading] = useState(true);
  const [placesError, setPlacesError] = useState('');
  const [slides, setSlides] = useState<HeroSlide[]>([]);
  const [photosLoading, setPhotosLoading] = useState(true);
  const [photosError, setPhotosError] = useState('');
  const [heroImageFailed, setHeroImageFailed] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    const params = new URLSearchParams({ page: '0', size: '50' });
    if (search.trim()) params.set('search', search.trim());
    setDistrictLoading(true);
    setDistrictError('');
    void fetchApiJson<PageResponse<District>>(`/districts?${params}`, { signal: controller.signal })
      .then((result) => setDistricts(result.items))
      .catch((reason) => {
        if (!controller.signal.aborted) {
          setDistricts([]);
          setDistrictError(reason instanceof Error ? reason.message : 'Districts could not be loaded.');
        }
      })
      .finally(() => { if (!controller.signal.aborted) setDistrictLoading(false); });
    return () => controller.abort();
  }, [search]);

  useEffect(() => {
    const placesController = new AbortController();
    const photosController = new AbortController();
    setPlacesLoading(true);
    setPhotosLoading(true);
    void fetchApiJson<PageResponse<PlaceSummary>>('/places?page=0&size=4', { signal: placesController.signal })
      .then((result) => setPlaces(result.items))
      .catch((reason) => {
        if (!placesController.signal.aborted) {
          setPlaces([]);
          setPlacesError(reason instanceof Error ? reason.message : 'Destinations could not be loaded.');
        }
      })
      .finally(() => { if (!placesController.signal.aborted) setPlacesLoading(false); });
    void fetchApiJson<HeroSlide[]>('/homepage/hero-slides', { signal: photosController.signal })
      .then(setSlides)
      .catch((reason) => {
        if (!photosController.signal.aborted) {
          setSlides([]);
          setPhotosError(reason instanceof Error ? reason.message : 'Uttarakhand photographs could not be loaded.');
        }
      })
      .finally(() => { if (!photosController.signal.aborted) setPhotosLoading(false); });
    return () => { placesController.abort(); photosController.abort(); };
  }, []);

  const hero = slides[0];
  useEffect(() => setHeroImageFailed(false), [hero?.imageUrl]);

  return <div className="page page--explore explore-landing">
    <section className="explore-hero explore-hero--photo" aria-labelledby="explore-title">
      {hero && !heroImageFailed && <img className="explore-hero__photo" src={apiUrl(hero.imageUrl)} alt={hero.alt} fetchPriority="high" onError={() => setHeroImageFailed(true)} />}
      <div className="explore-hero__shade" aria-hidden="true" />
      <div className="explore-hero__copy">
        <p className="eyebrow">A journey through the hills</p>
        <h1 id="explore-title">Discover the Soul<br /><em>of Uttarakhand</em></h1>
        <p>Find your way through mountain horizons, sacred places, clear lakes, village life and the living heritage of the Himalaya.</p>
        <div className="explore-hero__actions">
          <a className="button button--light" href="#popular-destinations">Explore destinations <span className="button__arrow" aria-hidden="true">↗</span></a>
          <a className="explore-hero__secondary" href="#districts">Meet the 13 districts <span aria-hidden="true">↓</span></a>
          <Link className="explore-hero__secondary" to="/explore/hidden-places">Discover Hidden Places <span aria-hidden="true">↗</span></Link>
        </div>
      </div>
      <div className="explore-hero__signature"><span>उत्तराखण्ड</span><strong>13</strong><span>districts to discover</span></div>
      {hero && <p className="explore-hero__credit">Photo: <a href={hero.sourceUrl} target="_blank" rel="noreferrer">{hero.photographer}</a> · <a href={hero.licenseUrl} target="_blank" rel="noreferrer">{hero.license}</a></p>}
      {!hero && !photosLoading && photosError && <div className="explore-hero__photo-note">The photograph is unavailable while the media API is offline.</div>}
    </section>

    <section className="explore-intro" aria-label="About exploring Uttarakhand">
      <span className="explore-intro__ornament" aria-hidden="true">✳</span>
      <p>From Kumaon to Garhwal, start with a district and follow the places, landscapes and stories that make each journey its own.</p>
      <span className="explore-intro__rule" aria-hidden="true" />
    </section>

    <section className="location-section explore-districts" id="districts" aria-labelledby="district-list-title">
      <div className="section-heading">
        <div><p className="eyebrow">Explore by district</p><h2 id="district-list-title">Thirteen ways into the hills.</h2></div>
        <p className="section-heading__aside">Start with a district to explore its profile and published destinations.</p>
      </div>
      <div className="location-toolbar">
        <label className="form-field"><span>Search districts</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Try Almora or Tehri Garhwal" /></label>
        <span className="location-toolbar__count">{search ? `${districts.length} matches` : '13 districts'}</span>
      </div>
      {districtError && <StatePanel kind="error" title="Districts unavailable" detail={districtError} />}
      {districtLoading && <div className="location-grid location-grid--districts" aria-label="Loading district cards">{Array.from({ length: 6 }, (_, index) => <div className="location-skeleton" key={index}><span /><i /><b /><em /></div>)}</div>}
      {!districtLoading && !districtError && districts.length === 0 && <StatePanel kind="empty" title="No districts found" detail="Try another search term." />}
      {!districtLoading && !districtError && districts.length > 0 && <div className="location-grid location-grid--districts">{districts.map((district) => <DistrictCard key={district.id} district={district} />)}</div>}
    </section>

    <section className="location-section explore-popular" id="popular-destinations" aria-labelledby="popular-title">
      <div className="section-heading">
        <div><p className="eyebrow">Popular destinations</p><h2 id="popular-title">Places worth following.</h2></div>
        <Link className="inline-link" to="/explore/places">Browse all destinations <span aria-hidden="true">↗</span></Link>
      </div>
      {placesError && <StatePanel kind="error" title="Destinations unavailable" detail={placesError} />}
      {placesLoading && <div className="location-grid" aria-label="Loading destination cards">{Array.from({ length: 4 }, (_, index) => <div className="location-skeleton location-skeleton--place" key={index}><span /><i /><b /><em /></div>)}</div>}
      {!placesLoading && !placesError && places.length === 0 && <StatePanel kind="empty" title="No published destinations yet" detail="Published place records will appear here when they are available." />}
      {!placesLoading && !placesError && places.length > 0 && <div className="location-grid">{places.map((place) => <PlaceCard key={place.id} place={place} />)}</div>}
    </section>

    <section className="experience-section" aria-labelledby="experience-title">
      <div className="section-heading"><div><p className="eyebrow">Choose your way in</p><h2 id="experience-title">Explore by experience.</h2></div><p className="section-heading__aside">Follow a feeling, then find it in the published place records.</p></div>
      <div className="experience-grid">{experiences.map((experience) => <Link className={`experience-card experience-card--${experience.number}`} to={`/explore/places?category=${encodeURIComponent(experience.category)}`} key={experience.category}>
        <span className="experience-card__top"><span className="experience-card__mark" aria-hidden="true">{experience.mark}</span><span>{experience.number}</span></span>
        <strong>{experience.title}</strong><span className="experience-card__description">{experience.description}</span>
        <span className="experience-card__arrow" aria-hidden="true">↗</span>
      </Link>)}</div>
    </section>

    <section className="visual-story" aria-labelledby="visual-story-title">
      <div className="section-heading visual-story__heading"><div><p className="eyebrow">Uttarakhand, in glimpses</p><h2 id="visual-story-title">A landscape with many lives.</h2></div><p className="section-heading__aside">Photographs and credits come from the project’s existing media records.</p></div>
      {photosError && <StatePanel kind="error" title="Photographs unavailable" detail={photosError} />}
      {photosLoading && <div className="visual-story__skeleton" aria-label="Loading photographs"><span /><span /><span /></div>}
      {!photosLoading && !photosError && slides.length > 0 && <div className="visual-story__grid">{slides.slice(1).map((slide, index) => <figure className={`visual-story__figure visual-story__figure--${index + 1}`} key={slide.id}>
        <LocationImage src={slide.imageUrl} imageClassName="visual-story__image" alt={slide.alt} fallback="Photograph unavailable" />
        <figcaption><span>{slide.eyebrow}</span><strong>{slide.title}</strong><small><a href={slide.sourceUrl} target="_blank" rel="noreferrer">Photo: {slide.photographer}</a> · <a href={slide.licenseUrl} target="_blank" rel="noreferrer">{slide.license}</a></small></figcaption>
      </figure>)}</div>}
      {!photosLoading && !photosError && slides.length === 0 && <StatePanel kind="empty" title="No photographs available" detail="Attributed images from the project media library will appear here." />}
    </section>

    <section className="explore-last-call" aria-label="Continue exploring">
      <span className="explore-last-call__seal" aria-hidden="true">✳</span>
      <div><p className="eyebrow">Take the next turn</p><h2>There is more than one way<br />to know these mountains.</h2></div>
      <Link className="button button--light" to="/explore/places">See all destinations <span className="button__arrow" aria-hidden="true">↗</span></Link>
    </section>
  </div>;
}
