import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderBreadcrumbs } from './breadcrumbs.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';

const ROOT_GROUP_ID = '11111111-2222-3333-4444-555555555555';
const CHILD_GROUP_ID = '22222222-3333-4444-5555-666666666666';
const REPOSITORY_ID = '33333333-4444-5555-6666-777777777777';
const REPOSITORIES_REL = 'urn:magrathea-git:rel:repositories-navigation';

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
      listener({ preventDefault() {}, ...payload });
    }
  }
}

function allElements(root) {
  return [root, ...root.children.flatMap((child) => allElements(child))];
}

function hasClass(node, className) {
  return node.className.split(/\s+/u).includes(className);
}

function byClass(root, className) {
  return allElements(root).filter((node) => hasClass(node, className));
}

function byTag(root, tagName) {
  return allElements(root).filter((node) => node.tagName === tagName.toUpperCase());
}

function rootCrumb() {
  return {
    title: 'Groups',
    kind: 'groups',
    href: '#/groups',
    resourceHref: '/api/groups',
  };
}

const rootGroup = {
  groupId: ROOT_GROUP_ID,
  slug: 'manticore',
  route: 'manticore',
  children: [],
  _links: { self: { href: `/api/groups/${ROOT_GROUP_ID}` } },
};

const childGroup = {
  groupId: CHILD_GROUP_ID,
  parentGroupId: ROOT_GROUP_ID,
  slug: 'magrathea',
  route: 'manticore/magrathea',
  children: [],
  _links: { self: { href: `/api/groups/${CHILD_GROUP_ID}` } },
};

const repository = {
  repositoryId: REPOSITORY_ID,
  parentGroupId: CHILD_GROUP_ID,
  name: 'git',
  canonicalPath: 'manticore/magrathea/git',
  _links: {
    self: { href: `/api/repositories/${REPOSITORY_ID}` },
    [REPOSITORIES_REL]: { href: `/api/groups/${CHILD_GROUP_ID}/repositories` },
  },
};

function groupCrumb(group, title) {
  return {
    title,
    kind: 'group',
    groupId: group.groupId,
    href: `#/groups/${group.groupId}`,
    resourceHref: group._links.self.href,
    representation: group,
  };
}

function repositoryCrumb() {
  return {
    title: 'git',
    kind: 'repository',
    repositoryId: REPOSITORY_ID,
    href: `#/repositories/${REPOSITORY_ID}/code`,
    resourceHref: repository._links.self.href,
    representation: repository,
  };
}

function renderGroups(state, router = {}) {
  const region = new TestElement('section');
  renderGroupsView({ state, region, router });
  return region;
}

function repositoryState() {
  return {
    kind: 'repositories',
    title: 'git',
    representation: repository,
    offline: false,
    loading: false,
    section: 'code',
    routeHref: `#/repositories/${REPOSITORY_ID}/code`,
    breadcrumbs: [
      rootCrumb(),
      groupCrumb(rootGroup, 'manticore'),
      groupCrumb(childGroup, 'magrathea'),
      repositoryCrumb(),
    ],
    parentGroup: childGroup,
    groupHref: childGroup._links.self.href,
    code: { tree: null, commits: null, pullRequests: null },
  };
}

