import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  createMemoryRouter,
  RouterProvider,
  type RouteObject,
} from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';

import { createRoutes } from '../../app/routes';
import type { PolicyCatalog } from './contracts';
import type { PolicyCatalogPort } from './ports';

function renderRoute(routes: RouteObject[], initialEntry: string) {
  const router = createMemoryRouter(routes, { initialEntries: [initialEntry] });
  render(<RouterProvider router={router} />);
  return router;
}

describe('Repository Policy route', () => {
  it('renders the policy panel through the repository application route', () => {
    renderRoute(createRoutes(), '/repositories/repository-123/policy');

    expect(
      screen.getByRole('heading', { level: 1, name: 'repository-123' }),
    ).toBeVisible();
    expect(
      screen.getByRole('heading', { level: 2, name: 'Repository policy' }),
    ).toBeVisible();
    expect(
      screen.getByRole('heading', { level: 3, name: 'Profile catalog' }),
    ).toBeVisible();
  });

  it('retains repository context when navigating to Policy', async () => {
    const user = userEvent.setup();
    const router = renderRoute(
      createRoutes(),
      '/repositories/repository-123/code',
    );

    await user.click(screen.getByRole('link', { name: 'Policy' }));

    expect(router.state.location.pathname).toBe(
      '/repositories/repository-123/policy',
    );
    expect(
      screen.getByRole('heading', { level: 1, name: 'repository-123' }),
    ).toBeVisible();
    expect(screen.getByRole('link', { name: 'Policy' })).toHaveAttribute(
      'aria-current',
      'page',
    );
  });

  it('reports adapter absence without inventing profiles or actions', () => {
    renderRoute(createRoutes(), '/repositories/repository-123/policy');

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Catalog unavailable: the policy catalog browser adapter is not configured',
    );
    expect(
      screen.getByText(
        /preview is not available while the catalog is unavailable/i,
      ),
    ).toHaveAttribute('role', 'status');
    expect(screen.queryByRole('radio')).not.toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('shows loading and then an honest empty state from an injected catalog port', async () => {
    let resolveCatalog: ((catalog: PolicyCatalog) => void) | undefined;
    const pendingCatalog = new Promise<PolicyCatalog>((resolve) => {
      resolveCatalog = resolve;
    });
    const loadVisibleCatalog = vi.fn(() => pendingCatalog);
    const catalogPort: PolicyCatalogPort = { loadVisibleCatalog };

    renderRoute(
      createRoutes({ policyCatalog: catalogPort }),
      '/repositories/repository-456/policy',
    );

    expect(
      screen.getByText('Loading authorized policy profiles…'),
    ).toHaveAttribute('role', 'status');
    await waitFor(() => {
      expect(loadVisibleCatalog).toHaveBeenCalledWith({
        repositoryId: 'repository-456',
      });
    });

    resolveCatalog?.({ revision: 'catalog-empty', entries: [] });

    expect(
      await screen.findByText(
        'No policy profiles are available for this repository.',
      ),
    ).toHaveAttribute('role', 'status');
    expect(
      screen.getByText(
        /preview is not available because no profiles are available/i,
      ),
    ).toHaveAttribute('role', 'status');
  });
});
