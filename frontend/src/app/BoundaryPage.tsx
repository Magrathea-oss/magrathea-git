import type { ReactNode } from 'react';

interface BoundaryPageProps {
  eyebrow: string;
  title: string;
  children: ReactNode;
}

export function BoundaryPage({ eyebrow, title, children }: BoundaryPageProps) {
  return (
    <section className="boundary-page" aria-labelledby="page-title">
      <p className="eyebrow">{eyebrow}</p>
      <h1 id="page-title">{title}</h1>
      <div className="boundary-note">{children}</div>
    </section>
  );
}
