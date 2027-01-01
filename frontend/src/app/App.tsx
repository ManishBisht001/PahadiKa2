import { BrowserRouter, Route, Routes } from 'react-router';
import { AuthProvider } from '../auth/AuthContext';
import { RequireAdmin, RequireAuth } from '../auth/RouteGuards';
import AppShell from '../components/layout/AppShell';
import { navigationItems } from '../data/navigation';
import AuthPage from '../pages/AuthPage';
import ForgotPasswordPage from '../pages/ForgotPasswordPage';
import HomePage from '../pages/HomePage';
import ProfilePage from '../pages/ProfilePage';
import ResetPasswordPage from '../pages/ResetPasswordPage';
import NotFoundPage from '../pages/NotFoundPage';
import PlaceholderPage from '../pages/PlaceholderPage';
import WishlistPage from '../pages/WishlistPage';
import SearchPage from '../pages/SearchPage';
import { VideoDetailPage, VideoGalleryPage } from '../pages/VideoGalleryPage';
import { AdminFeedbackPage, FeedbackPage } from '../pages/FeedbackPages';
import AdminLayout, { AdminIndex, AdminSectionPage } from '../pages/AdminLayout';
import ExplorePage from '../pages/explore/ExplorePage';
import PlacesPage from '../pages/explore/PlacesPage';
import DistrictDetailPage from '../pages/explore/DistrictDetailPage';
import PlaceDetailPage from '../pages/explore/PlaceDetailPage';
import AdminLocationManagementPage from '../pages/AdminLocationManagementPage';
import AdminCulturePage from '../pages/AdminCulturePage';
import AdminAdvancedCulturePage from '../pages/AdminAdvancedCulturePage';
import AdminCatalogPage from '../pages/AdminCatalogPage';
import AdminQuizPage from '../pages/AdminQuizPage';
import { PublicFestivalDetailPage, PublicFestivalPage, PublicNewsDetailPage, PublicNewsPage, PublicQuizPage } from '../pages/PublicContentPages';
import { CultureLandingPage, CultureTopicDetailPage, CultureTopicListPage, StoriesPage, StoryDetailPage, ThenNowPage } from '../culture/CulturePages';
import { LanguageDetailPage, LanguageLandingPage, LessonDetailPage } from '../culture/LanguagePages';
import { CommunityExperienceDetailPage, CommunityGalleryDetailPage, CommunityGalleryPage, CommunityReelsPage, CommunityStoriesPage, CommunityStoryDetailPage, CommunitySubmitPage, ManagedGalleryDetailPage, MyCommunitySubmissionDetailPage, MyCommunitySubmissionsPage } from '../community/CommunityPages';
import AdminCommunityModerationPage from '../pages/AdminCommunityModerationPage';
import AdminCommunityCategoriesPage from '../pages/AdminCommunityCategoriesPage';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppShell>
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/search" element={<SearchPage />} />
            <Route path="/videos" element={<VideoGalleryPage />} />
            <Route path="/videos/:videoId" element={<VideoDetailPage />} />
            <Route path="/feedback" element={<FeedbackPage />} />
            <Route path="/explore" element={<ExplorePage />} />
            <Route path="/explore/places" element={<PlacesPage />} />
            <Route path="/explore/hidden-places" element={<PlacesPage hiddenOnly />} />
            <Route path="/explore/places/:placeSlug" element={<PlaceDetailPage />} />
            <Route path="/explore/places/:placeSlug/experiences/:experienceId" element={<CommunityExperienceDetailPage />} />
            <Route path="/explore/:districtSlug" element={<DistrictDetailPage />} />
            <Route path="/sanskriti-gyan" element={<CultureLandingPage />} />
            <Route path="/sanskriti-gyan/topics" element={<CultureTopicListPage />} />
            <Route path="/sanskriti-gyan/category/:categorySlug" element={<CultureTopicListPage />} />
            <Route path="/sanskriti-gyan/topics/:topicSlug" element={<CultureTopicDetailPage />} />
            <Route path="/sanskriti-gyan/then-now" element={<ThenNowPage />} />
            <Route path="/boli-sikho" element={<LanguageLandingPage />} />
            <Route path="/boli-sikho/stories" element={<CommunityStoriesPage />} />
            <Route path="/boli-sikho/stories/:submissionId" element={<CommunityStoryDetailPage />} />
            <Route path="/boli-sikho/:languageSlug/lessons/:lessonSlug" element={<LessonDetailPage />} />
            <Route path="/boli-sikho/:languageSlug" element={<LanguageDetailPage />} />
            <Route path="/stories" element={<StoriesPage />} />
            <Route path="/stories/:storySlug" element={<StoryDetailPage />} />
            <Route path="/pahadi-rang" element={<CommunityGalleryPage />} />
            <Route path="/pahadi-rang/reels" element={<CommunityReelsPage />} />
            <Route path="/pahadi-rang/watchlist" element={<RequireAuth><WishlistPage /></RequireAuth>} />
            <Route path="/pahadi-rang/managed/:itemId" element={<ManagedGalleryDetailPage />} />
            <Route path="/pahadi-rang/:submissionId" element={<CommunityGalleryDetailPage />} />
            <Route path="/community/submit" element={<RequireAuth><CommunitySubmitPage /></RequireAuth>} />
            <Route path="/community/submissions" element={<RequireAuth><MyCommunitySubmissionsPage /></RequireAuth>} />
            <Route path="/community/submissions/:submissionId" element={<RequireAuth><MyCommunitySubmissionDetailPage /></RequireAuth>} />
            <Route path="/gyan-pariksha" element={<PublicQuizPage />} />
            <Route path="/lok-utsav" element={<PublicFestivalPage />} />
            <Route path="/lok-utsav/:slug" element={<PublicFestivalDetailPage />} />
            <Route path="/pahadi-samachar" element={<PublicNewsPage />} />
            <Route path="/pahadi-samachar/:slug" element={<PublicNewsDetailPage />} />
            {navigationItems.filter((item) => !['/boli-sikho', '/sanskriti-gyan', '/pahadi-rang', '/gyan-pariksha', '/lok-utsav', '/pahadi-samachar'].includes(item.path)).slice(2).map((item) => (
              <Route key={item.path} path={item.path} element={<PlaceholderPage item={item} />} />
            ))}
            <Route path="/login" element={<AuthPage mode="login" />} />
            <Route path="/register" element={<AuthPage mode="register" />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route path="/profile" element={<RequireAuth><ProfilePage /></RequireAuth>} />
            <Route path="/wishlist" element={<RequireAuth><WishlistPage /></RequireAuth>} />
            <Route path="/admin" element={<RequireAdmin><AdminLayout /></RequireAdmin>}>
              <Route index element={<AdminIndex />} />
              <Route path="locations" element={<AdminLocationManagementPage />} />
              <Route path="gallery" element={<AdminCatalogPage kind="gallery" />} />
              <Route path="festivals" element={<AdminCatalogPage kind="festivals" />} />
              <Route path="news" element={<AdminCatalogPage kind="news" />} />
              <Route path="users" element={<AdminSectionPage title="User management." detail="A protected workspace is ready for future user account operations." />} />
              <Route path="content" element={<AdminCulturePage />} />
              <Route path="content/advanced" element={<AdminAdvancedCulturePage />} />
              <Route path="community" element={<AdminCommunityModerationPage />} />
              <Route path="community/categories" element={<AdminCommunityCategoriesPage />} />
              <Route path="quizzes" element={<AdminQuizPage />} />
              <Route path="moderation" element={<AdminCommunityModerationPage />} />
              <Route path="feedback" element={<AdminFeedbackPage />} />
              <Route path="points" element={<AdminSectionPage title="Points configuration." detail="Reward and points configuration belongs to a later phase." />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </AppShell>
      </BrowserRouter>
    </AuthProvider>
  );
}

