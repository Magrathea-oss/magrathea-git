import { describe, expect, it, vi } from 'vitest';
import { createRouteHistory } from './route-history.js';
import { format } from './route-codec.js';
import { createRouter } from './router.js';

const ROOT_GROUP_ID = '11111111-2222-3333-4444-555555555555';
const CHILD_GROUP_ID = '22222222-3333-4444-5555-666666666666';
const OTHER_GROUP_ID = '99999999-8888-7777-6666-555555555555';
const REPOSITORY_ID = '33333333-4444-5555-6666-777777777777';
const COMMIT_ID = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa';
const OTHER_COMMIT_ID = 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const REPOSITORIES_REL = 'urn:magrathea-git:rel:repositories-navigation';

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

function group({ id, route, parentGroupId = null }) {
  return {
    groupId: id,
    slug: route.split('/').at(-1),
    route,
    ...(parentGroupId == null ? {} : { parentGroupId }),
    children: [],
    _links: { self: { href: `/api/groups/${id}` } },
  };
}

const rootGroup = group({ id: ROOT_GROUP_ID, route: 'manticore' });
const childGroup = group({
  id: CHILD_GROUP_ID,
  route: 'manticore/magrathea',
  parentGroupId: ROOT_GROUP_ID,
});
const repository = {
  repositoryId: REPOSITORY_ID,
  name: 'git',
  canonicalPath: 'manticore/magrathea/git',
  parentGroupId: CHILD_GROUP_ID,
  _links: {
    self: { href: `/api/repositories/${REPOSITORY_ID}` },
    [REPOSITORIES_REL]: { href: `/api/groups/${CHILD_GROUP_ID}/repositories` },
    [CODE_TREE_REL]: { href: `/api/repositories/${REPOSITORY_ID}/tree` },
    [COMMITS_REL]: { href: `/api/repositories/${REPOSITORY_ID}/commits` },
    [PULL_REQUESTS_REL]: { href: `/api/repositories/${REPOSITORY_ID}/pull-requests` },
  },
};

function createBrowserBoundary(initialHash = '#/groups') {
  const location = { pathname: '/app/index.html', search: '', hash: initialHash };
  const listeners = new Map();
  const entries = [initialHash];
  let index = 0;

  function setHash(url) {
    const start = String(url).indexOf('#');
    location.hash = start === -1 ? '' : String(url).slice(start);
  }

  function emit(type) {
    for (const listener of listeners.get(type) ?? []) listener({ type });
  }

  const eventTarget = {
    addEventListener(type, listener) {
      listeners.set(type, [...(listeners.get(type) ?? []), listener]);
    },
    removeEventListener(type, listener) {
      listeners.set(type, (listeners.get(type) ?? []).filter((item) => item !== listener));
    },
  };
  const history = {
    pushState: vi.fn((_state, _title, url) => {
      setHash(url);
      entries.splice(index + 1);
      entries.push(location.hash);
      index = entries.length - 1;
    }),
    replaceState: vi.fn((_state, _title, url) => {
      setHash(url);
      entries[index] = location.hash;
    }),
    back() {
      if (index === 0) return;
      index -= 1;
      location.hash = entries[index];
      emit('popstate');
      emit('hashchange');
    },
    forward() {
      if (index >= entries.length - 1) return;
      index += 1;
      location.hash = entries[index];
      emit('popstate');
      emit('hashchange');
    },
    open(hash) {
      location.hash = hash;
      entries.splice(index + 1);
      entries.push(hash);
      index = entries.length - 1;
      emit('popstate');
      emit('hashchange');
    },
  };
  return { location, history, eventTarget, entries };
}

