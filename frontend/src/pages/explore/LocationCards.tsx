import { Link } from 'react-router';
import { apiUrl } from '../../auth/AuthContext';
import { categoryLabel, type District, type PlaceSummary, verificationLabel } from '../../locations/types';

export function DistrictCard({ district }: { district: District }) {
  return <article className="location-card district-card">
    <Link className="location-card__image" to={`/explore/${district.slug}`} aria-label={`View ${district.name} district`}>
      {district.coverImageUrl ? <img src={apiUrl(district.coverImageUrl)} alt={district.coverAltText ?? `${district.name} demo cover photograph`} loading="lazy" /> : <span className="location-card__image-fallback" aria-hidden="true">✳</span>}
      <span className="location-card__image-tag">{district.demo ? 'Demo cover' : 'District'}</span>
    </Link>
    <div className="location-card__body">
      <div className="location-card__eyebrow"><span>{district.placeCount} {district.placeCount === 1 ? 'place' : 'places'}</span><span>{verificationLabel(district.verificationStatus)}</span></div>
      <h2><Link to={`/explore/${district.slug}`}>{district.name}</Link></h2>
      <p>{district.introduction}</p>
      {district.famousThings && <p className="location-card__highlight">{district.famousThings}</p>}
      <Link className="inline-link" to={`/explore/${district.slug}`}>View district <span aria-hidden="true">↗</span></Link>
    </div>
    {district.coverCreditName && district.coverSourceUrl && <p className="location-card__credit">Photo: <a href={district.coverSourceUrl} target="_blank" rel="noreferrer">{district.coverCreditName}</a>{district.coverLicenseName && <> · {district.coverLicenseUrl ? <a href={district.coverLicenseUrl} target="_blank" rel="noreferrer">{district.coverLicenseName}</a> : district.coverLicenseName}</>}</p>}
  </article>;
}

export function PlaceCard({ place }: { place: PlaceSummary }) {
  return <article className="location-card place-card">
    <Link className="location-card__image" to={`/explore/places/${place.slug}`} aria-label={`View ${place.name}`}>
      {place.coverImageUrl ? <img src={apiUrl(place.coverImageUrl)} alt={place.coverAltText ?? `Demo photograph for ${place.name}`} loading="lazy" /> : <span className="location-card__image-fallback" aria-hidden="true">⌁</span>}
      <span className="location-card__image-tag">{categoryLabel(place.category)}</span>
    </Link>
    <div className="location-card__body">
      <div className="location-card__eyebrow"><Link to={`/explore/${place.districtSlug}`}>{place.districtName}</Link><span>{verificationLabel(place.verificationStatus)}</span></div>
      <h2><Link to={`/explore/places/${place.slug}`}>{place.name}</Link></h2>
      <p>{place.summary}</p>
      <Link className="inline-link" to={`/explore/places/${place.slug}`}>View details <span aria-hidden="true">↗</span></Link>
    </div>
  </article>;
}
