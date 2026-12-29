export type ContributionType = 'PHOTO' | 'VIDEO' | 'STORY' | 'TRADITION' | 'FESTIVAL' | 'FOOD' | 'PLACE' | 'HERITAGE' | 'OTHER' | 'EXPERIENCE';
export type CommunityMediaType = 'TEXT' | 'PHOTO' | 'VIDEO' | 'AUDIO';
export type SubmissionStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CHANGES_REQUESTED';

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface GalleryItem {
  id: string;
  title: string;
  description: string;
  contributionType: ContributionType;
  mediaType: CommunityMediaType;
  categoryId: string | null;
  categorySlug: string | null;
  categoryName: string | null;
  likeCount: number;
  usefulCount: number;
  useful: boolean;
  districtId: string | null;
  districtSlug: string | null;
  districtName: string | null;
  locationId: string | null;
  locationSlug: string | null;
  locationName: string | null;
  mediaId: string | null;
  mediaUrl: string | null;
  contributorDisplayName: string;
  sourceName: string | null;
  sourceUrl: string | null;
  publishedAt: string;
}

export interface SubmissionSummary {
  id: string;
  contributorId: string;
  contributorDisplayName: string;
  categoryId: string | null;
  categoryName: string | null;
  title: string;
  contributionType: ContributionType;
  mediaType: CommunityMediaType;
  districtId: string | null;
  districtSlug: string | null;
  districtName: string | null;
  locationId: string | null;
  locationSlug: string | null;
  locationName: string | null;
  mediaId: string | null;
  mediaUrl: string | null;
  status: SubmissionStatus;
  published: boolean;
  createdAt: string;
  updatedAt: string;
  publishedAt: string | null;
  moderationFeedback: string | null;
}

export interface ModerationEvent {
  id: string;
  moderatorId: string;
  moderatorDisplayName: string;
  action: string;
  fromStatus: SubmissionStatus | null;
  toStatus: SubmissionStatus;
  reason: string | null;
  createdAt: string;
}

export interface SubmissionDetail {
  submission: SubmissionSummary;
  description: string;
  sourceName: string | null;
  sourceUrl: string | null;
  rightsDeclared: boolean;
  consentConfirmed: boolean;
  storyLanguageId: string | null;
  storyLanguageName: string | null;
  hindiTranslation: string | null;
  englishTranslation: string | null;
  coverMediaId: string | null;
  coverMediaUrl: string | null;
  history: ModerationEvent[];
}

export interface CommunityCategory {
  id: string;
  slug: string;
  name: string;
  description: string;
  displayOrder: number;
  active: boolean;
}

export interface CommunityStory {
  id: string;
  title: string;
  languageSlug: string;
  languageName: string;
  storyText: string;
  hindiTranslation: string | null;
  englishTranslation: string | null;
  audioMediaId: string | null;
  audioUrl: string | null;
  coverMediaId: string | null;
  coverMediaUrl: string | null;
  contributorDisplayName: string;
  publishedAt: string;
}

export interface Engagement { likeCount: number; liked: boolean; saved: boolean }

export interface SubmissionWrite {
  title: string;
  description: string;
  contributionType: ContributionType;
  districtId: string | null;
  locationId: string | null;
  mediaId: string | null;
  sourceName: string;
  sourceUrl: string;
  rightsDeclared: boolean;
  consentConfirmed: boolean;
  categoryId: string;
  storyLanguageId?: string | null;
  hindiTranslation?: string | null;
  englishTranslation?: string | null;
  coverMediaId?: string | null;
}

export const contributionTypes: { value: ContributionType; label: string }[] = [
  { value: 'PHOTO', label: 'Photograph' },
  { value: 'VIDEO', label: 'Video' },
  { value: 'STORY', label: 'Cultural story or description' },
  { value: 'TRADITION', label: 'Local tradition' },
  { value: 'FESTIVAL', label: 'Festival' },
  { value: 'FOOD', label: 'Food' },
  { value: 'PLACE', label: 'Place' },
  { value: 'HERITAGE', label: 'Heritage information' },
  { value: 'OTHER', label: 'Other community knowledge' },
  { value: 'EXPERIENCE', label: 'Visitor experience' },
];

export const statusLabels: Record<SubmissionStatus, string> = {
  PENDING: 'Pending review',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  CHANGES_REQUESTED: 'Changes requested',
};
