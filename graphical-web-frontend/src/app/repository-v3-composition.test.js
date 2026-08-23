import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderRepositoriesView } from './views/repositories.js';

const SELF_REL = 'self';
const REPOSITORIES_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

const REPOSITORY_ID = '11111111-2222-3333-4444-555555555555';
const GROUP_ID = '22222222-3333-4444-5555-666666666666';
const COMMIT_ID = '91a23c964cfa832e77e648598177706663ded758';
const PARENT_COMMIT_ID = '8888888888888888888888888888888888888888';

const EXPECTED_WIDGETS = [
  ['repository-identity', 'live', 'semantic-repository'],
  ['code-navigation', 'derived-live', 'forge-code'],
  ['commits-navigation', 'derived-live', 'forge-commit'],
  ['pull-requests-navigation', 'derived-live', 'forge-pull-request'],
  ['current-ref', 'live', 'forge-branch-ref'],
  ['latest-commit', 'live', 'forge-commit'],
  ['repository-collection-action', 'live', 'forge-collection'],
  ['refresh-repository-action', 'live', 'forge-refresh'],
  ['file-workbench', 'live', 'forge-directory'],
  ['project-document', 'live', 'forge-file'],
  ['about-summary', 'live', 'semantic-codebase'],
  ['repository-pulse', 'derived-live', 'forge-check-status'],
  ['planned-clone-access', 'planned', 'semantic-cli'],
  ['planned-branches-tags', 'planned', 'forge-branch-ref'],
  ['planned-contributors-membership', 'planned', 'semantic-users'],
  ['planned-releases', 'planned', 'forge-release'],
  ['planned-external-checks', 'planned', 'forge-check-status'],
  ['planned-external-artifacts', 'planned', 'forge-package-artifact'],
  ['planned-governance-settings', 'planned', 'semantic-settings'],
];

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

function widgetNodes(root) {
  return allElements(root).filter((node) => node.hasAttribute('data-widget-id'));
}

function widget(root, widgetId) {
  return widgetNodes(root).find((node) => node.getAttribute('data-widget-id') === widgetId);
}

function descendants(root) {
  return allElements(root).slice(1);
}

function createState(section = 'code') {
  const tree = {
    repositoryId: REPOSITORY_ID,
    canonicalPath: 'manticore/magrathea/git',
    ref: 'refs/heads/main',
    commitId: COMMIT_ID,
    treePath: '',
    entries: [
      { path: 'pom.xml', kind: 'BLOB' },
      { path: 'project.md', kind: 'FILE' },
      { path: 'src', kind: 'TREE' },
    ],
    page: { complete: true, truncated: false },
  };
  return {
    kind: 'repositories',
    title: 'git',
    representation: {
      repositoryId: REPOSITORY_ID,
      name: 'git',
      canonicalPath: 'manticore/magrathea/git',
      parentGroupId: GROUP_ID,
      _links: {
        [SELF_REL]: { href: `/api/repositories/${REPOSITORY_ID}` },
        [REPOSITORIES_REL]: { href: `/api/groups/${GROUP_ID}/repositories` },
        [CODE_TREE_REL]: { href: `/api/repositories/${REPOSITORY_ID}/tree` },
        [COMMITS_REL]: { href: `/api/repositories/${REPOSITORY_ID}/commits` },
        [PULL_REQUESTS_REL]: {
          href: `/api/repositories/${REPOSITORY_ID}/pull-requests`,
        },
      },
    },
    offline: false,
    loading: false,
    section,
    routeHref: `#/repositories/${REPOSITORY_ID}/${section}`,
    breadcrumbs: [],
    parentGroup: {
      groupId: GROUP_ID,
      route: 'manticore/magrathea',
      _links: { self: { href: `/api/groups/${GROUP_ID}` } },
    },
    groupHref: `/api/groups/${GROUP_ID}`,
    repositoriesNavigation: { href: `/api/groups/${GROUP_ID}/repositories` },
    code: {
      tree: `/api/repositories/${REPOSITORY_ID}/tree`,
      commits: `/api/repositories/${REPOSITORY_ID}/commits`,
      pullRequests: `/api/repositories/${REPOSITORY_ID}/pull-requests`,
    },
    rootTree: { representation: tree, offline: false, loading: false },
    tree: { representation: tree, offline: false, loading: false },
    commits: {
      representation: {
        repositoryId: REPOSITORY_ID,
        ref: 'refs/heads/main',
        capturedTip: COMMIT_ID,
        commits: [
          { objectId: COMMIT_ID, parents: [PARENT_COMMIT_ID] },
          { objectId: PARENT_COMMIT_ID, parents: [] },
        ],
        page: { complete: true, truncated: false },
      },
      offline: false,
      loading: false,
    },
    projectDescription: {
      representation: {
        repositoryId: REPOSITORY_ID,
        path: 'project.md',
        commitId: COMMIT_ID,
        content: 'IyBNYWdyYXRoZWEgR2l0IGZvcmdlCgpNYWdyYXRoZWEgR2l0IGlzIGEgbG9jYWwtZmlyc3QgR2l0IGZvcmdlLgoKU2Vjb25kIHBhcmFncmFwaC4=',
      },
      offline: false,
      loading: false,
      request: {
        repositoryId: REPOSITORY_ID,
        commitId: COMMIT_ID,
        path: 'project.md',
      },
    },
    pullRequests: {
      representation: {
        repositoryId: REPOSITORY_ID,
        pullRequests: ['42'],
      },
      offline: false,
      loading: false,
    },
    pullRequestDetail: {
      representation: {
        repositoryId: REPOSITORY_ID,
        pullRequestId: '42',
        title: 'Add roadmap',
        status: 'OPEN',
      },
      offline: false,
      loading: false,
    },
    commitDetail: {
      objectId: COMMIT_ID,
      representation: { objectId: COMMIT_ID, parents: [PARENT_COMMIT_ID] },
      offline: false,
      loading: false,
    },
  };
}

