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
import AdminLayout, { AdminIndex, AdminSectionPage } from '../pages/AdminLayout';
import ExplorePage from '../pages/explore/ExplorePage';
import PlacesPage from '../pages/explore/PlacesPage';
import DistrictDetailPage from '../pages/explore/DistrictDetailPage';
import PlaceDetailPage from '../pages/explore/PlaceDetailPage';
import AdminLocationManagementPage from '../pages/AdminLocationManagementPage';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppShell>
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/explore" element={<ExplorePage />} />
            <Route path="/explore/places" element={<PlacesPage />} />
            <Route path="/explore/places/:placeSlug" element={<PlaceDetailPage />} />
            <Route path="/explore/:districtSlug" element={<DistrictDetailPage />} />
            {navigationItems.slice(2).map((item) => (
              <Route key={item.path} path={item.path} element={<PlaceholderPage item={item} />} />
            ))}
            <Route path="/login" element={<AuthPage mode="login" />} />
            <Route path="/register" element={<AuthPage mode="register" />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route path="/profile" element={<RequireAuth><ProfilePage /></RequireAuth>} />
            <Route path="/wishlist" element={<WishlistPage />} />
            <Route path="/admin" element={<RequireAdmin><AdminLayout /></RequireAdmin>}>
              <Route index element={<AdminIndex />} />
              <Route path="locations" element={<AdminLocationManagementPage />} />
              <Route path="users" element={<AdminSectionPage title="User management." detail="A protected workspace is ready for future user account operations." />} />
              <Route path="content" element={<AdminSectionPage title="Content management." detail="Future content tools will manage homepage and cultural platform material." />} />
              <Route path="quizzes" element={<AdminSectionPage title="Quiz management." detail="Quiz configuration is reserved for a later phase." />} />
              <Route path="moderation" element={<AdminSectionPage title="Moderation." detail="A dedicated review workspace is reserved for future moderation tools." />} />
              <Route path="feedback" element={<AdminSectionPage title="Feedback." detail="A future feedback workspace will help the team respond to community input." />} />
              <Route path="points" element={<AdminSectionPage title="Points configuration." detail="Reward and points configuration belongs to a later phase." />} />
            </Route>
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </AppShell>
      </BrowserRouter>
    </AuthProvider>
  );
}

