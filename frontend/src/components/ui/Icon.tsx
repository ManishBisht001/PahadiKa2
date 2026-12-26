import type { ReactNode } from 'react';
import type { IconName } from '../../data/navigation';

interface IconProps {
  name: IconName;
  size?: number;
  className?: string;
}

const iconPaths: Record<IconName, ReactNode> = {
  home: <><path d="m3.5 10.8 8.5-7 8.5 7" /><path d="M5.5 9.4v10h13v-10M9 19.4v-6h6v6" /></>,
  mountain: <><path d="m2.8 19.4 6.7-11 3.1 5 2.3-3.7 7.1 9.7H2.8Z" /><path d="m7.8 11.2 1.7 1.9 1.7-1.9M14.2 13l.8.9.9-.9" /></>,
  speech: <><path d="M20 11.2a7.6 7.6 0 0 1-8 7.2 9 9 0 0 1-3.3-.6L4 19l1.1-3.9A6.8 6.8 0 0 1 4 11.2 7.6 7.6 0 0 1 12 4a7.6 7.6 0 0 1 8 7.2Z" /><path d="M8 11.5h.01M12 11.5h.01M16 11.5h.01" /></>,
  gallery: <><rect x="3.5" y="4" width="17" height="16" rx="2.5" /><circle cx="9" cy="9" r="1.5" /><path d="m4.5 17 5-5 3 3 2-2 5 4" /></>,
  book: <><path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16H6.5A2.5 2.5 0 0 0 4 21V5.5Z" /><path d="M4 17.5A2.5 2.5 0 0 1 6.5 15H20M8 7h8M8 10h6" /></>,
  quiz: <><path d="M12 3.5 19 7v5.4c0 4.2-3 7-7 8.1-4-1.1-7-3.9-7-8.1V7l7-3.5Z" /><path d="M9.7 9.4a2.4 2.4 0 1 1 4.3 1.5c-.8 1-2 1.2-2 2.5M12 16.7h.01" /></>,
  festival: <><path d="M12 3.3v17.4M5.2 6.2l13.6 11.6M18.8 6.2 5.2 17.8" /><path d="M12 3.3c1.8 2.2 2.1 4.1 0 5.5-2.1-1.4-1.8-3.3 0-5.5ZM18.8 6.2c-.3 2.8-1.4 4.3-3.7 3.7-.6-2.3.9-3.4 3.7-3.7ZM5.2 6.2c2.8.3 4.3 1.4 3.7 3.7-2.3.6-3.4-.9-3.7-3.7Z" /></>,
  news: <><path d="M5 4.2h14v16H5a2 2 0 0 1-2-2v-12a2 2 0 0 1 2-2Z" /><path d="M8 8h8M8 11h8M8 14h5M8 17h7" /></>,
  shield: <><path d="M12 3.5 19 7v5.4c0 4.2-3 7-7 8.1-4-1.1-7-3.9-7-8.1V7l7-3.5Z" /><path d="m9 12 2 2 4-4" /></>,
  user: <><circle cx="12" cy="8" r="3.5" /><path d="M5 20a7 7 0 0 1 14 0" /></>,
  heart: <path d="M20.8 8.8c0 4.5-8.8 10-8.8 10s-8.8-5.5-8.8-10A4.7 4.7 0 0 1 12 6.2a4.7 4.7 0 0 1 8.8 2.6Z" />,
  login: <><path d="M10 5H5v14h5M14 8l4 4-4 4M8 12h10" /></>,
};

export default function Icon({ name, size = 20, className }: IconProps) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {iconPaths[name]}
    </svg>
  );
}

