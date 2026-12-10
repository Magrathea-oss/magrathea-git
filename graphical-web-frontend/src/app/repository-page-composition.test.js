import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { renderRepositoriesView } from './views/repositories.js';

const SELF_REL = 'self';
const REPOSITORIES_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

class TestElement {
  constructor(tagName) {
    this.tagName = String(tagName).toUpperCase();
    this.children = [];
    this.parentElement = null;
    this.attributes = new Map();
    this.listeners = new Map();
    this.className = '';
    this.value = '';
    this._text = '';
  }

  get textContent() {
    return this._text + this.children.map((child) => child.textContent ?? '').join('');
  }

  set textContent(value) {
    this._text = value == null ? '' : String(value);
    this.children = [];
  }

  append(...children) {
    for (const child of children) {
      if (child == null) continue;
      if (typeof child === 'string') {
        this._text += child;
      } else {
        child.parentElement = this;
        this.children.push(child);
      }
    }
  }

  replaceChildren(...children) {
    this.children = [];
    this._text = '';
    this.append(...children);
  }

  setAttribute(name, value) {
    this.attributes.set(String(name), String(value));
    if (name === 'class') this.className = String(value);
  }

  getAttribute(name) {
    if (this.attributes.has(String(name))) return this.attributes.get(String(name));
    if (name === 'class' && this.className) return this.className;
    return null;
  }

  hasAttribute(name) {
    return this.attributes.has(String(name));
  }

  addEventListener(type, listener) {
    const listeners = this.listeners.get(type) ?? [];
    listeners.push(listener);
    this.listeners.set(type, listeners);
  }

  dispatch(type, payload = {}) {
    for (const listener of this.listeners.get(type) ?? []) {
      listener({ button: 0, preventDefault() {}, ...payload });
    }
  }
}

function allElements(root) {
  return [root, ...root.children.flatMap((child) => allElements(child))];
}

function hasClass(node, className) {
  return node.className.split(/\s+/).includes(className);
}

function byClass(root, className) {
  return allElements(root).filter((node) => hasClass(node, className));
}

function ancestorWithClass(node, className) {
  let current = node?.parentElement;
  while (current != null) {
    if (hasClass(current, className)) return current;
    current = current.parentElement;
  }
  return null;
}

function repositoryState(section = 'code') {
  const repositoryId = '11111111-2222-3333-4444-555555555555';
  const parentGroupId = '22222222-3333-4444-5555-666666666666';
  const commitId = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa';
  const canonicalPath = 'engineering/platform/road-runner';
  const tree = {
    ref: 'refs/heads/main',
    commitId,
    treePath: '',
    entries: [
      { path: 'README.md', kind: 'BLOB', _links: {
        'urn:magrathea-git:rel:file': {
          href: `/api/repositories/${repositoryId}/file?commitId=${commitId}&path=README.md`, templated: false,
        },
      } },
      { path: 'src', kind: 'TREE' },
    ],
    page: { complete: true, truncated: false },
  };
  return {
    kind: 'repositories',
    title: 'road-runner',
    representation: {
      repositoryId,
      name: 'road-runner',
      canonicalPath,
      _links: {
        [SELF_REL]: { href: `/api/repositories/${repositoryId}` },
        [REPOSITORIES_REL]: { href: `/api/groups/${parentGroupId}/repositories` },
        [CODE_TREE_REL]: { href: `/api/repositories/${repositoryId}/tree` },
        [COMMITS_REL]: { href: `/api/repositories/${repositoryId}/commits` },
        [PULL_REQUESTS_REL]: { href: `/api/repositories/${repositoryId}/pull-requests` },
      },
    },
    offline: false,
    loading: false,
    section,
    routeHref: `#/repositories/${repositoryId}/${section === 'pull-requests' ? 'pull-requests' : section}`,
    breadcrumbs: [{
      title: canonicalPath,
      href: `#/repositories/${repositoryId}/code`,
      resourceHref: `/api/repositories/${repositoryId}`,
    }],
    parentGroup: {
      groupId: parentGroupId,
      route: 'engineering/platform',
      _links: { self: { href: `/api/groups/${parentGroupId}` } },
    },
    groupHref: `/api/groups/${parentGroupId}`,
    create: { repository: `/api/groups/${parentGroupId}/repositories` },
    code: {
      tree: `/api/repositories/${repositoryId}/tree`,
      commits: `/api/repositories/${repositoryId}/commits`,
      pullRequests: `/api/repositories/${repositoryId}/pull-requests`,
    },
    rootTree: { representation: tree, offline: false, loading: false },
    tree: { representation: tree, offline: false, loading: false },
    commits: {
      representation: {
        ref: 'refs/heads/main',
        capturedTip: commitId,
        commits: [{ objectId: commitId, parents: [] }],
        page: { complete: true, truncated: false },
      },
      offline: false,
      loading: false,
    },
    projectDescription: {
      representation: {
        path: 'README.md',
        commitId,
        content: 'Um9hZCBSdW5uZXIgcHJvamVjdCBkZXNjcmlwdGlvbg==',
      },
      offline: false,
      loading: false,
      request: {
        repositoryId,
        commitId,
        path: 'README.md',
      },
    },
    pullRequests: {
      representation: { pullRequests: ['42'] },
      offline: false,
      loading: false,
    },
    pullRequestDetail: {
      representation: {
        repositoryId,
        pullRequestId: '42',
        title: 'Add roadmap',
        status: 'OPEN',
      },
      offline: false,
      loading: false,
    },
  };
}

