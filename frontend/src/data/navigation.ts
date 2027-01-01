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
    description: 'Learn from published lessons, language context, and pronunciation resources across Uttarakhand.',
  },
  {
    label: 'Pahadi Rang',
    path: '/pahadi-rang',
    icon: 'gallery',
    eyebrow: 'Gallery & creators',
    description: 'Browse approved photographs, videos, and community contributions from Uttarakhand.',
  },
  {
    label: 'Sanskriti Gyan',
    path: '/sanskriti-gyan',
    icon: 'book',
    eyebrow: 'Culture & heritage',
    description: 'Explore source-linked culture topics, Then vs Now comparisons, and traditional stories.',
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
    description: 'Browse published festivals, regional dates, and their stories.',
  },
  {
    label: 'Pahadi Samachar',
    path: '/pahadi-samachar',
    icon: 'news',
    eyebrow: 'News & updates',
    description: 'Read published PahadiKa news and sourced updates.',
  },
];

export const accountNavigationItems: NavigationItem[] = [
  { label: 'Login / Register', path: '/login', icon: 'login', eyebrow: 'Your account', description: 'Sign in or create a PahadiKa account.' },
  { label: 'My Profile', path: '/profile', icon: 'user', eyebrow: 'Your account', description: 'Manage your username, introduction, and profile photo.' },
];

