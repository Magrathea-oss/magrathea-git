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

  it('presents an empty truthful representation when the backend is offline', async () => {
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

  it('createRepository posts the repository-listing create-* href to the client then reloads the live parent group', async () => {
    // The repository create form passes the advertised create-repository href on the
    // repository-listing surface (router state create.repository) to the client, not a
    // group href: the client fetches that listing, reads its advertised create-repository
    // link, and POSTs there. After a successful create the router reloads the live parent
    // group (derived group href) so the new repository appears.
    const calls = [];
    const hrefCalls = [];
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/road-runner',
      parentGroupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
      _links: {
        self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' },
        'urn:magrathea-git:rel:repositories-navigation': {
          href: '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
        },
        'urn:magrathea-git:rel:create-repository': {
          href: '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
        },
      },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => {
        hrefCalls.push(href);
        return { slug: 'engineering', children: [], _links: {} };
      },
      fetchRepos: async () => ({ repositories: [{ name: 'comet-store' }] }),
      createRepository: async (href, name) => {
        calls.push('create-repo:' + href + ':' + name);
        return { name };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.createRepository(
      '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
      'comet-store',
    );

    expect(calls).toEqual([
      'create-repo:/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories:comet-store',
    ]);
    // goRepository now fetches the repository detail through its advertised self link
    // (REQ-WEB-001); the createRepository reload still targets the derived parent
    // group href, never the repository-listing create-* href passed for submission.
    expect(hrefCalls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555',
      '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
    ]);
    expect(rendered.kind).toBe('groups');
    expect(rendered.representation.children).toEqual([]);
    expect(rendered.repositories.repositories.map((r) => r.name)).toContain('comet-store');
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

  it('exposes the advertised create-subgroup href and never the create-repository href on the group state', async () => {
    // The real backend group detail advertises ONLY self + child-groups-navigation
    // + create-subgroup; it NEVER advertises create-repository or
    // repositories-navigation (REQ-WEB-020 reconciliation). The router must read
    // create.subgroup from the group detail and must never derive create.repository
    // from the group representation.
    const group = {
      slug: 'engineering',
      children: [],
      _links: {
        'urn:magrathea-git:rel:create-subgroup': { href: '/api/groups/1/children' },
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
    expect(rendered.create.repository).toBeNull();
  });

  it('goGroup exposes the create-repository affordance from the fetched repository-listing representation, and createRepository posts to it then reloads the live group', async () => {
    // The real backend group detail advertises ONLY self + child-groups-navigation
    // + create-subgroup; it NEVER advertises create-repository. The repository create
    // affordance is therefore read from the fetched repository-listing representation
    // (state.repositories), never from the group representation. groupHref stays the
    // navigation target for the post-create reload.
    const group = {
      slug: 'engineering',
      children: [],
      _links: { self: { href: '/api/groups/1' } },
    };
    const listing = {
      repositories: [],
      _links: {
        'urn:magrathea-git:rel:create-repository': {
          href: '/api/groups/1/repositories',
        },
      },
    };
    const calls = [];
    const hrefCalls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => {
        hrefCalls.push(href);
        return group;
      },
      fetchRepos: async () => listing,
      createRepository: async (href, name) => {
        calls.push('create-repo:' + href + ':' + name);
        return { name };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goGroup('/api/groups/1', 'engineering', []);

    // The repository create affordance comes from the repository-listing surface
    // (state.repositories), never from the group detail, which advertises no
    // create-repository link (REQ-WEB-020 reconciliation).
    expect(rendered.create.repository).toBe('/api/groups/1/repositories');
    // groupHref stays the navigation target for the post-create reload.
    expect(rendered.groupHref).toBe('/api/groups/1');

    await router.createRepository('/api/groups/1/repositories', 'comet-store');
    expect(calls).toEqual(['create-repo:/api/groups/1/repositories:comet-store']);
    // The reload targets the live parent group, not the repository-listing create-* href.
    expect(hrefCalls).toContain('/api/groups/1');
  });

  it('goRepository derives the create-repository affordance, group context, and repositories-navigation from the repository-listing representation', async () => {
    // The real backend repository-listing/detail representation advertises
    // repositories-navigation + create-repository at the group's repository-listing
    // href (REQ-WEB-021/028). The repository view derives create.repository from that
    // advertised affordance, exposes repositories-navigation for one-level
    // navigation, and derives the needed parent group href from the advertised link.
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      parentGroupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
      _links: {
        self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' },
        'urn:magrathea-git:rel:repositories-navigation': {
          href: '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
        },
        'urn:magrathea-git:rel:create-repository': {
          href: '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
        },
      },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => null,
      fetchRepos: async () => null,
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);

    expect(rendered.kind).toBe('repositories');
    expect(rendered.create.repository)
      .toBe('/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories');
    expect(rendered.groupHref)
      .toBe('/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d');
    expect(rendered.repositoriesNavigation.href)
      .toBe('/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories');
  });

  it('goRepository exposes no create-repository affordance when the repository-listing representation does not advertise it (one-level navigation follows advertised links only)', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      parentGroupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
      _links: {
        self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' },
        'urn:magrathea-git:rel:repositories-navigation': {
          href: '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories',
        },
      },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => null,
      fetchRepos: async () => null,
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);

    expect(rendered.create.repository).toBeNull();
    // The parent group href is still derived from the advertised
    // repositories-navigation link, but the repository create form stays absent
    // because create.repository is null (no advertised create-repository affordance).
    expect(rendered.groupHref)
      .toBe('/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d');
    expect(rendered.repositoriesNavigation.href)
      .toBe('/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories');
  });
});

describe('router repository code-view navigation (REQ-WEB-001)', () => {
  it('goRepository fetches the repository detail via the advertised self link and exposes code-tree/commits/pull-requests affordances', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      parentGroupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      parentGroupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
      _links: {
        self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' },
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
        'urn:magrathea-git:rel:commits': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/commits' },
        'urn:magrathea-git:rel:pull-requests': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests' },
      },
    };
    const hrefCalls = [];
    const treeCalls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async (href) => {
        hrefCalls.push(href);
        if (href === '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d') {
          return {
            groupId: 'a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
            slug: 'platform',
            route: 'engineering/platform',
            children: [],
            _links: { self: { href } },
          };
        }
        return detail;
      },
      fetchRepos: async () => null,
      fetchTree: async (href, path) => {
        treeCalls.push(`${href}:${path}`);
        return { entries: [], _links: {} };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);

    expect(hrefCalls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555',
      '/api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d',
    ]);
    expect(rendered.kind).toBe('repositories');
    expect(rendered.representation).toBe(detail);
    expect(rendered.code.tree)
      .toBe('/api/repositories/11111111-2222-3333-4444-555555555555/tree');
    expect(rendered.code.commits)
      .toBe('/api/repositories/11111111-2222-3333-4444-555555555555/commits');
    expect(rendered.code.pullRequests)
      .toBe('/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests');
    expect(rendered.section).toBe('code');
    // The root file tree is loaded through the advertised code-tree link (one level at a time).
    expect(treeCalls).toEqual(['/api/repositories/11111111-2222-3333-4444-555555555555/tree:']);
  });

  it('goRepository stays truthful when the detail fetch fails or no self link is advertised', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => { throw new Error('offline'); },
      fetchRepos: async () => null,
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);

    expect(rendered.offline).toBe(true);
    expect(rendered.representation).toBe(repository);
  });

  it('goCommits follows the advertised commits href and loads the commit history surface', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
        'urn:magrathea-git:rel:commits': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/commits' },
      },
    };
    const calls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async () => ({ entries: [], _links: {} }),
      fetchCommits: async (href) => {
        calls.push('commits:' + href);
        return { commits: [{ objectId: 'abc123', parents: [] }], _links: {} };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.goCommits();

    expect(calls).toEqual(['commits:/api/repositories/11111111-2222-3333-4444-555555555555/commits']);
    expect(rendered.section).toBe('commits');
    expect(rendered.commits.representation.commits[0].objectId).toBe('abc123');
  });

  it('openDirectory fetches the file tree one level at a time through the advertised code-tree link', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
      },
    };
    const treeCalls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async (href, path) => {
        treeCalls.push(`${href}:${path}`);
        return { entries: [{ path: 'App.java', kind: 'FILE' }], _links: {} };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.openDirectory('src/main');

    expect(treeCalls).toContain('/api/repositories/11111111-2222-3333-4444-555555555555/tree:src/main');
    expect(rendered.section).toBe('code');
    expect(rendered.tree.representation.entries[0].path).toBe('App.java');
  });

  it('openFile opens the documented blob surface with the captured commit id and path', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
      },
    };
    const fileCalls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async () => ({
        commitId: 'abc123',
        entries: [],
        _links: {},
      }),
      fetchFile: async (repositoryId, commitId, path) => {
        fileCalls.push(`${repositoryId}:${commitId}:${path}`);
        return { content: '', path, _links: {} };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.openFile('src/main/App.java');

    expect(fileCalls).toEqual(['11111111-2222-3333-4444-555555555555:abc123:src/main/App.java']);
    expect(rendered.section).toBe('code');
    expect(rendered.blob.representation.path).toBe('src/main/App.java');
  });

  it('goPullRequests fetches the live open-PR listing from the advertised pull-requests link (REQ-WEB-002)', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
        'urn:magrathea-git:rel:pull-requests': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests' },
      },
    };
    const calls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async () => ({ entries: [], _links: {} }),
      fetchPullRequests: async (href) => {
        calls.push('pull-requests:' + href);
        return {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          canonicalPath: 'engineering/platform/road-runner',
          pullRequests: ['42'],
          _links: {},
        };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.goPullRequests();

    expect(rendered.section).toBe('pull-requests');
    expect(calls).toEqual([
      'pull-requests:/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
    ]);
    expect(rendered.pullRequests.representation.pullRequests).toEqual(['42']);
    expect(rendered.pullRequests.offline).toBe(false);
  });

  it('openPullRequest fetches and renders the PR detail while preserving repository context (REQ-WEB-002)', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
        'urn:magrathea-git:rel:pull-requests': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests' },
      },
    };
    const prCalls = [];
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async () => ({ entries: [], _links: {} }),
      fetchPullRequests: async () => ({
        repositoryId: '11111111-2222-3333-4444-555555555555',
        pullRequests: ['42'],
        _links: {},
      }),
      fetchPullRequest: async (href, id) => {
        prCalls.push(`${href}:${id}`);
        return {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          canonicalPath: 'engineering/platform/road-runner',
          pullRequestId: '42',
          sourceRef: 'feature/roadmap',
          targetRef: 'main',
          status: 'OPEN',
          title: 'Add roadmap',
          _links: {},
        };
      },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.goPullRequests();
    await router.openPullRequest('42');

    expect(rendered.section).toBe('pull-requests');
    expect(prCalls).toEqual([
      '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests:42',
    ]);
    expect(rendered.pullRequestDetail.representation.pullRequestId).toBe('42');
    expect(rendered.pullRequestDetail.representation.title).toBe('Add roadmap');
    // Repository context is preserved: the PR detail still carries the repository identity.
    expect(rendered.representation).toBe(detail);
    expect(rendered.code.pullRequests)
      .toBe('/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests');
  });

  it('goPullRequests stays truthful (offline) when the repository advertises no pull-requests link', async () => {
    const repository = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
    };
    const detail = {
      repositoryId: '11111111-2222-3333-4444-555555555555',
      name: 'road-runner',
      canonicalPath: 'engineering/platform/road-runner',
      _links: {
        'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
      },
    };
    const halClient = {
      fetchRoot: async () => null,
      fetchHref: async () => detail,
      fetchRepos: async () => null,
      fetchTree: async () => ({ entries: [], _links: {} }),
      fetchPullRequests: async () => { throw new Error('should not be called'); },
    };
    let rendered = null;
    const router = createRouter({ rootEl: {}, halClient, render: (s) => { rendered = s; } });

    await router.goRepository(repository, 'road-runner', []);
    await router.goPullRequests();

    expect(rendered.section).toBe('pull-requests');
    expect(rendered.pullRequests.representation).toBeNull();
    expect(rendered.pullRequests.offline).toBe(true);
  });
});