function createRouter() {
  return {
    refreshCurrent: vi.fn(),
    goRepository: vi.fn(),
    goGroup: vi.fn(),
    goCode: vi.fn(),
    goCommits: vi.fn(),
    goCommit: vi.fn(),
    goPullRequests: vi.fn(),
    openDirectory: vi.fn(),
    openFile: vi.fn(),
    openPullRequest: vi.fn(),
  };
}

function render(state = createState()) {
  const region = new TestElement('section');
  const router = createRouter();
  renderRepositoriesView({ state, region, router });
  return { region, router };
}

function iconIn(node) {
  return descendants(node).find((candidate) => candidate.tagName === 'IMG');
}

describe('V3 repository semantic composition', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
  });

  it('renders the exact ordered 19-widget inventory and complete 3/2/1 snapshot', () => {
    const { region } = render();
    const widgets = widgetNodes(region);

    expect(widgets.map((node) => [
      node.getAttribute('data-widget-id'),
      node.getAttribute('data-widget-status'),
      iconIn(node)?.getAttribute('data-icon-id'),
    ])).toEqual(EXPECTED_WIDGETS);
    expect(widgets).toHaveLength(19);

    const identity = widget(region, 'repository-identity');
    expect(identity.textContent).toContain('git');
    expect(identity.textContent).not.toContain('manticore/magrathea/git');
    expect(identity.getAttribute('data-repository-path')).toBe('manticore/magrathea/git');
    expect(identity.textContent).toContain('Exact snapshot');
    expect(identity.textContent).toContain('main');
    expect(identity.textContent).toContain(COMMIT_ID);

    expect(widget(region, 'code-navigation').textContent).toMatch(/Code.*\b3\b.*root.*complete/is);
    expect(widget(region, 'commits-navigation').textContent)
      .toMatch(/Commits.*\b2\b.*complete.*bounded/is);
    expect(widget(region, 'pull-requests-navigation').textContent)
      .toMatch(/Pull requests.*\b1\b.*open.*current.*collection/is);
    expect(widget(region, 'repository-pulse').textContent)
      .toMatch(/Commits.*\b2\b.*bounded.*Open pull requests.*\b1\b.*current.*Root entries.*\b3\b.*root/is);

    const rows = descendants(widget(region, 'file-workbench'))
      .filter((node) => node.tagName === 'TR' && node.hasAttribute('data-source-position'));
    expect(rows.map((row) => row.textContent)).toEqual([
      expect.stringContaining('pom.xml'),
      expect.stringContaining('project.md'),
      expect.stringContaining('src'),
    ]);
    expect(widget(region, 'project-document').textContent)
      .toContain('# Magrathea Git forge\n\nMagrathea Git is a local-first Git forge.\n\nSecond paragraph.');
    expect(widget(region, 'about-summary').textContent)
      .toContain('Magrathea Git is a local-first Git forge.');
  });

  it('omits stale counts and values when current envelopes are truncated or unavailable', () => {
    const state = createState();
    state.rootTree.representation.page = { complete: false, truncated: true };
    state.commits.representation.page = { complete: false, truncated: true };
    state.pullRequests = {
      representation: state.pullRequests.representation,
      offline: true,
      loading: false,
    };
    state.projectDescription = {
      ...state.projectDescription,
      loading: true,
    };

    const { region } = render(state);
    expect(widget(region, 'code-navigation').textContent).not.toMatch(/\b3\b/);
    expect(widget(region, 'commits-navigation').textContent).not.toMatch(/\b2\b/);
    expect(widget(region, 'pull-requests-navigation').textContent).not.toMatch(/\b1\b/);
    expect(widget(region, 'repository-pulse').textContent).not.toMatch(/\b(?:1|2|3)\b/);
    expect(widget(region, 'file-workbench').textContent).not.toContain('pom.xml');
    expect(widget(region, 'project-document').textContent).not.toContain('Second paragraph.');
    expect(widget(region, 'about-summary').textContent)
      .not.toContain('Magrathea Git is a local-first Git forge.');

    for (const widgetId of [
      'code-navigation',
      'commits-navigation',
      'pull-requests-navigation',
      'file-workbench',
      'project-document',
      'about-summary',
      'repository-pulse',
    ]) {
      expect(widget(region, widgetId).textContent).toMatch(/updating|unavailable|incomplete/i);
    }
  });

  it('keeps every planned runway row visibly planned, reasoned, number-free, and inert', () => {
    const { region } = render();
    const planned = widgetNodes(region).filter(
      (node) => node.getAttribute('data-widget-status') === 'planned',
    );

    expect(planned).toHaveLength(7);
    for (const row of planned) {
      expect(row.tagName).toBe('DIV');
      expect(row.textContent).toMatch(/\bPlanned\b/);
      expect(row.textContent).toMatch(/\brelation\b/i);
      expect(row.textContent).not.toMatch(/\d/);
      expect(row.textContent).not.toMatch(/Jenkins|Nexus/i);
      expect(row.getAttribute('data-interaction')).toBe('none');
      expect(descendants(row).map((node) => node.tagName)
        .every((tag) => ['DIV', 'SPAN', 'IMG'].includes(tag))).toBe(true);
      expect(descendants(row).some((node) => node.tagName === 'A')).toBe(false);
      expect(descendants(row).some((node) => node.tagName === 'BUTTON')).toBe(false);
      expect(allElements(row).some((node) => node.hasAttribute('href'))).toBe(false);
      expect(allElements(row).every((node) => (
        [...node.listeners.values()].flat().length === 0
      ))).toBe(true);
    }
  });

  it('uses decorative registry icons with visible labels and truthful current/inactive tab semantics', () => {
    const { region, router } = render();

    for (const [widgetId, , iconId] of EXPECTED_WIDGETS) {
      const node = widget(region, widgetId);
      const image = iconIn(node);
      expect(image?.getAttribute('data-icon-id')).toBe(iconId);
      expect(image?.getAttribute('src')).toMatch(/^\/app\/assets\/forge-icons-v3\//);
      expect(image?.getAttribute('alt')).toBe('');
      expect(image?.getAttribute('aria-hidden')).toBe('true');
      expect(node.textContent.trim().length).toBeGreaterThan(0);
    }

    const images = allElements(region).filter((node) => (
      node.tagName === 'IMG' && node.hasAttribute('data-icon-id')
    ));
    const expectedIconInventory = [...new Set(
      EXPECTED_WIDGETS.map(([, , iconId]) => iconId),
    )];
    expect([...new Set(images.map((image) => image.getAttribute('data-icon-id')))])
      .toEqual(expectedIconInventory);
    for (const image of images) {
      let labelledAncestor = image.parentElement;
      while (labelledAncestor != null
        && labelledAncestor.tagName !== 'A'
        && labelledAncestor.tagName !== 'BUTTON'
        && !labelledAncestor.hasAttribute('data-widget-id')) {
        labelledAncestor = labelledAncestor.parentElement;
      }
      expect(labelledAncestor?.textContent.trim().length).toBeGreaterThan(0);
    }

    const code = widget(region, 'code-navigation');
    expect(code.tagName).toBe('SPAN');
    expect(code.getAttribute('aria-current')).toBe('page');
    expect(code.hasAttribute('href')).toBe(false);
    expect(code.listeners.get('click') ?? []).toHaveLength(0);

    const commits = widget(region, 'commits-navigation');
    expect(commits.tagName).toBe('A');
    expect(commits.getAttribute('href')).toBe(`#/repositories/${REPOSITORY_ID}/commits`);
    expect(commits.getAttribute('data-hal-relation')).toBe(COMMITS_REL);
    expect(commits.getAttribute('data-hal-href'))
      .toBe(`/api/repositories/${REPOSITORY_ID}/commits`);
    commits.dispatch('click', { ctrlKey: true });
    expect(router.goCommits).not.toHaveBeenCalled();
    commits.dispatch('click');
    expect(router.goCommits).toHaveBeenCalledTimes(1);

    const pullRequests = widget(region, 'pull-requests-navigation');
    expect(pullRequests.tagName).toBe('A');
    expect(pullRequests.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/pull-requests`);
    expect(pullRequests.getAttribute('data-hal-href'))
      .toBe(`/api/repositories/${REPOSITORY_ID}/pull-requests`);
  });

  it('preserves repository, file, commit, pull-request, detail, and blob actions', () => {
    const { region, router } = render();

    const latest = widget(region, 'latest-commit');
    expect(latest.tagName).toBe('A');
    expect(latest.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/commits/${COMMIT_ID}`);
    latest.dispatch('click');
    expect(router.goCommit).toHaveBeenCalledWith(COMMIT_ID);

    const collection = widget(region, 'repository-collection-action');
    expect(collection.tagName).toBe('A');
    expect(collection.getAttribute('data-hal-href'))
      .toBe(`/api/groups/${GROUP_ID}/repositories`);
    collection.dispatch('click');
    expect(router.goGroup).toHaveBeenCalledTimes(1);

    const refresh = widget(region, 'refresh-repository-action');
    expect(refresh.tagName).toBe('BUTTON');
    expect(refresh.getAttribute('data-hal-href'))
      .toBe(`/api/repositories/${REPOSITORY_ID}`);
    refresh.dispatch('click');
    expect(router.refreshCurrent).toHaveBeenCalledTimes(1);

    const fileEntries = byClass(widget(region, 'file-workbench'), 'file-browser-entry');
    const project = fileEntries.find((entry) => entry.textContent.includes('project.md'));
    const directory = fileEntries.find((entry) => entry.textContent.includes('src'));
    expect(project.tagName).toBe('A');
    expect(project.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/blob/${COMMIT_ID}/project.md`);
    project.dispatch('click');
    expect(router.openFile).toHaveBeenCalledWith('project.md');
    expect(directory.tagName).toBe('BUTTON');
    directory.dispatch('click');
    expect(router.openDirectory).toHaveBeenCalledWith('src');

    const commitsState = createState('commits');
    const { region: commitsRegion, router: commitsRouter } = render(commitsState);
    expect(widget(commitsRegion, 'commits-navigation').tagName).toBe('SPAN');
    const commitLink = byClass(commitsRegion, 'commit-object-link')[0];
    expect(commitLink.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/commits/${COMMIT_ID}`);
    commitLink.dispatch('click');
    expect(commitsRouter.goCommit).toHaveBeenCalledWith(COMMIT_ID);
    expect(commitsRegion.textContent).toContain(`Commit ${COMMIT_ID}`);

    const pullRequestsState = createState('pull-requests');
    const { region: pullRequestsRegion, router: pullRequestsRouter } = render(pullRequestsState);
    expect(widget(pullRequestsRegion, 'pull-requests-navigation').tagName).toBe('SPAN');
    const pullRequestLink = byClass(pullRequestsRegion, 'pull-request-entry')[0];
    expect(pullRequestLink.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/pull-requests/42`);
    pullRequestLink.dispatch('click');
    expect(pullRequestsRouter.openPullRequest).toHaveBeenCalledWith('42');
    expect(pullRequestsRegion.textContent).toContain('Add roadmap');

    const blobState = createState();
    blobState.blob = {
      representation: {
        repositoryId: REPOSITORY_ID,
        commitId: COMMIT_ID,
        path: 'pom.xml',
        content: 'PHByb2plY3Q+PC9wcm9qZWN0Pg==',
      },
      offline: false,
      loading: false,
    };
    const { region: blobRegion } = render(blobState);
    expect(blobRegion.textContent).toContain('pom.xml');
    expect(byClass(blobRegion, 'file-blob')[0].textContent).toBe('<project></project>');
    const ordered = allElements(blobRegion);
    expect(ordered.indexOf(byClass(blobRegion, 'file-blob')[0]))
      .toBeLessThan(ordered.indexOf(widget(blobRegion, 'project-document')));
    expect(ordered.indexOf(widget(blobRegion, 'project-document')))
      .toBeLessThan(ordered.indexOf(widget(blobRegion, 'about-summary')));
  });
});
