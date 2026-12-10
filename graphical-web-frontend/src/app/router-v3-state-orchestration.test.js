import { afterEach, describe, expect, it, vi } from 'vitest';
import { createRouter } from './router.js';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const FIRST_REPOSITORY_ID = '11111111-2222-3333-4444-555555555555';
const SECOND_REPOSITORY_ID = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

function repository(repositoryId, name = 'repository') {
  return {
    repositoryId,
    name,
    canonicalPath: `engineering/${name}`,
    _links: {
      self: { href: `/api/repositories/${repositoryId}` },
      [CODE_TREE_REL]: { href: `/api/repositories/${repositoryId}/tree` },
      [COMMITS_REL]: { href: `/api/repositories/${repositoryId}/commits` },
      [PULL_REQUESTS_REL]: {
        href: `/api/repositories/${repositoryId}/pull-requests`,
      },
    },
  };
}

function tree(repositoryId, commitId, entries = []) {
  return {
    repositoryId,
    ref: 'refs/heads/main',
    commitId,
    treePath: '',
    entries,
    page: { complete: true, truncated: false },
  };
}

function commits(repositoryId, commitId) {
  return {
    repositoryId,
    ref: 'refs/heads/main',
    capturedTip: commitId,
    commits: [{ objectId: commitId, parents: [] }],
    page: { complete: true, truncated: false },
  };
}

function pullRequests(repositoryId, ids) {
  return { repositoryId, pullRequests: ids };
}

function createHarness(halClient) {
  const states = [];
  const router = createRouter({
    rootEl: {},
    halClient,
    render: (state) => states.push(state),
  });
  return { router, states, current: () => states.at(-1) };
}

