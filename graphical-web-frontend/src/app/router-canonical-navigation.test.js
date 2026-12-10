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

describe('direct commit inspection', () => {
  const template = '/api/repositories/' + REPOSITORY_ID + '/commit{?commitId,parentId}';
  const detail = { repositoryId: REPOSITORY_ID, objectId: COMMIT_ID, parents: [OTHER_COMMIT_ID],
    base: OTHER_COMMIT_ID, message: 'Selected change', changes: [], truncated: false };

  function inspectionHarness(fetchCommitDetail, advertised = template) {
    const existing = createHalClient();
    return createHarness(format({ kind: 'repository-code', repositoryId: REPOSITORY_ID }), {
      async fetchHref(href) {
        const value = await existing.fetchHref(href);
        if (value !== repository) return value;
        return { ...value, _links: { ...value._links, 'urn:magrathea-git:rel:commit-detail': { href: advertised, templated: true } } };
      },
      fetchCommitDetail,
    });
  }

  it.each([{ repositoryId: OTHER_GROUP_ID }, { objectId: OTHER_COMMIT_ID }, { base: COMMIT_ID }])(
    'conceals a mismatched detail even when the history already contains the requested commit (%j)', async override => {
      const harness = inspectionHarness(async () => ({ ...detail, ...override }));
      await harness.router.start();
      await harness.router.goCommit(COMMIT_ID);
      expect(harness.current().commitDetail).toMatchObject({ offline: true, representation: null });
    });

  it('ignores the late response when a second commit is selected', async () => {
    const first = deferred();
    const second = { ...detail, objectId: OTHER_COMMIT_ID, parents: [], base: undefined };
    const harness = inspectionHarness((_, oid) => oid === COMMIT_ID ? first.promise : Promise.resolve(second));
    await harness.router.start();
    const initial = harness.router.goCommit(COMMIT_ID);
    await harness.router.goCommit(OTHER_COMMIT_ID);
    first.resolve(detail);
    await initial;
    expect(harness.current().commitDetail.representation).toEqual(second);
  });

  it.each([undefined, 'ignore-all'])('requires the returned whitespace selection to match the commit address (%s)', async returned => {
    const harness = inspectionHarness(async (_template, objectId, parentId, whitespace) => {
      expect([objectId, parentId, whitespace]).toEqual([COMMIT_ID, OTHER_COMMIT_ID, 'ignore-all']);
      return { ...detail, whitespace: returned };
    }, template.replace('parentId}', 'parentId,whitespace}'));
    await harness.router.start();
    await harness.router.goCommit(COMMIT_ID, OTHER_COMMIT_ID, 'ignore-all');
    expect(harness.current().commitDetail.offline).toBe(returned === undefined);
  });

  it.each([1, 2])('matches an advertised commit file page against the selected location (%s)', async returned => {
    const harness = inspectionHarness(async (_template, objectId, parentId, whitespace, filePage) => {
      expect([objectId, parentId, whitespace, filePage]).toEqual([COMMIT_ID, OTHER_COMMIT_ID, undefined, 2]);
      return { ...detail, filePage: returned, changedFilesTotal: 33, fileTraversalLimited: false, previousFilePage: 1,
        changes: [{ path: 'later.txt' }] };
    }, template.replace('parentId}', 'parentId,whitespace,filePage}'));
    await harness.router.start();
    await harness.router.goCommit(COMMIT_ID, OTHER_COMMIT_ID, undefined, 2);
    expect(harness.current().commitDetail.offline).toBe(returned === 1);
  });

  it.each([undefined, 'docs/'])('checks the returned commit file filter against the address (%s)', async returned => {
    const harness = inspectionHarness(async (_template, objectId, parentId, whitespace, filePage, fileFilter) => {
      expect([objectId, parentId, whitespace, filePage, fileFilter]).toEqual([COMMIT_ID, OTHER_COMMIT_ID, undefined, undefined, 'docs/']);
      return { ...detail, filePage: 1, changedFilesTotal: 0, fileTraversalLimited: false, fileFilter: returned };
    }, template.replace('parentId}', 'parentId,whitespace,filePage,fileFilter}'));
    await harness.router.start();
    await harness.router.goCommit(COMMIT_ID, OTHER_COMMIT_ID, undefined, undefined, 'docs/');
    expect(harness.current().commitDetail.offline).toBe(returned === undefined);
  });
});

