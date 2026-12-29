import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { apiUrl } from '../../auth/AuthContext';
import { categoryLabel, type District, type PlaceSummary, verificationLabel } from '../../locations/types';

export function LocationImage({ src, alt, fallback, imageClassName, loading = 'lazy' }: { src: string | null; alt: string; fallback: string; imageClassName?: string; loading?: 'eager' | 'lazy' }) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [src]);
  if (!src || failed) return <span className="location-card__image-fallback" aria-label={alt}>{fallback}</span>;
  return <img className={imageClassName} src={apiUrl(src)} alt={alt} loading={loading} decoding="async" onError={() => setFailed(true)} />;
}

export function DistrictCard({ district }: { district: District }) {
  return <article className="location-card district-card">
    <Link className="location-card__image" to={`/explore/${district.slug}`} aria-label={`View ${district.name} district`}>
      <LocationImage src={district.coverImageUrl} alt={district.coverAltText ?? `Illustrative Uttarakhand photograph for ${district.name}`} fallback="✳" />
      <span className="location-card__image-tag">{district.demo ? 'Illustrative photo' : 'District'}</span>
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
      <LocationImage src={place.coverImageUrl} alt={place.coverAltText ?? `Photograph accompanying ${place.name}`} fallback="⌁" />
      <span className="location-card__image-tag">{place.demo ? 'Illustrative photo' : categoryLabel(place.category)}</span>
    </Link>
    <div className="location-card__body">
      <div className="location-card__eyebrow"><Link to={`/explore/${place.districtSlug}`}>{place.districtName}</Link><span>{verificationLabel(place.verificationStatus)}</span></div>
      <h2><Link to={`/explore/places/${place.slug}`}>{place.name}</Link></h2>
      <p>{place.summary}</p>
      <Link className="inline-link" to={`/explore/places/${place.slug}`}>View details <span aria-hidden="true">↗</span></Link>
    </div>
    {place.coverCreditName && place.coverSourceUrl && <p className="location-card__credit">Photo: <a href={place.coverSourceUrl} target="_blank" rel="noreferrer">{place.coverCreditName}</a>{place.coverLicenseName && <> · {place.coverLicenseUrl ? <a href={place.coverLicenseUrl} target="_blank" rel="noreferrer">{place.coverLicenseName}</a> : place.coverLicenseName}</>}</p>}
  </article>;
}
