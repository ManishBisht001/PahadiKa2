import type { HTMLAttributes } from 'react';

interface CardProps extends HTMLAttributes<HTMLElement> {
  as?: 'article' | 'section' | 'div';
  tone?: 'paper' | 'tinted' | 'outlined';
}

export default function Card({
  as: Element = 'article',
  tone = 'paper',
  className = '',
  children,
  ...props
}: CardProps) {
  return (
    <Element className={`card card--${tone} ${className}`.trim()} {...props}>
      {children}
    </Element>
  );
}