describe('revision comparison', () => {
  const pair = { base: OTHER_COMMIT_ID, head: COMMIT_ID, method: 'direct' };
  const value = { repositoryId: REPOSITORY_ID, ...pair, graphStatus: 'COMPLETE', diffBase: pair.base,
    mergeBase: pair.base, commits: [{ objectId: COMMIT_ID }], changes: [], truncated: false, ahead: 1, behind: 0, commitPage: 1,
    filePage: 1, fileTraversalLimited: false, changedFilesTotal: 0 };
  const template = '/api/repositories/' + REPOSITORY_ID + '/compare{?base,head,method,commitPage,filePage,copies,path,whitespace}';
  function comparisonHarness(fetchComparison) {
    const existing = createHalClient();
    return createHarness(format({ kind: 'repository-code', repositoryId: REPOSITORY_ID }), {
      async fetchHref(href) {
        const detail = await existing.fetchHref(href);
        if (detail !== repository) return detail;
        return { ...detail, _links: { ...detail._links, 'urn:magrathea-git:rel:compare': { href: template } } };
      },
      fetchComparison,
    });
  }

  it.each([{ repositoryId: OTHER_GROUP_ID }, { head: OTHER_COMMIT_ID }, { base: COMMIT_ID },
    { method: 'merge-base' }, { diffBase: COMMIT_ID }, { commitPage: 2 }, { nextCommitPage: 2 },
    { filePage: 2 }, { nextFilePage: 2 }, { fileTraversalLimited: true }, { path: 'src' }])('conceals mismatched comparison %j', async override => {
    const harness = comparisonHarness(async () => ({ ...value, ...override }));
    await harness.router.start();
    await harness.router.goCompare(pair);
    expect(harness.current().comparison).toMatchObject({ offline: true, representation: null });
  });

  it('only publishes the literal path requested by the scoped comparison', async () => {
    let requestedPath;
    const harness = comparisonHarness(async (_template, _base, _head, _method, _commits, _files, _copies, path) => {
      requestedPath = path;
      return { ...value, path: 'another/path' };
    });
    await harness.router.start();
    await harness.router.goCompare({ ...pair, path: 'src/[literal] # ü.txt' });
    expect(requestedPath).toBe('src/[literal] # ü.txt');
    expect(harness.current().comparison).toMatchObject({ offline: true, representation: null });
  });

  it('ignores a late commit page for the same pinned comparison', async () => {
    const started = deferred();
    const delayed = deferred();
    const next = { ...value, ahead: 65, commitPage: 3, previousCommitPage: 2 };
    const harness = comparisonHarness((_, base, head, method, page) => {
      expect({ base, head, method }).toEqual(pair);
      if (page === 3) return Promise.resolve(next);
      started.resolve();
      return delayed.promise;
    });
    await harness.router.start();
    const second = harness.router.goCompare({ ...pair, commitPage: 2 });
    await started.promise;
    await harness.router.goCompare({ ...pair, commitPage: 3 });
    delayed.resolve({ ...value, ahead: 65, commitPage: 2, previousCommitPage: 1, nextCommitPage: 3,
      commits: Array.from({ length: 32 }, (_, index) => ({ objectId: index.toString(16).padStart(40, '0') })) });
    await second;
    expect(harness.current().comparison.representation).toEqual(next);
  });

  it('discards a late pair after the method has changed', async () => {
    const started = deferred();
    const delayed = deferred();
    const next = { ...value, method: 'merge-base' };
    const harness = comparisonHarness((_, base, head, method) => {
      if (method === 'merge-base') return Promise.resolve(next);
      started.resolve();
      return delayed.promise;
    });
    await harness.router.start();
    const first = harness.router.goCompare(pair);
    await started.promise;
    await harness.router.goCompare({ ...pair, method: 'merge-base' });
    delayed.resolve(value);
    await first;
    expect(harness.current().comparison.representation).toEqual(next);
  });
});