describe('local display-label app integration (BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1)', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
  });

  it.each([
    ['desktop', 1440],
    ['narrow', 390],
  ])('keeps root→manticore→magrathea→git visible labels local and slash-free in the %s DOM', (_viewport, width) => {
    globalThis.innerWidth = width;
    const router = { goGroup: vi.fn(), goRepository: vi.fn() };

    const root = renderGroups({
      kind: 'groups',
      title: 'Groups',
      representation: { groups: [rootGroup] },
      breadcrumbs: [rootCrumb()],
      offline: false,
      loading: false,
    }, router);
    const rootCard = byClass(root, 'entity-card--group')[0];
    expect(byClass(rootCard, 'entity-title')[0].textContent).toBe('manticore');
    expect(rootCard.getAttribute('href')).toBe(`#/groups/${ROOT_GROUP_ID}`);
    expect(rootCard.getAttribute('data-hal-href')).toBe(`/api/groups/${ROOT_GROUP_ID}`);
    expect(rootCard.getAttribute('data-group-route')).toBe('manticore');
    rootCard.dispatch('click', { button: 0 });
    expect(router.goGroup).toHaveBeenLastCalledWith(
      rootGroup,
      'manticore',
      expect.arrayContaining([expect.objectContaining({ title: 'manticore' })]),
    );

    const parent = renderGroups({
      kind: 'groups',
      title: 'manticore',
      representation: { ...rootGroup, children: [childGroup] },
      repositories: { repositories: [] },
      breadcrumbs: [rootCrumb(), groupCrumb(rootGroup, 'manticore')],
      offline: false,
      loading: false,
    }, router);
    const childCard = byClass(parent, 'entity-card--group')[0];
    expect(byTag(parent, 'h1')[0].textContent).toBe('manticore');
    expect(byClass(childCard, 'entity-title')[0].textContent).toBe('magrathea');
    expect(childCard.getAttribute('aria-label')).toMatch(/magrathea.*manticore/i);
    expect(childCard.getAttribute('data-group-route')).toBe('manticore/magrathea');
    expect(childCard.getAttribute('href')).toBe(`#/groups/${CHILD_GROUP_ID}`);
    expect(childCard.getAttribute('data-hal-href')).toBe(`/api/groups/${CHILD_GROUP_ID}`);
    childCard.dispatch('click', { button: undefined });
    expect(router.goGroup).toHaveBeenLastCalledWith(
      childGroup,
      'magrathea',
      expect.arrayContaining([expect.objectContaining({ title: 'magrathea' })]),
    );

    const subgroup = renderGroups({
      kind: 'groups',
      title: 'manticore/magrathea',
      representation: childGroup,
      repositories: { repositories: [repository] },
      breadcrumbs: [
        rootCrumb(),
        groupCrumb(rootGroup, 'manticore'),
        groupCrumb(childGroup, 'magrathea'),
      ],
      offline: false,
      loading: false,
    }, router);
    const repositoryCard = byClass(subgroup, 'entity-card--repository')[0];
    const visibleLabels = [
      byTag(subgroup, 'h1')[0].textContent,
      byClass(repositoryCard, 'entity-title')[0].textContent,
    ];
    expect(visibleLabels).toEqual(['magrathea', 'git']);
    expect(byTag(subgroup, 'h1')[0].getAttribute('aria-label'))
      .toMatch(/magrathea.*manticore/i);
    expect(visibleLabels.every((label) => !label.includes('/'))).toBe(true);
    expect(repositoryCard.getAttribute('aria-label')).toMatch(/git.*manticore.*magrathea/i);
    expect(repositoryCard.getAttribute('data-repository-path'))
      .toBe('manticore/magrathea/git');
    expect(repositoryCard.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/code`);
    expect(repositoryCard.getAttribute('data-hal-href'))
      .toBe(`/api/repositories/${REPOSITORY_ID}`);
    repositoryCard.dispatch('click', { button: 0 });
    expect(router.goRepository).toHaveBeenLastCalledWith(
      repository,
      'git',
      expect.arrayContaining([expect.objectContaining({ title: 'git' })]),
    );
  });

  it('renders a local repository heading with navigable owning-namespace breadcrumbs and canonical identity kept separately', () => {
    const router = { goHome: vi.fn(), goGroup: vi.fn(), goRepository: vi.fn() };
    const state = repositoryState();
    const breadcrumbRegion = new TestElement('nav');
    renderBreadcrumbs(breadcrumbRegion, state.breadcrumbs, router);
    const repositoryRegion = new TestElement('section');
    renderRepositoriesView({ state, region: repositoryRegion, router });

    const crumbNodes = byClass(breadcrumbRegion, 'crumb');
    expect(crumbNodes.map((crumb) => crumb.textContent))
      .toEqual(['Groups', 'manticore', 'magrathea', 'git']);
    expect(crumbNodes.every((crumb) => !crumb.textContent.includes('/'))).toBe(true);
    expect(crumbNodes.slice(1, 3).every((crumb) => crumb.tagName === 'A')).toBe(true);
    expect(crumbNodes.slice(1, 3).map((crumb) => crumb.getAttribute('href'))).toEqual([
      `#/groups/${ROOT_GROUP_ID}`,
      `#/groups/${CHILD_GROUP_ID}`,
    ]);
    expect(crumbNodes.slice(1, 3).map((crumb) => crumb.getAttribute('data-hal-href')))
      .toEqual([`/api/groups/${ROOT_GROUP_ID}`, `/api/groups/${CHILD_GROUP_ID}`]);

    const header = byClass(repositoryRegion, 'repository-identity')[0];
    const heading = byTag(header, 'h1')[0];
    expect(heading.textContent).toBe('git');
    expect(heading.getAttribute('aria-label')).toMatch(/git.*manticore.*magrathea/i);
    expect(header.getAttribute('data-repository-path')).toBe('manticore/magrathea/git');
    expect(state.representation).toBe(repository);

    crumbNodes[1].dispatch('click', { button: 0 });
    crumbNodes[2].dispatch('click', { button: undefined });
    expect(router.goGroup).toHaveBeenNthCalledWith(
      1,
      rootGroup,
      'manticore',
      state.breadcrumbs.slice(0, 2),
    );
    expect(router.goGroup).toHaveBeenNthCalledWith(
      2,
      childGroup,
      'magrathea',
      state.breadcrumbs.slice(0, 3),
    );
  });

  it('renders malformed or mismatched canonical/local data as unavailable rather than guessing a cumulative label', () => {
    const malformedGroup = {
      ...childGroup,
      route: 'manticore//magrathea',
    };
    const mismatchedRepository = {
      ...repository,
      canonicalPath: 'manticore/magrathea/not-git',
    };

    const root = renderGroups({
      kind: 'groups',
      title: 'Groups',
      representation: { groups: [malformedGroup] },
      breadcrumbs: [rootCrumb()],
      offline: false,
      loading: false,
    }, { goGroup: vi.fn() });
    const groupCard = byClass(root, 'entity-card--group')[0];
    expect(groupCard.tagName).toBe('DIV');
    expect(byClass(groupCard, 'entity-title')[0].textContent).toBe('Group label unavailable');
    expect(groupCard.textContent).not.toContain('manticore/magrathea');
    expect(groupCard.getAttribute('aria-label')).toMatch(/unavailable/i);

    const subgroup = renderGroups({
      kind: 'groups',
      title: 'magrathea',
      representation: childGroup,
      repositories: { repositories: [mismatchedRepository] },
      breadcrumbs: [rootCrumb(), groupCrumb(rootGroup, 'manticore'), groupCrumb(childGroup, 'magrathea')],
      offline: false,
      loading: false,
    }, { goRepository: vi.fn() });
    const repositoryCard = byClass(subgroup, 'entity-card--repository')[0];
    expect(repositoryCard.tagName).toBe('DIV');
    expect(byClass(repositoryCard, 'entity-title')[0].textContent)
      .toBe('Repository name unavailable');
    expect(repositoryCard.textContent).not.toContain('manticore/magrathea/not-git');

    const state = {
      ...repositoryState(),
      title: 'manticore/magrathea/not-git',
      representation: mismatchedRepository,
    };
    const repositoryRegion = new TestElement('section');
    renderRepositoriesView({ state, region: repositoryRegion, router: {} });
    expect(byTag(repositoryRegion, 'h1')[0].textContent).toBe('Repository name unavailable');
    expect(repositoryRegion.textContent).toMatch(/display name.*unavailable|name mismatch/i);
    expect(byClass(repositoryRegion, 'repository-identity')[0].getAttribute('data-repository-path'))
      .toBe('manticore/magrathea/not-git');
  });
});
