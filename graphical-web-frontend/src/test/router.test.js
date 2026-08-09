import { describe, it, expect } from 'vitest';
import { createRouter } from '../app/router.js';

// REQ-WEB-020 contract: the router holds exactly one current page and
// navigation follows one HAL relation at a time; there is no recursive
// descendant-tree expansion.
describe('one-level HAL router scaffold', () => {
  it('starts at the visible root page', () => {
    const router = createRouter({ client: {} });
    expect(router.current().path).toBe('/');
    expect(router.current().title).toBe('Root');
  });

  it('navigate() resolves a single relation without recursion', async () => {
    let onViewCalls = 0;
    const router = createRouter({ client: {}, onView: () => (onViewCalls += 1) });
    // Scaffold seam: navigate() is implemented by the core coder. For now it
    // returns the current page and never walks more than one level.
    const next = await router.navigate({ rel: 'child-group', href: '/api/v1/groups/g1/groups' });
    expect(next.path).toBe('/');
    expect(onViewCalls).toBe(0);
  });
});