describe('file history windows', () => {
  const route = { kind: 'repository-file-history', repositoryId: REPOSITORY_ID, commitId: COMMIT_ID,
    pathSegments: ['notes + file.md'], since: '2025-01-01' };
  const page = { repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, path: 'notes + file.md',
    since: route.since, status: 'COMPLETE', entries: [] };
  function harnessFor(fetchFileHistory) {
    const existing = createHalClient();
    return createHarness(format(route), {
      async fetchHref(href) {
        const value = await existing.fetchHref(href);
        if (value !== repository) return value;
        return { ...value, _links: { ...value._links, 'urn:magrathea-git:rel:file-history': {
          href: '/api/repositories/' + REPOSITORY_ID + '/file-history{?commitId,path,since,until,cursor}', templated: true,
        } } };
      }, fetchFileHistory,
    });
  }
  it.each([{ repositoryId: OTHER_GROUP_ID }, { commitId: OTHER_COMMIT_ID }, { path: 'other.md' },
    { since: undefined }, { cursor: 'wrong' }, { traversal: 'first-parent' }, { status: 'MORE' }, { entries: [{ path: '../other', change: 'ADD' }] }])(
    'conceals a mismatched or malformed history page %j', async override => {
      const harness = harnessFor(async () => ({ ...page, ...override }));
      await harness.router.start();
      expect(harness.current().fileHistory).toMatchObject({ offline: true, representation: null });
    });
  it('discards the old date range after a new query finishes', async () => {
    const started = deferred();
    const delayed = deferred();
    const later = { ...page, since: '2025-02-01' };
    const harness = harnessFor((_, query) => {
      if (query.since === later.since) return Promise.resolve(later);
      started.resolve();
      return delayed.promise;
    });
    const first = harness.router.start();
    await started.promise;
    await harness.router.goFileHistory({ ...route, since: later.since });
    delayed.resolve(page);
    await first;
    expect(harness.current().fileHistory.representation).toEqual(later);
  });
});

describe('pinned blame responses', () => {
  const route = { kind: 'repository-blame', repositoryId: REPOSITORY_ID, commitId: COMMIT_ID,
    pathSegments: ['source.txt'], mode: 'repository', start: 1 };
  const line = { number: 1, text: 'original text', objectId: COMMIT_ID, sourceLine: 3,
    sourcePath: 'old.txt', ignored: false, unblamable: false };
  const page = { repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, path: 'source.txt', mode: 'repository',
    start: 1, status: 'TEXT', totalLines: 1, lines: [line] };

  function harnessFor(fetchBlame) {
    const existing = createHalClient();
    return createHarness(format(route), {
      async fetchHref(href) {
        const value = await existing.fetchHref(href);
        if (value !== repository) return value;
        return { ...value, _links: { ...value._links, 'urn:magrathea-git:rel:blame': {
          href: `/api/repositories/${REPOSITORY_ID}/blame{?commitId,path,start,mode,movement}`, templated: true,
        } } };
      },
      fetchBlame,
    });
  }

  it.each([{ repositoryId: OTHER_GROUP_ID }, { commitId: OTHER_COMMIT_ID }, { path: 'other.txt' }, { mode: 'all' }, { movement: 'trace' },
    { whitespace: 'ignore-all' }, { traversal: 'first-parent' }, { start: 65 }, { nextStart: 65 }, { lines: [{ ...line, number: 2 }] },
    { lines: [{ ...line, previous: { objectId: COMMIT_ID, path: '../outside' } }] }, { status: 'BINARY' }])(
    'conceals an inconsistent blame page %j', async override => {
      const harness = harnessFor(async () => ({ ...page, ...override }));
      await harness.router.start();
      expect(harness.current().blame).toMatchObject({ offline: true, representation: null });
    });

  it('discards a delayed page after navigation to another attribution mode', async () => {
    const started = deferred();
    const delayed = deferred();
    const ordinary = { ...page, mode: 'all' };
    const harness = harnessFor((_, query) => {
      if (query.mode === 'all') return Promise.resolve(ordinary);
      started.resolve();
      return delayed.promise;
    });
    const first = harness.router.start();
    await started.promise;
    harness.boundary.history.open(format({ ...route, mode: 'all' }));
    await vi.waitFor(() => expect(harness.current().blame?.representation).toEqual(ordinary));
    delayed.resolve(page);
    await first;
    expect(harness.current().blame.representation).toEqual(ordinary);
  });
});

