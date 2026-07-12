import { render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { describe, expect, it } from 'vitest';

import { routes } from './routes';

function renderRoute(initialEntry: string) {
  const router = createMemoryRouter(routes, { initialEntries: [initialEntry] });
  return render(<RouterProvider router={router} />);
}

describe('frontend scaffold', () => {
  it('provides original product identity and a keyboard skip link', () => {
    renderRoute('/');

    expect(
      screen.getByRole('link', { name: 'Magrathea Git home' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: 'Skip to main content' }),
    ).toHaveAttribute('href', '#main-content');
    expect(screen.getByRole('main')).toHaveAttribute('id', 'main-content');
  });

  it('keeps repository navigation inside the repository layout boundary', () => {
    renderRoute('/repositories/repository-123/pull-requests/42');

    expect(
      screen.getByRole('heading', { level: 1, name: 'repository-123' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('navigation', { name: 'Repository navigation' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { level: 2, name: 'Pull request 42' }),
    ).toBeInTheDocument();
  });

  it('exposes the Policy panel without claiming connected policy data', () => {
    renderRoute('/repositories/repository-123/policy');

    expect(
      screen.getByRole('heading', { level: 2, name: 'Repository policy' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/browser adapter is not configured/i),
    ).toBeInTheDocument();
  });
});
