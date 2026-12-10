import { afterEach, describe, expect, it, vi } from 'vitest';
import { createRepositoryCodeOverview } from './repository-code-overview.js';
import { createRouter } from './router.js';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

function repository({ id, path, self = true }) {
  return {
    repositoryId: id,
    name: path.split('/').at(-1),
    canonicalPath: path,
    _links: {
      ...(self ? { self: { href: `/api/repositories/${id}` } } : {}),
      [CODE_TREE_REL]: { href: `/api/repositories/${id}/tree` },
      'urn:magrathea-git:rel:file': { href: `/api/repositories/${id}/file{?commitId,path}`, templated: true },
      [COMMITS_REL]: { href: `/api/repositories/${id}/commits` },
      [PULL_REQUESTS_REL]: { href: `/api/repositories/${id}/pull-requests` },
    },
  };
}

describe('repository-first router overview (BL-REQWEB-FORGE-UX-STRUCTURE-v1)', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('loads the root tree and bounded commits before fetching the deterministic description file with exact identity', async () => {
    vi.stubGlobal('location', { origin: 'https://forge.test' });
    const id = '11111111-2222-3333-4444-555555555555';
    const detail = repository({ id, path: 'engineering/platform/road-runner' });
    const tree = {
      repositoryId: id,
      ref: 'refs/heads/main',
      commitId: 'abc123',
      treePath: '',
      entries: [
        { path: 'project.md', kind: 'FILE' },
        { path: 'README.md', kind: 'REGULAR_FILE' },
        { path: 'src', kind: 'TREE' },
      ],
    };
    const commits = {
      ref: 'refs/heads/main',
      capturedTip: 'abc123',
      commits: [{ objectId: 'abc123', parents: [] }],
      page: { truncated: false },
    };
    const descriptionFile = {
      repositoryId: id,
      path: 'README.md',
      commitId: 'abc123',
      content: 'Um9hZCBSdW5uZXIgcHJvamVjdA==',
    };
    const calls = [];
    const rendered = [];
    const halClient = {
      fetchHref: async (href) => {
        calls.push(['detail', href]);
        return detail;
      },
      fetchTree: async (href, path) => {
        calls.push(['tree', href, path]);
        return tree;
      },
      fetchCommits: async (href) => {
        calls.push(['commits', href]);
        return commits;
      },
      fetchFile: async (repositoryId, commitId, path) => {
        calls.push(['file', repositoryId, commitId, path]);
        return descriptionFile;
      },
    };
    const router = createRouter({
      rootEl: {},
      halClient,
      render: (state) => rendered.push(state),
    });

    await router.goRepository(detail, null, []);

    const finalState = rendered.at(-1);
    expect(calls).toEqual([
      ['detail', `/api/repositories/${id}`],
      ['tree', `/api/repositories/${id}/tree`, ''],
      ['commits', `/api/repositories/${id}/commits`],
      ['file', id, 'abc123', 'README.md'],
    ]);
    expect(rendered.some((state) => (
      state.tree?.loading === true && state.commits?.loading === true
    ))).toBe(true);
    expect(finalState.rootTree.representation).toBe(tree);
    expect(finalState.tree.representation).toBe(tree);
    expect(finalState.commits.representation).toBe(commits);
    expect(finalState.projectDescription.representation).toBe(descriptionFile);
    expect(createRepositoryCodeOverview({
      tree: finalState.rootTree.representation,
      commits: finalState.commits.representation,
      descriptionFile: finalState.projectDescription.representation,
    }).projectDescription).toMatchObject({
      status: 'available',
      candidate: { path: 'README.md' },
      source: { path: 'README.md', commitId: 'abc123' },
      content: 'Road Runner project',
    });
  });

  it('ignores a stale description response after navigation to a different repository', async () => {
    vi.stubGlobal('location', { origin: 'https://forge.test' });
    const first = repository({
      id: 'aaaaaaaa-2222-3333-4444-555555555555',
      path: 'engineering/platform/first',
    });
    const second = repository({
      id: 'bbbbbbbb-2222-3333-4444-555555555555',
      path: 'engineering/platform/second',
    });
    const staleFile = deferred();
    const fileCalls = [];
    let rendered;
    const halClient = {
      fetchHref: async (href) => (href.endsWith(first.repositoryId) ? first : second),
      fetchTree: async (href) => {
        const isFirst = href.includes(first.repositoryId);
        return {
          repositoryId: isFirst ? first.repositoryId : second.repositoryId,
          ref: 'refs/heads/main',
          commitId: isFirst ? 'first-tip' : 'second-tip',
          treePath: '',
          entries: [{ path: isFirst ? 'README.md' : 'project.md', kind: 'FILE' }],
        };
      },
      fetchCommits: async (href) => {
        const objectId = href.includes(first.repositoryId) ? 'first-tip' : 'second-tip';
        return {
          ref: 'refs/heads/main',
          capturedTip: objectId,
          commits: [{ objectId, parents: [] }],
        };
      },
      fetchFile: async (repositoryId, commitId, path) => {
        fileCalls.push([repositoryId, commitId, path]);
        if (repositoryId === first.repositoryId) {
          return staleFile.promise;
        }
        return {
          repositoryId,
          path,
          commitId,
          content: 'U2Vjb25kIHJlcG9zaXRvcnk=',
        };
      },
    };
    const router = createRouter({
      rootEl: {},
      halClient,
      render: (state) => { rendered = state; },
    });

    const firstNavigation = router.goRepository(first, null, []);
    await vi.waitFor(() => {
      expect(fileCalls).toContainEqual([first.repositoryId, 'first-tip', 'README.md']);
    });

    await router.goRepository(second, null, []);
    staleFile.resolve({
      repositoryId: first.repositoryId,
      path: 'README.md',
      commitId: 'first-tip',
      content: 'U3RhbGUgZmlyc3QgcmVwb3NpdG9yeQ==',
    });
    await firstNavigation;

    expect(rendered.representation).toBe(second);
    expect(rendered.rootTree.representation.commitId).toBe('second-tip');
    expect(rendered.projectDescription.request).toEqual({
      repositoryId: second.repositoryId,
      commitId: 'second-tip',
      path: 'project.md',
    });
    expect(rendered.projectDescription.representation.path).toBe('project.md');
  });

  it('rejects a fetched repository detail whose stable identity differs from the selected repository', async () => {
    const selected = repository({
      id: 'aaaaaaaa-2222-3333-4444-555555555555',
      path: 'engineering/platform/selected',
    });
    const unrelated = repository({
      id: 'bbbbbbbb-2222-3333-4444-555555555555',
      path: 'engineering/platform/unrelated',
    });
    const fetchTree = vi.fn();
    const fetchCommits = vi.fn();
    let rendered;
    const router = createRouter({
      rootEl: {},
      halClient: {
        fetchHref: async () => unrelated,
        fetchTree,
        fetchCommits,
      },
      render: (state) => { rendered = state; },
    });

    await router.goRepository(selected, null, []);

    expect(rendered.offline).toBe(true);
    expect(rendered.representation).toBe(selected);
    expect(fetchTree).not.toHaveBeenCalled();
    expect(fetchCommits).not.toHaveBeenCalled();
  });
});