describe('limited file preview identity', () => {
  const route = { kind: 'repository-blob', repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, pathSegments: ['project.md'] };
  const file = { repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, path: 'project.md', blobId: OTHER_COMMIT_ID };

  it.each([
    [{}, OTHER_COMMIT_ID],
    [{ repositoryId: OTHER_GROUP_ID }, undefined],
    [{ commitId: OTHER_COMMIT_ID }, undefined],
    [{ path: 'another.md' }, undefined],
    [{ blobId: 'HEAD' }, undefined],
  ])('uses the exact identity on a limited preview %j', async (override, expected) => {
    const harness = createHarness(format(route), {
      async fetchFile() {
        throw Object.assign(new Error('Preview too large'), { status: 413, filePreview: { ...file, ...override } });
      },
    });
    await harness.router.start();
    expect(harness.current().blob.tooLarge).toBe(true);
    expect(harness.current().blob.blobId).toBe(expected);
  });
});

describe('commit search windows', () => {
  const route = { kind: 'repository-commit-search', repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, author: 'Ada' };
  const page = { repositoryId: REPOSITORY_ID, commitId: COMMIT_ID, author: 'Ada',
    commits: [{ objectId: COMMIT_ID, parents: [] }], status: 'COMPLETE' };
  const template = '/api/repositories/' + REPOSITORY_ID + '/commit-search{?commitId,author,message,since,until,cursor}';
  function harnessFor(fetchCommitSearch) {
    const existing = createHalClient();
    return createHarness(format(route), {
      async fetchHref(href) {
        const value = await existing.fetchHref(href);
        if (value !== repository) return value;
        return { ...value, _links: { ...value._links, 'urn:magrathea-git:rel:commit-search': { href: template, templated: true } } };
      },
      fetchCommitSearch,
    });
  }
  it.each([{ repositoryId: OTHER_GROUP_ID }, { commitId: OTHER_COMMIT_ID }, { author: 'Grace' }, { message: 'foreign' },
    { since: '2025-01-01' }, { traversal: 'first-parent' }, { path: 'docs' }, { changedText: '-Doption' },
    { patchPattern: '^unexpected=' }, { changedObject: OTHER_COMMIT_ID }, { cursor: 'unexpected' }, { status: 'MORE' },
    { commits: [page.commits[0], page.commits[0]] }])(
    'conceals a mismatched or incomplete response %j', async change => {
      const harness = harnessFor(async () => ({ ...page, ...change }));
      await harness.router.start();
      expect(harness.current().commitSearch).toMatchObject({ offline: true, representation: null });
    });

  it('discards the old query when its response arrives after a new search', async () => {
    const started = deferred();
    const delayed = deferred();
    const next = { ...page, author: 'Grace' };
    const harness = harnessFor((href, query) => {
      expect(href).toBe(template);
      if (query.author === 'Grace') return Promise.resolve(next);
      started.resolve();
      return delayed.promise;
    });
    const first = harness.router.start();
    await started.promise;
    await harness.router.goCommitSearch({ ...route, author: 'Grace' });
    delayed.resolve(page);
    await first;
    expect(harness.current().commitSearch.representation).toEqual(next);
  });
});

describe('review conversation navigation', () => {
  it('discards a late comment page when another review with the same repository is opened', async () => {
    const existing = createHalClient();
    const started = deferred();
    const delayed = deferred();
    const route = { kind: 'repository-review-conversation', repositoryId: REPOSITORY_ID, pullRequestId: '42' };
    const base = repository._links[PULL_REQUESTS_REL].href;
    const harness = createHarness(format(route), {
      async fetchPullRequest(_, pullRequestId) {
        return { repositoryId: REPOSITORY_ID, pullRequestId, _links: {
          'urn:magrathea-git:rel:conversation': { href: base + '/' + pullRequestId + '/conversation' },
        } };
      },
      async fetchHref(href) {
        if (href.endsWith('/42/conversation')) {
          started.resolve();
          return delayed.promise;
        }
        if (href.endsWith('/43/conversation')) return { repositoryId: REPOSITORY_ID, pullRequestId: '43', comments: [] };
        return existing.fetchHref(href);
      },
    });
    const first = harness.router.start();
    await started.promise;
    harness.boundary.history.open(format({ ...route, pullRequestId: '43' }));
    await vi.waitFor(() => expect(harness.current()?.conversation?.page?.comments).toEqual([]));
    delayed.resolve({ repositoryId: REPOSITORY_ID, pullRequestId: '42', comments: [
      { id: '2', authorId: 'someone', body: 'Older review', createdAt: '2026-11-19T00:00:00Z' },
    ] });
    await first;
    expect(harness.current().route.pullRequestId).toBe('43');
    expect(harness.current().conversation.page.comments).toEqual([]);
  });
});