describe('V3 repository router state orchestration', () => {
  afterEach(() => vi.unstubAllGlobals());
  it('starts the root tree, bounded commits, and current pull-request requests concurrently on the default Code load', async () => {
    const detail = repository(FIRST_REPOSITORY_ID, 'first');
    const pendingTree = deferred();
    const pendingCommits = deferred();
    const pendingPullRequests = deferred();
    const fetchTree = vi.fn(() => pendingTree.promise);
    const fetchCommits = vi.fn(() => pendingCommits.promise);
    const fetchPullRequests = vi.fn(() => pendingPullRequests.promise);
    const harness = createHarness({
      fetchHref: async () => detail,
      fetchTree,
      fetchCommits,
      fetchPullRequests,
    });

    const navigation = harness.router.goRepository(detail, null, []);

    await vi.waitFor(() => {
      expect(fetchTree).toHaveBeenCalledTimes(1);
      expect(fetchCommits).toHaveBeenCalledTimes(1);
      expect(fetchPullRequests).toHaveBeenCalledTimes(1);
    });
    expect(harness.current()).toMatchObject({
      section: 'code',
      rootTree: { representation: null, offline: false, loading: true },
      commits: { representation: null, offline: false, loading: true },
      pullRequests: { representation: null, offline: false, loading: true },
    });

    pendingTree.resolve(tree(FIRST_REPOSITORY_ID, 'first-tip'));
    pendingCommits.resolve(commits(FIRST_REPOSITORY_ID, 'first-tip'));
    pendingPullRequests.resolve(pullRequests(FIRST_REPOSITORY_ID, ['17']));
    await navigation;

    expect(harness.current().rootTree.representation.commitId).toBe('first-tip');
    expect(harness.current().commits.representation.capturedTip).toBe('first-tip');
    expect(harness.current().pullRequests.representation.pullRequests).toEqual(['17']);
  });

  it('publishes tree, commits, and the exact project document without waiting for an independent pull-request failure', async () => {
    const detail = repository(FIRST_REPOSITORY_ID, 'first');
    vi.stubGlobal('location', { origin: 'https://forge.test' });
    const template = `/api/repositories/${FIRST_REPOSITORY_ID}/file{?commitId,path}`;
    detail._links['urn:magrathea-git:rel:file'] = { href: template, templated: true };
    const pendingPullRequests = deferred();
    const projectDocument = {
      repositoryId: FIRST_REPOSITORY_ID,
      commitId: 'first-tip',
      path: 'README.md',
      content: 'Rmlyc3QgcmVwb3NpdG9yeQ==',
    };
    const fetchFile = vi.fn(async () => projectDocument);
    const harness = createHarness({
      fetchHref: async () => detail,
      fetchTree: async () => tree(
        FIRST_REPOSITORY_ID,
        'first-tip',
        [{ path: 'README.md', kind: 'FILE' }],
      ),
      fetchCommits: async () => commits(FIRST_REPOSITORY_ID, 'first-tip'),
      fetchPullRequests: async () => pendingPullRequests.promise,
      fetchFile,
    });

    const navigation = harness.router.goRepository(detail, null, []);

    await vi.waitFor(() => {
      expect(fetchFile).toHaveBeenCalledWith(
        FIRST_REPOSITORY_ID,
        'first-tip',
        'README.md',
        template,
      );
      expect(harness.current().projectDescription?.representation)
        .toBe(projectDocument);
    });
    expect(harness.current().rootTree.representation.commitId).toBe('first-tip');
    expect(harness.current().commits.representation.capturedTip).toBe('first-tip');
    expect(harness.current().pullRequests).toEqual({
      representation: null,
      offline: false,
      loading: true,
    });

    pendingPullRequests.reject(new Error('pull requests offline'));
    await navigation;

    expect(harness.current().pullRequests).toEqual({
      representation: null,
      offline: true,
      loading: false,
    });
    expect(harness.current().projectDescription.representation).toBe(projectDocument);
  });

  it('rejects a stale pull-request response after a newer repository page wins', async () => {
    const first = repository(FIRST_REPOSITORY_ID, 'first');
    const second = repository(SECOND_REPOSITORY_ID, 'second');
    const stalePullRequests = deferred();
    const fetchPullRequests = vi.fn(async (href) => (
      href.includes(FIRST_REPOSITORY_ID)
        ? stalePullRequests.promise
        : pullRequests(SECOND_REPOSITORY_ID, ['29'])
    ));
    const harness = createHarness({
      fetchHref: async (href) => (href.includes(FIRST_REPOSITORY_ID) ? first : second),
      fetchTree: async (href) => (
        href.includes(FIRST_REPOSITORY_ID)
          ? tree(FIRST_REPOSITORY_ID, 'first-tip')
          : tree(SECOND_REPOSITORY_ID, 'second-tip')
      ),
      fetchCommits: async (href) => (
        href.includes(FIRST_REPOSITORY_ID)
          ? commits(FIRST_REPOSITORY_ID, 'first-tip')
          : commits(SECOND_REPOSITORY_ID, 'second-tip')
      ),
      fetchPullRequests,
    });

    const firstNavigation = harness.router.goRepository(first, null, []);
    await vi.waitFor(() => {
      expect(fetchPullRequests).toHaveBeenCalledWith(
        `/api/repositories/${FIRST_REPOSITORY_ID}/pull-requests`,
      );
    });

    await harness.router.goRepository(second, null, []);
    expect(harness.current().representation).toBe(second);
    expect(harness.current().pullRequests.representation).toEqual(
      pullRequests(SECOND_REPOSITORY_ID, ['29']),
    );

    stalePullRequests.resolve(pullRequests(FIRST_REPOSITORY_ID, ['stale-17']));
    await firstNavigation;

    expect(harness.current().representation).toBe(second);
    expect(harness.current().pullRequests.representation).toEqual(
      pullRequests(SECOND_REPOSITORY_ID, ['29']),
    );
  });

  it('clears every prior repository data envelope as soon as a new repository page token is created', async () => {
    vi.stubGlobal('location', { origin: 'https://forge.test' });
    const first = repository(FIRST_REPOSITORY_ID, 'first');
    first._links['urn:magrathea-git:rel:file'] = {
      href: `/api/repositories/${FIRST_REPOSITORY_ID}/file{?commitId,path}`, templated: true,
    };
    const second = repository(SECOND_REPOSITORY_ID, 'second');
    const secondDetail = deferred();
    const harness = createHarness({
      fetchHref: async (href) => (
        href.includes(SECOND_REPOSITORY_ID) ? secondDetail.promise : first
      ),
      fetchTree: async (href) => (
        href.includes(FIRST_REPOSITORY_ID)
          ? tree(
            FIRST_REPOSITORY_ID,
            'first-tip',
            [{ path: 'README.md', kind: 'FILE' }],
          )
          : tree(SECOND_REPOSITORY_ID, 'second-tip')
      ),
      fetchCommits: async (href) => (
        href.includes(FIRST_REPOSITORY_ID)
          ? commits(FIRST_REPOSITORY_ID, 'first-tip')
          : commits(SECOND_REPOSITORY_ID, 'second-tip')
      ),
      fetchPullRequests: async (href) => (
        href.includes(FIRST_REPOSITORY_ID)
          ? pullRequests(FIRST_REPOSITORY_ID, ['17'])
          : pullRequests(SECOND_REPOSITORY_ID, [])
      ),
      fetchFile: async (repositoryId, commitId, path) => ({
        repositoryId,
        commitId,
        path,
        content: 'Rmlyc3QgcmVwb3NpdG9yeQ==',
      }),
    });

    await harness.router.goRepository(first, null, []);
    expect(harness.current().rootTree.representation.repositoryId)
      .toBe(FIRST_REPOSITORY_ID);
    expect(harness.current().pullRequests.representation.pullRequests).toEqual(['17']);
    expect(harness.current().projectDescription.representation.repositoryId)
      .toBe(FIRST_REPOSITORY_ID);

    const secondNavigation = harness.router.goRepository(second, null, []);
    try {
      expect(harness.current().representation).toBe(second);
      for (const field of [
        'tree',
        'rootTree',
        'commits',
        'pullRequests',
        'projectDescription',
      ]) {
        expect(harness.current()[field]).toEqual({
          representation: null,
          offline: false,
          loading: false,
        });
      }
    } finally {
      secondDetail.resolve(second);
      await secondNavigation;
    }
  });

  it('reuses the current live pull-request collection across pull-request navigation without another list request', async () => {
    const detail = repository(FIRST_REPOSITORY_ID, 'first');
    const listing = pullRequests(FIRST_REPOSITORY_ID, ['17']);
    const fetchPullRequests = vi.fn(async () => listing);
    const fetchPullRequest = vi.fn(async (_href, pullRequestId) => ({
      repositoryId: FIRST_REPOSITORY_ID,
      pullRequestId,
      title: 'Keep current collection',
      status: 'OPEN',
    }));
    const harness = createHarness({
      fetchHref: async () => detail,
      fetchTree: async () => tree(FIRST_REPOSITORY_ID, 'first-tip'),
      fetchCommits: async () => commits(FIRST_REPOSITORY_ID, 'first-tip'),
      fetchPullRequests,
      fetchPullRequest,
    });

    await harness.router.goRepository(detail, null, []);
    expect(fetchPullRequests).toHaveBeenCalledTimes(1);
    expect(harness.current().pullRequests.representation).toBe(listing);

    await harness.router.goPullRequests();
    await harness.router.goPullRequests();
    await harness.router.openPullRequest('17');
    await harness.router.goCode();
    await harness.router.goPullRequests();

    expect(fetchPullRequests).toHaveBeenCalledTimes(1);
    expect(fetchPullRequest).toHaveBeenCalledTimes(1);
    expect(harness.current().pullRequests.representation).toBe(listing);
  });
});
