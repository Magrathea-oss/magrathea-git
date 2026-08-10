import { describe, it, expect } from 'vitest';
import { createRouter } from './router.js';

const rootEl = { dataset: {} };
let renderCalls = 0;
const halClient = {
  fetchRoot: async () => ({ href: '/api/v1/groups', _links: {} }),
  fetchHref: async () => ({ name: 'child', _links: { 'child-groups': { href: '/api/v1/groups/2' }, repositories: { href: '/api/v1/groups/2/repositories' } } }),
};
const router = createRouter({ rootEl, halClient, render: () => { renderCalls += 1; } });

describe('router one-level HAL navigation (REQ-WEB-020)', () => {
  it('follows the immediate child-groups affordance, never a recursive tree', async () => {
    await router.goGroup('/api/v1/groups/1', 'Engineering', []);
    const state = router.state();
    expect(state.childGroupsHref).toBe('/api/v1/groups/2');
    expect(state.breadcrumbs[0].href).toBe('/api/v1/groups/1');
    expect(renderCalls).toBeGreaterThan(0);
  });
});
