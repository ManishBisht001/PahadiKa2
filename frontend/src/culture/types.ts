export interface Page<T> { items: T[]; page: number; size: number; totalElements: number; totalPages: number }
export interface CultureCategory { id: string; slug: string; name: string; description: string; displayOrder: number; active: boolean }
export interface CultureTopic {
  id: string; categoryId: string; categorySlug: string; categoryName: string; slug: string; title: string;
  introduction: string; body: string; coverMediaId: string | null; coverImageUrl: string | null; coverAltText: string | null;
  sourceName: string | null; sourceUrl: string | null; contentStatus: string; publicationState: string;
  featured: boolean; displayOrder: number; active: boolean; relatedTopicIds: string[];
}
export interface Comparison {
  id: string; categoryId: string | null; categoryName: string | null; slug: string; title: string; historicalLabel: string;
  presentLabel: string; historicalDescription: string; presentDescription: string; historicalMediaId: string | null;
  historicalImageUrl: string | null; presentMediaId: string | null; presentImageUrl: string | null; evidenceNote: string;
  editorialNote: string; sourceName: string | null; sourceUrl: string | null; contentStatus: string;
  publicationState: string; featured: boolean; displayOrder: number; active: boolean;
}
export interface Language {
  id: string; slug: string; name: string; context: string; writingSystemNote: string; sourceName: string | null;
  sourceUrl: string | null; contentStatus: string; publicationState: string; displayOrder: number; active: boolean;
}
export interface LanguageCategory {
  id: string; languageId: string; languageSlug: string; slug: string; name: string; description: string;
  displayOrder: number; publicationState: string; active: boolean;
}
export interface LessonExample {
  id?: string; displayOrder?: number; nativeScript: string | null; romanTransliteration: string | null;
  hindiTranslation: string | null; englishTranslation: string | null; audioMediaId: string | null; audioUrl: string | null;
}
export interface Lesson {
  id: string; languageId: string; languageSlug: string; languageName: string; categoryId: string; categorySlug: string;
  categoryName: string; slug: string; title: string; difficulty: string; description: string; nativeScript: string | null;
  romanTransliteration: string | null; hindiTranslation: string | null; englishTranslation: string | null;
  audioMediaId: string | null; audioUrl: string | null; coverMediaId: string | null; coverImageUrl: string | null;
  contentStatus: string; sourceName: string | null; sourceUrl: string | null; publicationState: string;
  featured: boolean; sequenceOrder: number; active: boolean; examples: LessonExample[];
}
export interface StoryCategory { id: string; slug: string; name: string; description: string; displayOrder: number; active: boolean }
export interface Story {
  id: string; slug: string; title: string; introduction: string; content: string; originalLanguageId: string | null;
  originalLanguageName: string | null; originalLanguageLabel: string | null; originalLanguageContent: string | null;
  hindiTranslation: string | null; englishTranslation: string | null; storyType: string; attribution: string;
  sourceName: string | null; sourceUrl: string | null; coverMediaId: string | null; coverImageUrl: string | null;
  audioMediaId: string | null; audioUrl: string | null;
  coverAltText: string | null; contentStatus: string; publicationState: string; featured: boolean;
  displayOrder: number; active: boolean; categories: StoryCategory[]; relatedStoryIds: string[];
}