function createHalClient(overrides = {}) {
  const calls = [];
  const client = {
    calls,
    async fetchRoot() {
      calls.push(['root']);
      return {
        groups: [rootGroup],
        _links: { self: { href: '/api/groups' } },
      };
    },
    async fetchHref(href) {
      calls.push(['href', href]);
      if (href === `/api/groups/${ROOT_GROUP_ID}`) return rootGroup;
      if (href === `/api/groups/${CHILD_GROUP_ID}`) return childGroup;
      if (href === `/api/groups/${OTHER_GROUP_ID}`) {
        return group({ id: OTHER_GROUP_ID, route: 'other' });
      }
      if (href === `/api/repositories/${REPOSITORY_ID}`) return repository;
      throw new Error(`unexpected href ${href}`);
    },
    async fetchRepos(href) {
      calls.push(['repositories', href]);
      return {
        repositories: href.endsWith(CHILD_GROUP_ID) ? [repository] : [],
        _links: { self: { href: `${href}/repositories` } },
      };
    },
    async fetchTree(href, path) {
      calls.push(['tree', href, path]);
      return {
        ref: 'refs/heads/main',
        commitId: COMMIT_ID,
        treePath: path,
        entries: [
          { path: 'project.md', kind: 'FILE' },
          { path: 'src', kind: 'TREE' },
        ],
      };
    },
    async fetchCommits(href) {
      calls.push(['commits', href]);
      return {
        ref: 'refs/heads/main',
        capturedTip: COMMIT_ID,
        commits: [
          { objectId: COMMIT_ID, parents: [OTHER_COMMIT_ID] },
          { objectId: OTHER_COMMIT_ID, parents: [] },
        ],
      };
    },
    async fetchFile(repositoryId, commitId, path) {
      calls.push(['file', repositoryId, commitId, path]);
      return {
        repositoryId,
        commitId,
        path,
        content: 'UHJvamVjdCBjb250ZW50',
      };
    },
    async fetchPullRequests(href) {
      calls.push(['pull-requests', href]);
      return { repositoryId: REPOSITORY_ID, pullRequests: ['42'] };
    },
    async fetchPullRequest(href, pullRequestId) {
      calls.push(['pull-request', href, pullRequestId]);
      return {
        repositoryId: REPOSITORY_ID,
        pullRequestId,
        title: 'Canonical routing',
        status: 'OPEN',
      };
    },
  };
  return Object.assign(client, overrides);
}

function createHarness(initialHash, overrides = {}) {
  const boundary = createBrowserBoundary(initialHash);
  const routeHistory = createRouteHistory(boundary);
  const halClient = createHalClient(overrides);
  const states = [];
  const router = createRouter({
    rootEl: {},
    halClient,
    routeHistory,
    render: (state) => states.push(state),
  });
  return {
    boundary,
    routeHistory,
    halClient,
    states,
    router,
    current: () => states.at(-1),
  };
}

function expectCanonicalRepositoryContext(state) {
  expect(state.representation).toBe(repository);
  expect(state.representation).toMatchObject({
    repositoryId: REPOSITORY_ID,
    parentGroupId: CHILD_GROUP_ID,
    name: 'git',
    canonicalPath: 'manticore/magrathea/git',
    _links: {
      self: { href: `/api/repositories/${REPOSITORY_ID}` },
      [REPOSITORIES_REL]: { href: `/api/groups/${CHILD_GROUP_ID}/repositories` },
    },
  });
  expect(state.title).toBe('git');
  expect(state.breadcrumbs.map((crumb) => crumb.title)).toEqual([
    'Groups',
    'manticore',
    'magrathea',
    'git',
  ]);
  expect(state.breadcrumbs.slice(1).map((crumb) => ({
    title: crumb.title,
    href: crumb.href,
    resourceHref: crumb.resourceHref,
  }))).toEqual([
    {
      title: 'manticore',
      href: `#/groups/${ROOT_GROUP_ID}`,
      resourceHref: `/api/groups/${ROOT_GROUP_ID}`,
    },
    {
      title: 'magrathea',
      href: `#/groups/${CHILD_GROUP_ID}`,
      resourceHref: `/api/groups/${CHILD_GROUP_ID}`,
    },
    {
      title: 'git',
      href: state.routeHref,
      resourceHref: `/api/repositories/${REPOSITORY_ID}`,
    },
  ]);
  expect(state.parentGroup).toBe(childGroup);
  expect(state.parentGroup).toMatchObject({
    groupId: CHILD_GROUP_ID,
    route: 'manticore/magrathea',
  });
}

