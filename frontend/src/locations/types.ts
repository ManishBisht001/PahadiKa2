export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface District {
  id: string;
  slug: string;
  name: string;
  introduction: string;
  history: string;
  famousThings: string;
  culturalHighlights: string;
  coverMediaId: string | null;
  coverImageUrl: string | null;
  coverAltText: string | null;
  coverCreditName: string | null;
  coverSourceUrl: string | null;
  coverLicenseName: string | null;
  coverLicenseUrl: string | null;
  sourceUrl: string | null;
  verificationStatus: 'UNVERIFIED' | 'NEEDS_REVIEW' | 'VERIFIED';
  demo: boolean;
  publicationState: 'DRAFT' | 'PUBLISHED';
  active: boolean;
  placeCount: number;
}

export type PlaceCategory = 'TEMPLE' | 'LAKE' | 'TREKKING' | 'NATURE' | 'HERITAGE' | 'ADVENTURE' | 'OTHER';

export interface PlaceSummary {
  id: string;
  slug: string;
  name: string;
  districtSlug: string;
  districtName: string;
  category: PlaceCategory;
  summary: string;
  coverMediaId: string | null;
  coverImageUrl: string | null;
  coverAltText: string | null;
  coverCreditName: string | null;
  coverSourceUrl: string | null;
  coverLicenseName: string | null;
  coverLicenseUrl: string | null;
  verificationStatus: 'UNVERIFIED' | 'NEEDS_REVIEW' | 'VERIFIED';
  demo: boolean;
  hiddenPlace: boolean;
}

export interface PlacePhoto {
  id: string;
  mediaId: string;
  imageUrl: string;
  altText: string;
  creditName: string | null;
  sourceUrl: string | null;
  licenseName: string | null;
  licenseUrl: string | null;
  mediaType: 'PHOTO' | 'VIDEO';
  contentType: string;
}

export interface Place extends PlaceSummary {
  districtId: string;
  description: string;
  history: string;
  interestingFacts: string;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  coordinateSourceUrl: string | null;
  bestTimeToVisit: string | null;
  howToReach: string | null;
  nearbyAttractions: string;
  sourceUrl: string | null;
  publicationState: 'DRAFT' | 'PUBLISHED';
  active: boolean;
  photos: PlacePhoto[];
}

export const placeCategories: { value: PlaceCategory; label: string }[] = [
  { value: 'TEMPLE', label: 'Temple' },
  { value: 'LAKE', label: 'Lake' },
  { value: 'TREKKING', label: 'Trekking' },
  { value: 'NATURE', label: 'Nature' },
  { value: 'HERITAGE', label: 'Heritage' },
  { value: 'ADVENTURE', label: 'Adventure' },
  { value: 'OTHER', label: 'Other' },
];

export function categoryLabel(category: PlaceCategory) {
  return placeCategories.find((item) => item.value === category)?.label ?? 'Other';
}

export function verificationLabel(status: District['verificationStatus']) {
  return status === 'VERIFIED' ? 'Verified' : status === 'NEEDS_REVIEW' ? 'Sample · review needed' : 'Unverified';
}
