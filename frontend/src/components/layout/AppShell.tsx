import { useEffect, useState, type ReactNode } from 'react';
import { NavLink, useLocation, useNavigate } from 'react-router';
import { accountNavigationItems, navigationItems } from '../../data/navigation';
import Button from '../ui/Button';
import Icon from '../ui/Icon';

interface AppShellProps {
  children: ReactNode;
}

function BrandMark() {
  return (
    <span className="brand-mark" aria-hidden="true">
      <svg viewBox="0 0 44 44" fill="none">
        <circle cx="22" cy="22" r="20" stroke="currentColor" strokeOpacity=".26" />
        <circle cx="22" cy="22" r="15.5" stroke="currentColor" strokeOpacity=".17" />
        <path d="m9 29 9-14 5 7 3-4 9 11H9Z" fill="currentColor" fillOpacity=".92" />
        <path d="m18 15 2 3 2-2" stroke="#C36A58" strokeWidth="1.8" strokeLinecap="round" />
        <circle cx="29.5" cy="13.5" r="2.3" fill="#C36A58" />
      </svg>
    </span>
  );
}

export default function AppShell({ children }: AppShellProps) {
  const location = useLocation();
  const navigate = useNavigate();
  const [searchText, setSearchText] = useState('');
  const [isCollapsed, setIsCollapsed] = useState(() => {
    try {
      return window.localStorage.getItem('pahadika.sidebar-collapsed') === 'true';
    } catch {
      return false;
    }
  });
  const [isMobileOpen, setIsMobileOpen] = useState(false);
  const [isMobileViewport, setIsMobileViewport] = useState(() =>
    window.matchMedia('(max-width: 760px)').matches,
  );
  const activeItem = [...navigationItems, ...accountNavigationItems].find((item) => item.path === location.pathname);
  const currentTitle = activeItem?.label ?? (location.pathname.startsWith('/admin') ? 'Admin foundation' : location.pathname.startsWith('/explore') ? 'Explore Uttarakhand' : 'Pahadi Dwar');

  useEffect(() => {
    setIsMobileOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    const mediaQuery = window.matchMedia('(max-width: 760px)');
    const updateViewport = () => setIsMobileViewport(mediaQuery.matches);
    mediaQuery.addEventListener('change', updateViewport);
    return () => mediaQuery.removeEventListener('change', updateViewport);
  }, []);

  useEffect(() => {
    function handleEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') setIsMobileOpen(false);
    }
    window.addEventListener('keydown', handleEscape);
    return () => window.removeEventListener('keydown', handleEscape);
  }, []);

  function toggleCollapsed() {
    setIsCollapsed((previous) => {
      const next = !previous;
      try {
        window.localStorage.setItem('pahadika.sidebar-collapsed', String(next));
      } catch {
        // The shell remains usable when browser storage is unavailable.
      }
      return next;
    });
  }

  return (
    <div className={`app-frame ${isCollapsed ? 'app-frame--collapsed' : ''}`}>
      <a className="skip-link" href="#main-content">Skip to content</a>
      {isMobileOpen && (
        <button
          className="mobile-backdrop"
          type="button"
          aria-label="Close navigation menu"
          onClick={() => setIsMobileOpen(false)}
        />
      )}

      <aside
        id="site-navigation"
        className={`sidebar ${isMobileOpen ? 'sidebar--mobile-open' : ''}`}
        aria-label="Main navigation"
        aria-hidden={isMobileViewport && !isMobileOpen}
        inert={isMobileViewport && !isMobileOpen}
      >
        <div className="sidebar__brand-row">
          <NavLink className="brand-lockup" to="/" aria-label="PahadiKa home">
            <BrandMark />
            <span className="brand-copy">
              <strong>PahadiKa</strong>
              <span>Uttarakhand, remembered</span>
            </span>
          </NavLink>
          <button
            className="sidebar__collapse"
            type="button"
            onClick={toggleCollapsed}
            aria-label={isCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-expanded={!isCollapsed}
            title={isCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          >
            <span aria-hidden="true">{isCollapsed ? '›' : '‹'}</span>
          </button>
        </div>

        <div className="sidebar__section-label">Discover</div>
        <nav className="sidebar__navigation">
          {navigationItems.map((item, index) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              className={({ isActive }) => `nav-item ${isActive ? 'nav-item--active' : ''}`}
              title={isCollapsed ? item.label : undefined}
              aria-label={isCollapsed ? item.label : undefined}
              onClick={() => setIsMobileOpen(false)}
            >
              <span className="nav-item__icon"><Icon name={item.icon} size={19} /></span>
              <span className="nav-item__label">{item.label}</span>
              {index === 0 && <span className="nav-item__home-dot" aria-hidden="true" />}
            </NavLink>
          ))}
        </nav>

        <div className="sidebar__section-label sidebar__section-label--account">Your space</div>
        <nav className="sidebar__navigation" aria-label="Account navigation">
          {accountNavigationItems.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              className={({ isActive }) => `nav-item ${isActive ? 'nav-item--active' : ''}`}
              title={isCollapsed ? item.label : undefined}
              aria-label={isCollapsed ? item.label : undefined}
              onClick={() => setIsMobileOpen(false)}
            >
              <span className="nav-item__icon"><Icon name={item.icon} size={19} /></span>
              <span className="nav-item__label">{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar__spacer" />
        <div className="sidebar__footer-note">
          <span className="sidebar__footer-line" />
          <span>Rooted in the hills.<br />Made for every generation.</span>
        </div>
        <NavLink
          to="/admin"
          className={({ isActive }) => `nav-item nav-item--admin ${isActive ? 'nav-item--active' : ''}`}
          title={isCollapsed ? 'Admin desk' : undefined}
          aria-label={isCollapsed ? 'Admin desk' : undefined}
          onClick={() => setIsMobileOpen(false)}
        >
          <span className="nav-item__icon"><Icon name="shield" size={19} /></span>
          <span className="nav-item__label">Admin desk</span>
        </NavLink>
      </aside>

      <div className="app-main-column">
        <header className="topbar">
          <div className="topbar__left">
            <Button
              className="mobile-menu-button"
              variant="quiet"
              type="button"
              aria-label={isMobileOpen ? 'Close navigation menu' : 'Open navigation menu'}
              aria-controls="site-navigation"
              aria-expanded={isMobileOpen}
              onClick={() => setIsMobileOpen((previous) => !previous)}
              leading={<span className="menu-glyph" aria-hidden="true"><i /><i /><i /></span>}
            >
              Menu
            </Button>
            <div className="topbar__crumb">
              <span>PAHADIKA</span>
              <span className="topbar__crumb-separator">/</span>
              <strong>{currentTitle}</strong>
            </div>
          </div>
          <form className="topbar-search" role="search" onSubmit={(event) => { event.preventDefault(); const query = searchText.trim(); if (query) navigate(`/search?q=${encodeURIComponent(query)}`); }}>
            <label className="sr-only" htmlFor="site-search">Search PahadiKa</label><input id="site-search" value={searchText} onChange={(event) => setSearchText(event.target.value)} placeholder="Search PahadiKa" /><button type="submit" aria-label="Search">⌕</button>
          </form>
          <div className="topbar__context">
            <span className="context-mark" aria-hidden="true" />
            <span>Uttarakhand · Cultural fieldnotes</span>
          </div>
        </header>

        <main id="main-content" className="main-content" tabIndex={-1}>
          {children}
        </main>
        <footer className="site-footer">
          <span>© PahadiKa</span>
          <span>Apno Pahad, Apni Pehchaan.</span>
          <NavLink to="/feedback">Feedback</NavLink>
        </footer>
      </div>
    </div>
  );
}

