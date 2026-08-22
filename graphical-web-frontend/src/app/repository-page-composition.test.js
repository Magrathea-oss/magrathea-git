import { beforeEach, describe, expect, it, vi } from 'vitest';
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
  const canonicalPath = 'engineering/platform/road-runner';
  const tree = {
    ref: 'refs/heads/main',
    commitId: 'abc123',
    treePath: '',
    entries: [
      { path: 'README.md', kind: 'FILE' },
      { path: 'src', kind: 'TREE' },
    ],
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
        [REPOSITORIES_REL]: { href: '/api/groups/platform/repositories' },
        [CODE_TREE_REL]: { href: `/api/repositories/${repositoryId}/tree` },
        [COMMITS_REL]: { href: `/api/repositories/${repositoryId}/commits` },
        [PULL_REQUESTS_REL]: { href: `/api/repositories/${repositoryId}/pull-requests` },
      },
    },
    offline: false,
    loading: false,
    section,
    breadcrumbs: [{ title: canonicalPath, href: `/api/repositories/${repositoryId}` }],
    groupHref: '/api/groups/platform',
    create: { repository: '/api/groups/platform/repositories' },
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
        capturedTip: 'abc123',
        commits: [{ objectId: 'abc123', parents: [] }],
      },
      offline: false,
      loading: false,
    },
    projectDescription: {
      representation: {
        path: 'README.md',
        commitId: 'abc123',
        content: 'Um9hZCBSdW5uZXIgcHJvamVjdCBkZXNjcmlwdGlvbg==',
      },
      offline: false,
      loading: false,
      request: {
        repositoryId,
        commitId: 'abc123',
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

describe('repository-first page composition (BL-REQWEB-FORGE-UX-STRUCTURE-v1)', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
  });

  it('orders compact canonical context, primary nav, real Code context, files, and fetched project description', () => {
    const { region } = render('code');
    const view = region.children[0];
    const header = view.children[0];
    const repositoryPage = view.children[1];
    const tabNav = repositoryPage.children[0];
    const codeSection = byClass(repositoryPage, 'repository-section--code')[0];

    expect(hasClass(header, 'repository-header')).toBe(true);
    expect(byClass(header, 'page-heading-artwork')).toHaveLength(0);
    expect(allElements(header).find((node) => node.tagName === 'H1')?.textContent)
      .toBe('engineering/platform/road-runner');
    expect(tabNav.tagName).toBe('NAV');
    expect(tabNav.getAttribute('aria-label')).toBe('Repository sections');

    const ordered = allElements(codeSection);
    const indexes = [
      byClass(codeSection, 'repository-context-toolbar')[0],
      byClass(codeSection, 'repository-ref')[0],
      byClass(codeSection, 'latest-commit-summary')[0],
      byClass(codeSection, 'file-browser-list')[0],
      byClass(codeSection, 'repository-readme')[0],
    ].map((node) => ordered.indexOf(node));
    expect(indexes.every((index) => index >= 0)).toBe(true);
    expect(indexes).toEqual([...indexes].sort((left, right) => left - right));

    const ref = byClass(codeSection, 'repository-ref')[0];
    expect(ref.getAttribute('data-repository-ref')).toBe('refs/heads/main');
    expect(ref.textContent).toContain('main');
    expect(byClass(codeSection, 'latest-commit-summary')[0].textContent).toContain('abc123');
    const readme = byClass(codeSection, 'repository-readme')[0];
    expect(readme.getAttribute('data-readme')).toBe('README.md');
    expect(readme.textContent).toContain('Road Runner project description');
  });

  it('removes the generic navigation card while preserving contextual self, collection, and create actions', () => {
    const { region, router } = render('code');
    const elements = allElements(region);
    expect(region.textContent).not.toContain('Advertised navigation');
    expect(byClass(region, 'catalog-section--navigation')).toHaveLength(0);

    const contextualLinks = byClass(region, 'advertised-link');
    expect(contextualLinks.map((link) => link.getAttribute('data-hal-relation')).sort())
      .toEqual([REPOSITORIES_REL, SELF_REL].sort());
    for (const link of contextualLinks) {
      expect(ancestorWithClass(link, 'repository-section--code')).toBeTruthy();
      link.dispatch('click');
    }
    expect(router.goRepository).toHaveBeenCalledTimes(1);
    expect(router.goGroup).toHaveBeenCalledTimes(1);

    const form = elements.find((node) => node.tagName === 'FORM');
    expect(form).toBeTruthy();
    const details = elements.find((node) => node.tagName === 'DETAILS');
    expect(details).toBeTruthy();
    expect(details.hasAttribute('open')).toBe(false);
    expect(details.getAttribute('data-contextual-action')).not.toBeNull();
    const submit = allElements(form).find((node) => node.tagName === 'BUTTON');
    expect(hasClass(submit, 'button--secondary')).toBe(true);
    expect(hasClass(submit, 'button--primary')).toBe(false);
  });

  it.each([
    ['commits', 'repository-section--commits'],
    ['pull-requests', 'repository-section--pull-requests'],
  ])('keeps the same canonical header and primary nav on the %s surface', (section, sectionClass) => {
    const { region } = render(section);
    const view = region.children[0];
    const repositoryPage = view.children[1];
    const activeSection = byClass(repositoryPage, sectionClass)[0];
    expect(allElements(view).find((node) => node.tagName === 'H1')?.textContent)
      .toBe('engineering/platform/road-runner');
    expect(repositoryPage.children[0].tagName).toBe('NAV');
    expect(activeSection).toBeTruthy();
    expect(byClass(activeSection, 'repository-context-toolbar')).toHaveLength(1);
    expect(byClass(activeSection, 'advertised-link')).toHaveLength(2);
  });
});