describe('canonical direct-open and reload restoration', () => {
  it('treats /api/groups and #/groups as the root collection without fetching /api/groups/repositories', async () => {
    const harness = createHarness('#/groups');
    await harness.router.start();

    expect(harness.current()).toMatchObject({
      kind: 'groups',
      title: 'Groups',
      routeHref: '#/groups',
      offline: false,
    });
    expect(harness.current().breadcrumbs).toEqual([
      expect.objectContaining({ title: 'Groups', kind: 'groups', href: '#/groups' }),
    ]);
    expect(harness.halClient.calls).toEqual([['root']]);

    await harness.router.goGroup('/api/groups', 'Groups', []);
    expect(harness.halClient.calls.filter(([kind]) => kind === 'repositories')).toEqual([]);
    expect(harness.boundary.location.hash).toBe('#/groups');
  });

  it('restores a copied group route and reconstructs its full parent trail from representations', async () => {
    const harness = createHarness(format({ kind: 'group', groupId: CHILD_GROUP_ID }));
    await harness.router.start();

    expect(harness.current()).toMatchObject({
      kind: 'groups',
      title: 'magrathea',
      routeHref: `#/groups/${CHILD_GROUP_ID}`,
      offline: false,
    });
    expect(harness.current().breadcrumbs.map((crumb) => crumb.title)).toEqual([
      'Groups',
      'manticore',
      'magrathea',
    ]);
    expect(harness.current().representation).toBe(childGroup);
    expect(harness.current().breadcrumbs[2]).toMatchObject({
      groupId: CHILD_GROUP_ID,
      href: `#/groups/${CHILD_GROUP_ID}`,
      resourceHref: `/api/groups/${CHILD_GROUP_ID}`,
      representation: childGroup,
    });
    expect(harness.halClient.calls).toContainEqual(['href', `/api/groups/${ROOT_GROUP_ID}`]);
  });

  it.each([
    [
      'repository Code',
      { kind: 'repository-code', repositoryId: REPOSITORY_ID },
      (state) => expect(state.section).toBe('code'),
    ],
    [
      'repository Commits',
      { kind: 'repository-commits', repositoryId: REPOSITORY_ID },
      (state) => expect(state.section).toBe('commits'),
    ],
    [
      'commit detail',
      { kind: 'repository-commit', repositoryId: REPOSITORY_ID, objectId: COMMIT_ID },
      (state) => expect(state.commitDetail?.representation?.objectId).toBe(COMMIT_ID),
    ],
    [
      'blob',
      {
        kind: 'repository-blob',
        repositoryId: REPOSITORY_ID,
        commitId: COMMIT_ID,
        pathSegments: ['project.md'],
      },
      (state) => expect(state.blob?.representation).toMatchObject({
        commitId: COMMIT_ID,
        path: 'project.md',
      }),
    ],
    [
      'pull-request collection',
      { kind: 'repository-pull-requests', repositoryId: REPOSITORY_ID },
      (state) => expect(state.pullRequests?.representation?.pullRequests).toEqual(['42']),
    ],
    [
      'pull-request detail',
      {
        kind: 'repository-pull-request',
        repositoryId: REPOSITORY_ID,
        pullRequestId: '42',
      },
      (state) => expect(state.pullRequestDetail?.representation).toMatchObject({
        pullRequestId: '42',
        status: 'OPEN',
      }),
    ],
  ])('restores %s on direct open and a fresh router reload', async (_name, descriptor, assertion) => {
    const hash = format(descriptor);
    const first = createHarness(hash);
    await first.router.start();
    expectCanonicalRepositoryContext(first.current());
    expect(first.current().routeHref).toBe(hash);
    assertion(first.current());
    first.router.dispose();

    const reloadedStates = [];
    const reloaded = createRouter({
      rootEl: {},
      halClient: first.halClient,
      routeHistory: createRouteHistory(first.boundary),
      render: (state) => reloadedStates.push(state),
    });
    await reloaded.start();
    expectCanonicalRepositoryContext(reloadedStates.at(-1));
    expect(reloadedStates.at(-1).routeHref).toBe(hash);
    assertion(reloadedStates.at(-1));
    reloaded.dispose();
  });

  it('restores malformed group label context as unavailable without changing its UUID route or HAL identity', async () => {
    const malformedGroup = { ...childGroup, route: 'manticore//magrathea' };
    const hash = format({ kind: 'group', groupId: CHILD_GROUP_ID });
    const harness = createHarness(hash, {
      fetchHref: async (href) => {
        if (href === `/api/groups/${CHILD_GROUP_ID}`) return malformedGroup;
        if (href === `/api/groups/${ROOT_GROUP_ID}`) return rootGroup;
        throw new Error(`unexpected href ${href}`);
      },
    });

    await harness.router.start();

    expect(harness.current()).toMatchObject({
      kind: 'groups',
      title: 'Group label unavailable',
      routeHref: hash,
      representation: malformedGroup,
    });
    expect(harness.current().contextError).toMatch(/display label.*malformed-canonical-path/i);
    expect(harness.current().breadcrumbs.at(-1)).toMatchObject({
      title: 'Group label unavailable',
      groupId: CHILD_GROUP_ID,
      href: hash,
      resourceHref: `/api/groups/${CHILD_GROUP_ID}`,
      representation: malformedGroup,
    });
  });

  it('restores a repository name/path mismatch as unavailable without guessing its name or changing canonical identity', async () => {
    const mismatched = {
      ...repository,
      canonicalPath: 'manticore/magrathea/not-git',
    };
    const hash = format({ kind: 'repository-code', repositoryId: REPOSITORY_ID });
    const harness = createHarness(hash, {
      fetchHref: async (href) => {
        if (href === `/api/repositories/${REPOSITORY_ID}`) return mismatched;
        if (href === `/api/groups/${CHILD_GROUP_ID}`) return childGroup;
        if (href === `/api/groups/${ROOT_GROUP_ID}`) return rootGroup;
        throw new Error(`unexpected href ${href}`);
      },
    });

    await harness.router.start();

    expect(harness.current()).toMatchObject({
      kind: 'repositories',
      title: 'Repository name unavailable',
      routeHref: hash,
      representation: mismatched,
    });
    expect(harness.current().contextError).toMatch(/display name.*local-name-mismatch/i);
    expect(harness.current().breadcrumbs.at(-1)).toMatchObject({
      title: 'Repository name unavailable',
      repositoryId: REPOSITORY_ID,
      href: hash,
      resourceHref: `/api/repositories/${REPOSITORY_ID}`,
      representation: mismatched,
    });
    expect(harness.current().representation.canonicalPath)
      .toBe('manticore/magrathea/not-git');
  });

  it('discloses a repository canonical-namespace mismatch against resolved parent context', async () => {
    const mismatchedNamespace = {
      ...repository,
      canonicalPath: 'other/magrathea/git',
    };
    const hash = format({ kind: 'repository-code', repositoryId: REPOSITORY_ID });
    const harness = createHarness(hash, {
      fetchHref: async (href) => {
        if (href === `/api/repositories/${REPOSITORY_ID}`) return mismatchedNamespace;
        if (href === `/api/groups/${CHILD_GROUP_ID}`) return childGroup;
        if (href === `/api/groups/${ROOT_GROUP_ID}`) return rootGroup;
        throw new Error(`unexpected href ${href}`);
      },
    });

    await harness.router.start();

    expect(harness.current().title).toBe('git');
    expect(harness.current().routeHref).toBe(hash);
    expect(harness.current().contextError).toMatch(/canonical namespace.*parent context/i);
    expect(harness.current().representation).toBe(mismatchedNamespace);
  });
});

