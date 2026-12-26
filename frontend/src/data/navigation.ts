export type IconName =
  | 'home'
  | 'mountain'
  | 'speech'
  | 'gallery'
  | 'book'
  | 'quiz'
  | 'festival'
  | 'news'
  | 'shield'
  | 'user'
  | 'heart'
  | 'login';

export interface NavigationItem {
  label: string;
  path: string;
  icon: IconName;
  eyebrow: string;
  description: string;
}

export const navigationItems: NavigationItem[] = [
  {
    label: 'Pahadi Dwar',
    path: '/',
    icon: 'home',
    eyebrow: 'Welcome home',
    description: 'A starting point for the culture, language, places, and stories of Uttarakhand.',
  },
  {
    label: 'Explore Uttarakhand',
    path: '/explore',
    icon: 'mountain',
    eyebrow: 'Places & districts',
    description: 'Explore Uttarakhand district profiles, destination notes, source records, and verified map locations.',
  },
  {
    label: 'Boli Sikho',
    path: '/boli-sikho',
    icon: 'speech',
    eyebrow: 'Regional languages',
    description: 'A planned learning space for Kumaoni, Garhwali, Jaunsari, and the voices behind them.',
  },
  {
    label: 'Pahadi Rang',
    path: '/pahadi-rang',
    icon: 'gallery',
    eyebrow: 'Gallery & creators',
    description: 'A planned collection of photographs, music, dance, performances, and community creators.',
  },
  {
    label: 'Sanskriti Gyan',
    path: '/sanskriti-gyan',
    icon: 'book',
    eyebrow: 'Culture & heritage',
    description: 'A planned learning library for traditions, everyday life, arts, food, and heritage.',
  },
  {
    label: 'Gyan Pariksha',
    path: '/gyan-pariksha',
    icon: 'quiz',
    eyebrow: 'Learn by playing',
    description: 'A planned quiz space for exploring Uttarakhand through carefully reviewed questions.',
  },
  {
    label: 'Lok Utsav',
    path: '/lok-utsav',
    icon: 'festival',
    eyebrow: 'Festivals & calendar',
    description: 'A planned calendar for festivals, local customs, dates, and the stories behind them.',
  },
  {
    label: 'Pahadi Samachar',
    path: '/pahadi-samachar',
    icon: 'news',
    eyebrow: 'News & updates',
    description: 'A planned place for cultural events, local achievements, tourism, and sourced updates.',
  },
];

export const accountNavigationItems: NavigationItem[] = [
  { label: 'Login / Register', path: '/login', icon: 'login', eyebrow: 'Your account', description: 'Sign in or create a PahadiKa account.' },
  { label: 'My Profile', path: '/profile', icon: 'user', eyebrow: 'Your account', description: 'Manage your username, introduction, and profile photo.' },
  { label: 'My Wishlist', path: '/wishlist', icon: 'heart', eyebrow: 'Your saved stories', description: 'A placeholder for places and stories you want to remember.' },
];

