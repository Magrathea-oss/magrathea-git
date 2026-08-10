import { describe, it, expect, vi } from 'vitest';
import { createRouter } from './router.js';

describe('router live navigation (REQ-WEB-020)', () => {
  it('goHome renders the root group listing from the live backend', async () => {
    let rendered = null;
    const halClient = {
      fetchRoot: async () => ({ groups: [{ slug: 'engineering' }], _links: {} }),
      fetchHref: async () => null,
      fetchRepos: async () => null,
    };
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });
    await router.goHome();

    expect(rendered.kind).toBe('groups');
    expect(rendered.offline).toBe(false);
    expect(rendered.representation.groups[0].slug).toBe('engineering');
  });

  it('goGroup fetches the group detail and its repositories listing', async () => {
    const calls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => {
        calls.push('href:' + href);
        return { slug: 'backend', children: [{ slug: 'billing' }], _links: {} };
      },
      fetchRepos: async (href) => {
        calls.push('repos:' + href);
        return { repositories: [{ name: 'magrathea-core' }] };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });
    await router.goGroup('/api/groups/1', 'Backend', []);

    expect(calls).toContain('href:/api/groups/1');
    expect(calls).toContain('repos:/api/groups/1');
    expect(rendered.kind).toBe('groups');
    expect(rendered.representation.children[0].slug).toBe('billing');
    expect(rendered.repositories.repositories[0].name).toBe('magrathea-core');
  });

  it('falls back to sample data when the backend is offline', async () => {
    const halClient = {
      fetchRoot: async () => { throw new Error('offline'); },
      fetchHref: async () => null,
      fetchRepos: async () => null,
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });
    await router.goHome();

    expect(rendered.offline).toBe(true);
    expect(rendered.representation).toBeTruthy();
  });
});