describe('canonical browser history and race safety', () => {
  it('restores back and forward destinations without recursively pushing history entries', async () => {
    const harness = createHarness('#/groups');
    await harness.router.start();
    await harness.router.goGroup(childGroup, null, []);
    await harness.router.goRepository(repository, null, []);
    await harness.router.goCommits();

    expect(harness.boundary.location.hash)
      .toBe(format({ kind: 'repository-commits', repositoryId: REPOSITORY_ID }));
    const pushCount = harness.boundary.history.pushState.mock.calls.length;

    harness.boundary.history.back();
    await vi.waitFor(() => {
      expect(harness.current().routeHref)
        .toBe(format({ kind: 'repository-code', repositoryId: REPOSITORY_ID }));
      expect(harness.current().section).toBe('code');
    });
    expect(harness.boundary.history.pushState).toHaveBeenCalledTimes(pushCount);

    harness.boundary.history.forward();
    await vi.waitFor(() => {
      expect(harness.current().routeHref)
        .toBe(format({ kind: 'repository-commits', repositoryId: REPOSITORY_ID }));
      expect(harness.current().section).toBe('commits');
    });
    expect(harness.boundary.history.pushState).toHaveBeenCalledTimes(pushCount);
  });

  it('rejects a stale direct-open response after a newer history destination wins', async () => {
    const stale = deferred();
    const firstGroup = group({ id: CHILD_GROUP_ID, route: 'stale/child' });
    const secondGroup = group({ id: OTHER_GROUP_ID, route: 'other' });
    const harness = createHarness(format({ kind: 'group', groupId: CHILD_GROUP_ID }), {
      fetchHref: async (href) => {
        if (href === `/api/groups/${CHILD_GROUP_ID}`) return stale.promise;
        if (href === `/api/groups/${OTHER_GROUP_ID}`) return secondGroup;
        throw new Error(`unexpected href ${href}`);
      },
    });

    const firstNavigation = harness.router.start();
    harness.boundary.history.open(format({ kind: 'group', groupId: OTHER_GROUP_ID }));
    await vi.waitFor(() => {
      expect(harness.current()?.representation?.groupId).toBe(OTHER_GROUP_ID);
      expect(harness.current()?.title).toBe('other');
    });

    stale.resolve(firstGroup);
    await firstNavigation;
    expect(harness.current().representation.groupId).toBe(OTHER_GROUP_ID);
    expect(harness.current().routeHref)
      .toBe(format({ kind: 'group', groupId: OTHER_GROUP_ID }));
  });

  it('discloses a failed direct resource load without showing a different destination', async () => {
    const descriptor = { kind: 'repository-code', repositoryId: REPOSITORY_ID };
    const harness = createHarness(format(descriptor), {
      fetchHref: async () => { throw new Error('forbidden'); },
    });

    await harness.router.start();

    expect(harness.current()).toMatchObject({
      kind: 'repositories',
      routeHref: format(descriptor),
      offline: true,
    });
    expect(harness.current().representation.repositoryId).toBe(REPOSITORY_ID);
    expect(harness.current().representation.canonicalPath).toBeUndefined();
  });

  it('bounds and cycle-protects group parent traversal', async () => {
    const cyclicParent = group({
      id: ROOT_GROUP_ID,
      route: 'cycle/root',
      parentGroupId: CHILD_GROUP_ID,
    });
    let fetchCount = 0;
    const harness = createHarness(format({ kind: 'group', groupId: CHILD_GROUP_ID }), {
      fetchHref: async (href) => {
        fetchCount += 1;
        if (href.endsWith(CHILD_GROUP_ID)) return childGroup;
        if (href.endsWith(ROOT_GROUP_ID)) return cyclicParent;
        throw new Error(`unexpected href ${href}`);
      },
    });

    await harness.router.start();

    expect(harness.current().contextError).toMatch(/cycle/i);
    expect(fetchCount).toBeLessThanOrEqual(2);
    expect(harness.current().title).toBe('magrathea');
  });
});
