import { describe, it, expect, vi } from 'vitest';
import { createRouter } from './router.js';

describe('router one-level HAL navigation (REQ-WEB-020)', () => {
  it('follows the immediate child-groups affordance, never a recursive tree', async () => {
    let renders = 0;
    const halClient = {
      fetchRoot: async () => ({ href: '/api/v1/groups', _links: {} }),
      fetchHref: async (href) => ({
        href,
        _links: {
          'child-groups': { href: '/api/v1/groups/2' },
          repositories: { href: '/api/v1/groups/1/repositories' },
        },
      }),
    };
    const rootEl = { dataset: {} };
    const router = createRouter({ rootEl, halClient, render: () => { renders += 1; } });
    await router.goGroup('/api/v1/groups/1', 'Engineering', []);
    const state = router.state();
    expect(state.childGroupsHref).toBe('/api/v1/groups/2');
    expect(state.breadcrumbs[0].href).toBe('/api/v1/groups/1');
    expect(renders).toBeGreaterThan(0);
  });
});
