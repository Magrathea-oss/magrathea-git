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

describe('router create actions (REQ-WEB-020)', () => {
  it('createRootGroup posts to the client then reloads the live root listing with the new item', async () => {
    const calls = [];
    const halClient = {
      fetchRoot: async () => ({ groups: [{ slug: 'engineering' }, { slug: 'billing' }], _links: {} }),
      fetchHref: async () => null,
      fetchRepos: async () => null,
      createRootGroup: async (slug) => { calls.push('create-root:' + slug); return { slug }; },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.createRootGroup('billing');

    expect(calls).toEqual(['create-root:billing']);
    expect(rendered.kind).toBe('groups');
    expect(rendered.representation.groups.map((g) => g.slug)).toContain('billing');
  });

  it('createSubgroup posts to the client then reloads the live group listing with the new child', async () => {
    const calls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => ({ slug: 'engineering', children: [{ slug: 'platform' }], _links: {} }),
      fetchRepos: async () => ({ repositories: [] }),
      createSubgroup: async (href, slug) => { calls.push('create-sub:' + href + ':' + slug); return { slug }; },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.createSubgroup('/api/groups/1', 'platform');

    expect(calls).toEqual(['create-sub:/api/groups/1:platform']);
    expect(rendered.kind).toBe('groups');
    expect(rendered.representation.children.map((c) => c.slug)).toContain('platform');
  });

  it('createRepository posts to the client then reloads the live group listing with the new repository', async () => {
    const calls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => ({ slug: 'engineering', children: [], _links: {} }),
      fetchRepos: async () => ({ repositories: [{ name: 'road-runner' }] }),
      createRepository: async (href, name) => { calls.push('create-repo:' + href + ':' + name); return { name }; },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.createRepository('/api/groups/1', 'road-runner');

    expect(calls).toEqual(['create-repo:/api/groups/1:road-runner']);
    expect(rendered.kind).toBe('groups');
    expect(rendered.representation.children).toEqual([]);
    expect(rendered.repositories.repositories.map((r) => r.name)).toContain('road-runner');
  });

  it('exposes the advertised create-root-group href on the home state', async () => {
    const halClient = {
      fetchRoot: async () => ({
        groups: [],
        _links: { 'urn:magrathea-git:rel:create-root-group': { href: '/api/groups/create' } },
      }),
      fetchHref: async () => null,
      fetchRepos: async () => null,
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goHome();

    expect(rendered.create.rootGroup).toBe('/api/groups/create');
  });

  it('exposes the advertised create-subgroup and create-repository hrefs on the group state', async () => {
    const group = {
      slug: 'engineering',
      children: [],
      _links: {
        'urn:magrathea-git:rel:create-subgroup': { href: '/api/groups/1/children' },
        'urn:magrathea-git:rel:create-repository': { href: '/api/groups/1/repositories' },
      },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => group,
      fetchRepos: async () => ({ repositories: [] }),
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goGroup('/api/groups/1', 'engineering', []);

    expect(rendered.create.subgroup).toBe('/api/groups/1/children');
    expect(rendered.create.repository).toBe('/api/groups/1/repositories');
  });
});
