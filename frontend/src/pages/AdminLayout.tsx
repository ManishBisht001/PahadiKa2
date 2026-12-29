import { NavLink, Outlet } from 'react-router';
import Card from '../components/ui/Card';
import { useAuth } from '../auth/AuthContext';
import AdminOverviewPage from './AdminOverviewPage';

const sections = [
  { label: 'Dashboard overview', path: '/admin', icon: '⌂', roles: ['ADMIN', 'MODERATOR', 'SUPER_ADMIN'] },
  { label: 'Places', path: '/admin/locations', icon: '⌖', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'Pahadi Rang · Photos & videos', path: '/admin/gallery', icon: '▧', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'Boli Sikho · Stories · Sanskriti Gyan', path: '/admin/content', icon: '▤', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'Quiz', path: '/admin/quizzes', icon: '?', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'Festivals', path: '/admin/festivals', icon: '✺', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'News', path: '/admin/news', icon: '▤', roles: ['ADMIN', 'SUPER_ADMIN'] },
  { label: 'Community moderation', path: '/admin/community', icon: '◇', roles: ['ADMIN', 'MODERATOR', 'SUPER_ADMIN'] },
  { label: 'Feedback & reports', path: '/admin/feedback', icon: '✉', roles: ['ADMIN', 'MODERATOR', 'SUPER_ADMIN'] },
];

export default function AdminLayout() {
  const { user } = useAuth();
  const visibleSections = sections.filter((item) => item.roles.some((role) => user?.roles.includes(role)));
  return <section className="admin-workspace">
    <aside className="admin-sidebar"><p className="eyebrow">PahadiKa</p><h2>Admin desk</h2><p className="admin-sidebar__account">Signed in as {user?.username}</p><nav aria-label="Admin navigation">{visibleSections.map((item) => <NavLink key={item.path} to={item.path} end={item.path === '/admin'} className={({ isActive }) => `admin-nav-link ${isActive ? 'is-active' : ''}`}><span aria-hidden="true">{item.icon}</span>{item.label}</NavLink>)}</nav><NavLink className="admin-return" to="/">← Return to PahadiKa</NavLink></aside>
    <div className="admin-main"><Outlet /></div>
  </section>;
}

export function AdminIndex() { return <AdminOverviewPage />; }

export function AdminSectionPage({ title, detail }: { title: string; detail: string }) {
  return <div className="admin-page"><p className="eyebrow">Admin foundation</p><h1>{title}</h1><p className="admin-page__intro">{detail}</p><Card className="placeholder-card"><span className="eyebrow">Placeholder · later phase</span><h2>This workspace is prepared.</h2><p>Role and permission foundations are ready. Management workflows will be implemented in a later approved phase.</p></Card></div>;
}