function render(section = 'code') {
  const router = {
    goRepository: vi.fn(),
    goGroup: vi.fn(),
    goCode: vi.fn(),
    goCommits: vi.fn(),
    goCommit: vi.fn(),
    goPullRequests: vi.fn(),
    openDirectory: vi.fn(),
    openFile: vi.fn(),
    openPullRequest: vi.fn(),
    createRepository: vi.fn(),
  };
  const region = new TestElement('section');
  renderRepositoriesView({ state: repositoryState(section), region, router });
  return { region, router };
}

describe('repository-first V8 page composition', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
    vi.stubGlobal('location', { origin: 'https://forge.test' });
  });
  afterEach(() => vi.unstubAllGlobals());

  it('orders compact local identity, navigation, toolbar, current files, and unboxed sidebar', () => {
    const { region } = render('code');
    const view = region.children[0];
    const header = view.children[0];
    const repositoryPage = view.children[1];
    const tabNav = repositoryPage.children[0];
    const grid = byClass(repositoryPage, 'workspace-grid')[0];
    const primary = byClass(grid, 'repository-primary')[0];
    const sidebar = byClass(grid, 'repository-sidebar')[0];
    const toolbar = byClass(primary, 'repository-toolbar')[0];
    const browser = byClass(primary, 'code-browser')[0];

    expect(hasClass(header, 'repository-header')).toBe(true);
    expect(byClass(header, 'page-heading-artwork')).toHaveLength(0);
    const heading = allElements(header).find((node) => node.tagName === 'H1');
    expect(heading?.textContent).toBe('road-runner');
    expect(heading?.getAttribute('aria-label')).toMatch(/road-runner.*engineering.*platform/i);
    expect(header.getAttribute('data-repository-path'))
      .toBe('engineering/platform/road-runner');
    expect(header.textContent).toContain('engineering/platform');
    expect(header.textContent).toContain('refs/heads/main');
    expect(tabNav.tagName).toBe('NAV');
    expect(tabNav.getAttribute('aria-label')).toBe('Repository sections');

    expect(grid.children).toEqual([primary, sidebar]);
    expect(primary.children[0]).toBe(toolbar);
    expect(primary.children[1]).toBe(browser);
    expect(toolbar.parentElement).toBe(primary);
    expect(browser.parentElement).toBe(primary);

    const rows = byClass(browser, 'file-row');
    expect(rows.map((row) => row.textContent)).toEqual(['README.md', 'src']);
    expect(byClass(browser, 'commit-row')[0].textContent).toContain('aaaaaaaaaaaa');
    expect(byClass(primary, 'repository-readme')[0].getAttribute('data-readme'))
      .toBe('README.md');
    expect(byClass(sidebar, 'repository-about')[0].textContent)
      .toContain('Road Runner project description');
  });

  it('keeps namespace navigation canonical and replaces V3 runway/refresh with inert V8 forms', () => {
    const { region, router } = render('code');
    const elements = allElements(region);
    const contextualLinks = byClass(region, 'advertised-link');
    expect(contextualLinks).toHaveLength(1);
    expect(contextualLinks[0].getAttribute('href'))
      .toBe('#/groups/22222222-3333-4444-5555-666666666666');
    expect(contextualLinks[0].getAttribute('data-hal-href'))
      .toBe('/api/groups/22222222-3333-4444-5555-666666666666/repositories');
    expect(ancestorWithClass(contextualLinks[0], 'repository-identity')).toBeTruthy();
    contextualLinks[0].dispatch('click');
    expect(router.goGroup).toHaveBeenCalledTimes(1);

    expect(elements.filter((node) => node.tagName === 'FORM')).toHaveLength(0);
    expect(elements.filter((node) => node.tagName === 'DETAILS')).toHaveLength(0);
    expect(byClass(region, 'repository-runway')).toHaveLength(0);
    expect(byClass(region, 'rail-widget')).toHaveLength(0);
    expect(elements.some((node) => /refresh/i.test(
      node.getAttribute('data-widget-id') ?? '',
    ))).toBe(false);

    const toolbarIds = allElements(byClass(region, 'repository-toolbar')[0])
      .map((node) => node.getAttribute('data-widget-id'))
      .filter((id) => id?.startsWith('planned-') || id === 'code-clone');
    expect(toolbarIds).toEqual([
      'planned-branch-selector',
      'planned-branches-destination',
      'planned-tags-destination',
      'planned-go-to-file',
      'planned-add-file',
      'code-clone',
    ]);
    expect(toolbarIds.every((id) => {
      const node = elements.find((candidate) => candidate.getAttribute('data-widget-id') === id);
      return node.getAttribute('aria-disabled') === 'true'
        && node.getAttribute('data-interaction') === 'none';
    })).toBe(true);
  });

  it('exposes canonical route hashes on tabs, commits, blobs, and pull requests', () => {
    const repositoryId = '11111111-2222-3333-4444-555555555555';
    const commitId = 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa';
    const { region: codeRegion } = render('code');
    const tabs = byClass(codeRegion, 'repository-tab');
    expect(tabs.map((tab) => tab.getAttribute('href'))).toEqual([
      null,
      `#/repositories/${repositoryId}/commits`,
      `#/repositories/${repositoryId}/pull-requests`,
    ]);
    expect(tabs[0].tagName).toBe('SPAN');
    expect(tabs[0].getAttribute('aria-current')).toBe('page');
    expect(tabs.map((tab) => tab.getAttribute('data-hal-href'))).toEqual([
      `/api/repositories/${repositoryId}/tree`,
      `/api/repositories/${repositoryId}/commits`,
      `/api/repositories/${repositoryId}/pull-requests`,
    ]);
    expect(byClass(codeRegion, 'latest-commit-summary')[0].getAttribute('href'))
      .toBe(`#/repositories/${repositoryId}/commits/${commitId}`);
    const blobLink = byClass(codeRegion, 'file-browser-entry')
      .find((entry) => entry.tagName === 'A' && entry.textContent === 'README.md');
    expect(blobLink?.getAttribute('href'))
      .toBe(`#/repositories/${repositoryId}/blob/${commitId}/README.md`);

    const { region: commitsRegion } = render('commits');
    expect(byClass(commitsRegion, 'commit-object-link')[0].getAttribute('href'))
      .toBe(`#/repositories/${repositoryId}/commits/${commitId}`);

    const { region: pullRequestsRegion } = render('pull-requests');
    expect(byClass(pullRequestsRegion, 'pull-request-entry')[0].getAttribute('href'))
      .toBe(`#/repositories/${repositoryId}/pull-requests/42`);
    expect(byClass(pullRequestsRegion, 'pull-request-entry')[0].getAttribute('data-hal-href'))
      .toBe(`/api/repositories/${repositoryId}/pull-requests`);
  });

  it('discloses a route-owned repository load failure without another work surface', () => {
    const state = {
      ...repositoryState('code'),
      offline: true,
      loading: false,
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        canonicalPath: 'engineering/platform/road-runner',
        _links: {},
      },
    };
    const region = new TestElement('section');
    renderRepositoriesView({ state, region, router: {} });

    expect(region.textContent).toContain('Repository unavailable');
    expect(byClass(region, 'status-panel--danger')).toHaveLength(1);
    expect(byClass(region, 'repository-page')).toHaveLength(0);
    expect(region.textContent).not.toContain('Planned controls');
  });

  it.each([
    ['commits', 'repository-section--commits'],
    ['pull-requests', 'repository-section--pull-requests'],
  ])('retains compact identity, canonical nav, primary-before-sidebar order on %s', (section, sectionClass) => {
    const { region } = render(section);
    const view = region.children[0];
    const repositoryPage = view.children[1];
    const grid = byClass(repositoryPage, 'workspace-grid')[0];
    const primary = byClass(grid, 'repository-primary')[0];
    const sidebar = byClass(grid, 'repository-sidebar')[0];
    expect(allElements(view).find((node) => node.tagName === 'H1')?.textContent)
      .toBe('road-runner');
    expect(view.children[0].getAttribute('data-repository-path'))
      .toBe('engineering/platform/road-runner');
    expect(repositoryPage.children[0].tagName).toBe('NAV');
    expect(byClass(primary, sectionClass)).toHaveLength(1);
    expect(grid.children).toEqual([primary, sidebar]);
    expect(byClass(region, 'repository-context-toolbar')).toHaveLength(0);
    expect(allElements(region).some((node) => /refresh/i.test(
      node.getAttribute('data-widget-id') ?? '',
    ))).toBe(false);
  });
});
