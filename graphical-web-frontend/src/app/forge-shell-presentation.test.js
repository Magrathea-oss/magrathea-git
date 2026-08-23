import { beforeEach, describe, expect, it } from 'vitest';
import { readFile } from 'node:fs/promises';
import { createRouter } from './router.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';

// This is a lower-level presentation contract. It verifies rendered semantics
// and truthful UI states; it does not certify layout, contrast, or visual polish.

class TestElement {
  constructor(tagName) {
    this.tagName = String(tagName).toUpperCase();
    this.children = [];
    this.parentElement = null;
    this.dataset = {};
    this.attributes = new Map();
    this.listeners = new Map();
    this.className = '';
    this.disabled = false;
    this.hidden = false;
    this._text = '';
    this._innerHTML = '';
    this.classList = {
      add: (...names) => {
        const classes = new Set(this.className.split(/\s+/).filter(Boolean));
        names.forEach((name) => classes.add(name));
        this.className = [...classes].join(' ');
      },
      contains: (name) => this.className.split(/\s+/).includes(name),
      remove: (...names) => {
        const removed = new Set(names);
        this.className = this.className
          .split(/\s+/)
          .filter((name) => name && !removed.has(name))
          .join(' ');
      },
    };
  }

  get textContent() {
    return this._text + this.children.map((child) => child.textContent ?? '').join('');
  }

  set textContent(value) {
    this._text = value == null ? '' : String(value);
    this.children = [];
    this._innerHTML = '';
  }

  get innerHTML() {
    return this._innerHTML;
  }

  set innerHTML(value) {
    this._innerHTML = value == null ? '' : String(value);
    this._text = this._innerHTML.replace(/<[^>]*>/g, ' ');
    this.children = [];
  }

  append(...children) {
    for (const child of children) {
      if (child == null) {
        continue;
      }
      if (typeof child === 'string') {
        this._text += child;
      } else {
        child.parentElement = this;
        this.children.push(child);
      }
    }
  }

  appendChild(child) {
    this.append(child);
    return child;
  }

  prepend(...children) {
    for (const child of [...children].reverse()) {
      if (typeof child === 'string') {
        this._text = child + this._text;
      } else if (child != null) {
        child.parentElement = this;
        this.children.unshift(child);
      }
    }
  }

  replaceChildren(...children) {
    this.children = [];
    this._text = '';
    this._innerHTML = '';
    this.append(...children);
  }

  setAttribute(name, value) {
    const normalizedName = String(name).toLowerCase();
    const normalizedValue = String(value);
    this.attributes.set(normalizedName, normalizedValue);
    if (normalizedName === 'class') {
      this.className = normalizedValue;
    } else if (normalizedName === 'disabled') {
      this.disabled = true;
    } else if (normalizedName.startsWith('data-')) {
      const key = normalizedName
        .slice(5)
        .replace(/-([a-z])/g, (_, letter) => letter.toUpperCase());
      this.dataset[key] = normalizedValue;
    }
  }

  getAttribute(name) {
    const normalizedName = String(name).toLowerCase();
    if (this.attributes.has(normalizedName)) {
      return this.attributes.get(normalizedName);
    }
    if (normalizedName === 'class' && this.className) {
      return this.className;
    }
    return null;
  }

  hasAttribute(name) {
    return this.attributes.has(String(name).toLowerCase());
  }

  removeAttribute(name) {
    const normalizedName = String(name).toLowerCase();
    this.attributes.delete(normalizedName);
    if (normalizedName === 'disabled') {
      this.disabled = false;
    }
  }

  addEventListener(type, listener) {
    const listeners = this.listeners.get(type) ?? [];
    listeners.push(listener);
    this.listeners.set(type, listeners);
  }
}

function installTestDocument() {
  globalThis.document = {
    createElement: (tagName) => new TestElement(tagName),
    createDocumentFragment: () => new TestElement('#fragment'),
    createTextNode: (text) => {
      const node = new TestElement('#text');
      node.textContent = text;
      return node;
    },
  };
}

function allElements(root) {
  return [
    root,
    ...root.children.flatMap((child) => allElements(child)),
  ].filter((node) => !node.tagName.startsWith('#'));
}

function normalizedText(node) {
  return String(node?.textContent ?? '').replace(/\s+/g, ' ').trim();
}

function attribute(node, name) {
  if (node == null) {
    return null;
  }
  const fromAttribute = node.getAttribute?.(name);
  if (fromAttribute != null) {
    return fromAttribute;
  }
  if (name === 'href' && node.href != null) {
    return String(node.href);
  }
  if (name === 'role' && node.role != null) {
    return String(node.role);
  }
  if (name === 'aria-label' && node.ariaLabel != null) {
    return String(node.ariaLabel);
  }
  if (name === 'aria-busy' && node.ariaBusy != null) {
    return String(node.ariaBusy);
  }
  return null;
}

function accessibleName(node) {
  return attribute(node, 'aria-label') || normalizedText(node);
}

function isDisabled(node) {
  return node.disabled === true
    || node.hasAttribute?.('disabled')
    || attribute(node, 'aria-disabled') === 'true';
}

function renderGroups(state) {
  const region = new TestElement('section');
  const router = { goGroup() {}, goHome() {}, goRepository() {} };
  renderGroupsView({ state, region, router });
  return region;
}

function openingTags(markup, tagName) {
  return [...markup.matchAll(new RegExp(`<${tagName}\\b[^>]*>`, 'gi'))]
    .map((match) => match[0]);
}

function markupAttribute(tag, name) {
  const escapedName = name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = tag.match(new RegExp(
    `\\s${escapedName}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s>]+))`,
    'i',
  ));
  return match?.[1] ?? match?.[2] ?? match?.[3] ?? null;
}

function elementsNamed(root, tagName, name) {
  return allElements(root).filter((node) => (
    node.tagName === tagName.toUpperCase()
    && accessibleName(node).includes(name)
  ));
}

function hasExplicitStatus(root, textPattern) {
  return allElements(root).some((node) => {
    const role = attribute(node, 'role');
    const isStatus = node.tagName === 'PROGRESS'
      || role === 'status'
      || role === 'progressbar'
      || attribute(node, 'aria-live') != null;
    return isStatus && textPattern.test(accessibleName(node));
  });
}

const UNSUPPORTED_CAPABILITIES = [
  'Issues',
  'Merge requests',
  'CI/CD',
  'Activity',
  'Stars',
  'Notifications',
  'Administration',
  'Settings',
];

describe('forge-shell presentation contract (REQ-WEB-020)', () => {
  beforeEach(() => installTestDocument());

  it('keeps a minimal global Catalog landmark distinct from contextual breadcrumbs', async () => {
    const html = await readFile(new URL('../../index.html', import.meta.url), 'utf8');
    const header = html.match(/<header\b[^>]*>[\s\S]*?<\/header>/i)?.[0] ?? '';
    const navigationTags = openingTags(html, 'nav');
    const navigationLabels = navigationTags.map((tag) => markupAttribute(tag, 'aria-label') ?? '');
    const globalNavigation = html.match(
      /<nav\b[^>]*aria-label="Global navigation"[^>]*>[\s\S]*?<\/nav>/i,
    )?.[0] ?? '';

    expect.soft(openingTags(html, 'header')).toHaveLength(1);
    expect.soft(openingTags(html, 'main')).toHaveLength(1);
    expect.soft(
      navigationLabels.some((label) => /\b(?:global|primary|main)\b/i.test(label)),
      'global navigation needs its own accessible landmark name',
    ).toBe(true);
    expect.soft(
      navigationLabels.some((label) => /\b(?:breadcrumb|context)\w*\b/i.test(label)),
      'contextual breadcrumbs need a distinct accessible landmark name',
    ).toBe(true);
    expect.soft(globalNavigation).toMatch(/\bCatalog\b/);
    expect.soft(globalNavigation).not.toMatch(/\bExplore\b/i);
    expect.soft(openingTags(header, 'input'), 'unsupported global search must be absent')
      .toHaveLength(0);
    expect.soft(header).not.toMatch(/\bHAL catalog\b/i);
  });

  it('keeps source branding original and provides keyboard-visible focus hooks', async () => {
    const [html, css] = await Promise.all([
      readFile(new URL('../../index.html', import.meta.url), 'utf8'),
      readFile(new URL('../../style.css', import.meta.url), 'utf8'),
    ]);
    const focusRules = [...css.matchAll(/([^{}]+)\{([^{}]*)\}/g)]
      .filter(([, selector]) => selector.includes(':focus-visible'));
    const vendorReferences = [...`${html}\n${css}`.matchAll(/\b(?:github|gitlab|octocat|tanuki)\b/gi)]
      .map((match) => match[0].toLowerCase());

    expect.soft([...new Set(vendorReferences)], 'source must not reference competitor branding')
      .toEqual([]);
    expect.soft(focusRules.length, 'interactive elements need a :focus-visible hook')
      .toBeGreaterThan(0);
    if (focusRules.length > 0) {
      expect.soft(
        focusRules.some(([, , declarations]) => /(?:outline|box-shadow)\s*:/i.test(declarations)),
        'a focus hook must expose a visible outline or focus ring',
      ).toBe(true);
      for (const [, , declarations] of focusRules) {
        expect.soft(declarations).not.toMatch(/outline\s*:\s*(?:none|0(?:\s|;|$))/i);
      }
    }
  });

  it('renders current HAL values with a semantic heading hierarchy and advertised-link semantics', () => {
    const rootName = 'orion-root-7c91';
    const rootId = '11111111-2222-3333-4444-555555555555';
    const rootHref = `https://git.example.test/api/groups/${rootId}`;
    const root = renderGroups({
      kind: 'groups',
      title: 'Groups',
      representation: {
        groups: [{
          groupId: rootId,
          slug: rootName,
          route: rootName,
          _links: { self: { href: rootHref } },
        }],
        page: { limit: 25, complete: true, truncated: false },
        _links: { self: { href: 'https://git.example.test/api/groups' } },
      },
      offline: false,
    });

    const childName = 'orbital-platform-4a62';
    const childId = '22222222-3333-4444-5555-666666666666';
    const childHref = `https://git.example.test/api/groups/${childId}`;
    const repositoryName = 'comet-store-9f31';
    const detail = renderGroups({
      kind: 'groups',
      title: rootName,
      representation: {
        slug: rootName,
        route: rootName,
        children: [{
          groupId: childId,
          slug: childName,
          route: `${rootName}/${childName}`,
          _links: { self: { href: childHref } },
        }],
        repositories: [{
          name: repositoryName,
          canonicalPath: `${rootName}/${repositoryName}`,
          _links: {},
        }],
        _links: { self: { href: rootHref } },
      },
      offline: false,
    });

    const rootLinks = elementsNamed(root, 'a', rootName);
    expect.soft(rootLinks, 'a HAL navigation affordance must render as a link').toHaveLength(1);
    if (rootLinks.length === 1) {
      expect.soft(attribute(rootLinks[0], 'href')).toBe(`#/groups/${rootId}`);
      expect.soft(attribute(rootLinks[0], 'data-hal-href')).toBe(rootHref);
    }
    expect.soft(elementsNamed(root, 'button', rootName), 'navigation must not be a button')
      .toHaveLength(0);

    const headings = allElements(detail).filter((node) => /^H[1-6]$/.test(node.tagName));
    expect.soft(
      headings.some((heading) => heading.tagName === 'H1' && normalizedText(heading).includes(rootName)),
      'the current group needs the page-level heading',
    ).toBe(true);
    for (let index = 1; index < headings.length; index += 1) {
      const previousLevel = Number(headings[index - 1].tagName.slice(1));
      const currentLevel = Number(headings[index].tagName.slice(1));
      expect.soft(currentLevel, 'heading levels must not skip semantic levels')
        .toBeLessThanOrEqual(previousLevel + 1);
    }

    expect.soft(normalizedText(detail)).toContain(childName);
    expect.soft(normalizedText(detail)).toContain(repositoryName);
    const childLinks = elementsNamed(detail, 'a', childName);
    expect.soft(childLinks, 'an advertised child-group relation must render as a link').toHaveLength(1);
    if (childLinks.length === 1) {
      expect.soft(attribute(childLinks[0], 'href')).toBe(`#/groups/${childId}`);
      expect.soft(attribute(childLinks[0], 'data-hal-href')).toBe(childHref);
    }
    expect.soft(elementsNamed(detail, 'button', childName), 'child navigation must not be a button')
      .toHaveLength(0);
    expect.soft(
      [
        ...elementsNamed(detail, 'a', repositoryName),
        ...elementsNamed(detail, 'button', repositoryName),
      ],
      'a repository summary without an advertised relation must remain non-interactive',
    ).toHaveLength(0);
  });

  it('keeps unsupported forge capabilities visibly planned or inert without fabricated counts', () => {
    const region = renderGroups({
      kind: 'groups',
      title: 'orion-root-7c91',
      representation: {
        slug: 'orion-root-7c91',
        route: 'orion-root-7c91',
        children: [],
        repositories: [],
        _links: { self: { href: 'https://git.example.test/api/groups/7c91' } },
      },
      offline: false,
    });
    const elements = allElements(region);
    const findings = [];

    for (const capability of UNSUPPORTED_CAPABILITIES) {
      const otherCapabilities = UNSUPPORTED_CAPABILITIES.filter((candidate) => candidate !== capability);
      const containers = elements
        .filter((node) => normalizedText(node).includes(capability))
        .filter((node) => otherCapabilities.every(
          (otherCapability) => !normalizedText(node).includes(otherCapability),
        ))
        .sort((left, right) => normalizedText(left).length - normalizedText(right).length);

      if (containers.length === 0) {
        findings.push(`${capability}: missing disabled or Planned presentation`);
        continue;
      }

      const container = containers[0];
      const controls = allElements(container).filter((node) => node.tagName === 'A' || node.tagName === 'BUTTON');
      const enabledControls = controls.filter((control) => !isDisabled(control));
      const hasDisabledControl = controls.some((control) => isDisabled(control));
      const isPlanned = /\bplanned\b/i.test(normalizedText(container));
      const handlers = controls.flatMap((control) => [...control.listeners.values()]).flat();

      if (!hasDisabledControl && !isPlanned) {
        findings.push(`${capability}: neither disabled nor labelled Planned`);
      }
      if (enabledControls.length > 0) {
        findings.push(`${capability}: exposes an enabled control`);
      }
      if (handlers.length > 0) {
        findings.push(`${capability}: installs a working handler`);
      }
      if (/\d/.test(normalizedText(container))) {
        findings.push(`${capability}: displays a fabricated count`);
      }
    }

    expect(findings).toEqual([]);
  });

  it('presents retained loading context and an explanatory live empty state', () => {
    const loadingContext = 'orion-root-7c91';
    const loading = renderGroups({
      kind: 'groups',
      title: loadingContext,
      loading: true,
      representation: {
        slug: loadingContext,
        route: loadingContext,
        children: [],
        repositories: [],
        _links: { self: { href: 'https://git.example.test/api/groups/7c91' } },
      },
      offline: false,
    });
    expect.soft(normalizedText(loading), 'loading must retain the current page context')
      .toContain(loadingContext);
    expect.soft(
      hasExplicitStatus(loading, /\b(?:loading|updating)\b/i),
      'loading needs an explicit, accessible progress indication',
    ).toBe(true);

    const empty = renderGroups({
      kind: 'groups',
      title: 'Groups',
      representation: {
        groups: [],
        page: { limit: 25, complete: true, truncated: false },
        _links: { self: { href: 'https://git.example.test/api/groups' } },
      },
      offline: false,
    });
    expect.soft(normalizedText(empty), 'an empty root page must explain that it has no live groups')
      .toMatch(/no\s+(?:live\s+)?(?:groups|namespaces|items)\b/i);
  });

  it('does not replace an unavailable response with sample data and offers a retry action', async () => {
    const region = new TestElement('section');
    let renderedState = null;
    let router;
    const halClient = {
      fetchRoot: async () => {
        throw new Error('network unavailable');
      },
      fetchHref: async () => {
        throw new Error('network unavailable');
      },
      fetchRepos: async () => {
        throw new Error('network unavailable');
      },
    };
    router = createRouter({
      rootEl: region,
      halClient,
      render: (state) => {
        renderedState = state;
        renderGroupsView({ state, region, router });
      },
    });

    await router.goHome();

    expect.soft(renderedState?.offline).toBe(true);
    expect.soft(
      renderedState?.representation?.groups ?? [],
      'an unavailable live request must not become a fabricated sample collection',
    ).toHaveLength(0);
    expect.soft(normalizedText(region)).toMatch(/(?:offline|unavailable|could not load)\b/i);
    expect.soft(elementsNamed(region, 'button', 'Retry'), 'retry is an action and must be a button')
      .toHaveLength(1);
  });

  it('announces when a bounded live page is truncated', () => {
    const region = renderGroups({
      kind: 'groups',
      title: 'Groups',
      representation: {
        groups: [{
          slug: 'orion-root-7c91',
          route: 'orion-root-7c91',
          _links: { self: { href: 'https://git.example.test/api/groups/7c91' } },
        }],
        page: { limit: 1, complete: false, truncated: true },
        _links: { self: { href: 'https://git.example.test/api/groups' } },
      },
      offline: false,
    });

    expect(normalizedText(region)).toMatch(
      /truncated\b|(?:more|additional)\b.*(?:available|exist|remain|beyond)\b/i,
    );
  });
});

describe('repository page presentation (REQ-WEB-001)', () => {
  beforeEach(() => installTestDocument());

  function renderRepository(state) {
    const region = new TestElement('section');
    const router = {
      goCode() {},
      goCommits() {},
      goPullRequests() {},
      openDirectory() {},
      openFile() {},
    };
    renderRepositoriesView({ state, region, router });
    return region;
  }

  it('presents the local repository name, retains canonical identity data, and exposes advertised Code/Commits/Pull requests navigation', () => {
    const region = renderRepository({
      kind: 'repositories',
      title: 'road-runner',
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        name: 'road-runner',
        canonicalPath: 'engineering/platform/road-runner',
        _links: {
          'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
          'urn:magrathea-git:rel:commits': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/commits' },
          'urn:magrathea-git:rel:pull-requests': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests' },
        },
      },
      offline: false,
      section: 'code',
      code: {
        tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree',
        commits: '/api/repositories/11111111-2222-3333-4444-555555555555/commits',
        pullRequests: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
      },
      rootTree: {
        representation: {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          ref: 'refs/heads/main',
          commitId: 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
          treePath: '',
          entries: [
            { path: 'src', kind: 'DIRECTORY', mode: '040755', objectId: 'abc111' },
            { path: 'pom.xml', kind: 'FILE', mode: '100644', objectId: 'abc222' },
          ],
          page: { complete: true, truncated: false },
        },
        offline: false,
        loading: false,
      },
    });

    const normalized = normalizedText(region);
    const identity = allElements(region).find((node) => (
      node.getAttribute('data-widget-id') === 'repository-identity'
    ));
    const heading = allElements(identity).find((node) => node.tagName === 'H1');
    expect.soft(heading?.textContent, 'the repository heading must remain local')
      .toBe('road-runner');
    expect.soft(identity?.getAttribute('data-repository-path'))
      .toBe('engineering/platform/road-runner');
    const tabs = allElements(region).filter((node) => (
      /repository-tab/.test(node.className)
      && ['A', 'SPAN'].includes(node.tagName)
      && node.hasAttribute('data-widget-id')
    ));
    expect.soft(tabs, 'the repository nav must render all three section semantics')
      .toHaveLength(3);
    expect.soft(
      tabs.map((tab) => tab.getAttribute('data-widget-id')),
      'the primary repository nav must expose the three supported sections',
    ).toEqual([
      'code-navigation',
      'commits-navigation',
      'pull-requests-navigation',
    ]);
    expect.soft(tabs[0].tagName, 'the current Code tab must be non-interactive')
      .toBe('SPAN');
    expect.soft(tabs[0].getAttribute('aria-current')).toBe('page');
    expect.soft(tabs.slice(1).every((tab) => tab.tagName === 'A')).toBe(true);

    // The file browser renders one level at a time from the live tree entries.
    expect.soft(normalized).toContain('src');
    expect.soft(normalized).toContain('pom.xml');
  });

  it('keeps repository sections inert when the current representation advertises no code affordances', () => {
    const region = renderRepository({
      kind: 'repositories',
      title: 'road-runner',
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        name: 'road-runner',
        canonicalPath: 'engineering/platform/road-runner',
        _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
      },
      offline: false,
      section: 'code',
      code: { tree: null, commits: null, pullRequests: null },
    });

    const tabLinks = allElements(region).filter((node) => (
      node.tagName === 'A' && /repository-tab/.test(node.className)
    ));
    const tabButtons = allElements(region).filter((node) => (
      node.tagName === 'BUTTON' && /repository-tab/.test(node.className)
    ));
    expect.soft([...tabLinks, ...tabButtons], 'no code affordance means no interactive section tab')
      .toHaveLength(0);
  });

  it('renders the commits history surface from live commit values without fabricated metadata', () => {
    const region = renderRepository({
      kind: 'repositories',
      title: 'road-runner',
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        name: 'road-runner',
        canonicalPath: 'engineering/platform/road-runner',
        _links: {},
      },
      offline: false,
      section: 'commits',
      code: {
        tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree',
        commits: '/api/repositories/11111111-2222-3333-4444-555555555555/commits',
        pullRequests: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
      },
      commits: {
        representation: {
          ref: 'refs/heads/main',
          capturedTip: 'abc123',
          commits: [
            { objectId: 'abc123', parents: ['def456'] },
          ],
        },
        offline: false,
        loading: false,
      },
    });

    const normalized = normalizedText(region);
    expect.soft(normalized, 'the commits section must show the live commit object id')
      .toContain('abc123');
  });

  it('renders blob content decoded from the documented file surface', () => {
    const region = renderRepository({
      kind: 'repositories',
      title: 'road-runner',
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        name: 'road-runner',
        canonicalPath: 'engineering/platform/road-runner',
        _links: {},
      },
      offline: false,
      section: 'code',
      code: { tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree', commits: null, pullRequests: null },
      tree: {
        representation: { treePath: 'src/main', entries: [] },
        offline: false,
        loading: false,
      },
      blob: {
        representation: {
          path: 'src/main/App.java',
          content: 'aGVsbG8gTWFncmF0aGVh',
          commitId: 'abc123',
        },
        offline: false,
        loading: false,
      },
    });

    const normalized = normalizedText(region);
    expect.soft(normalized, 'the blob content must be decoded from the live file representation')
      .toContain('hello Magrathea');
  });

  it('wires advertised repository navigation links to working router actions (AC-LINK-1)', () => {
    const invoked = [];
    const router = {
      goCode() { invoked.push('code'); },
      goCommits() { invoked.push('commits'); },
      goPullRequests() { invoked.push('pull-requests'); },
      goGroup() { invoked.push('group'); },
      goRepository() { invoked.push('repository'); },
      openDirectory() {},
      openFile() {},
    };
    const region = new TestElement('section');
    renderRepositoriesView({
      region,
      router,
      state: {
        kind: 'repositories',
        title: 'road-runner',
        representation: {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          name: 'road-runner',
          canonicalPath: 'engineering/platform/road-runner',
          parentGroupId: '22222222-2222-3333-4444-555555555555',
          _links: {
            self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' },
            'urn:magrathea-git:rel:repositories-navigation': { href: '/api/groups/22222222-2222-3333-4444-555555555555/repositories' },
            'urn:magrathea-git:rel:code-tree': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/tree' },
            'urn:magrathea-git:rel:commits': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/commits' },
            'urn:magrathea-git:rel:pull-requests': { href: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests' },
          },
        },
        offline: false,
        parentGroup: {
          groupId: '22222222-2222-3333-4444-555555555555',
          route: 'engineering/platform',
          _links: { self: { href: '/api/groups/22222222-2222-3333-4444-555555555555' } },
        },
        groupHref: '/api/groups/22222222-2222-3333-4444-555555555555',
        routeHref: '#/repositories/11111111-2222-3333-4444-555555555555/code',
        breadcrumbs: [{
          title: 'engineering',
          href: '#/groups/22222222-2222-3333-4444-555555555555',
          resourceHref: '/api/groups/22222222-2222-3333-4444-555555555555',
        }],
        section: 'code',
        code: {
          tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree',
          commits: '/api/repositories/11111111-2222-3333-4444-555555555555/commits',
          pullRequests: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
        },
      },
    });

    const primaryLinks = allElements(region).filter((node) => (
      node.tagName === 'A' && /repository-tab/.test(node.className)
    ));
    const currentTab = allElements(region).find((node) => (
      node.getAttribute('data-widget-id') === 'code-navigation'
    ));
    const contextualLinks = allElements(region).filter((node) => (
      node.tagName === 'A' && /advertised-link/.test(node.className)
    ));
    const refresh = allElements(region).find((node) => (
      node.tagName === 'BUTTON'
      && node.getAttribute('data-widget-id') === 'refresh-repository-action'
    ));
    expect.soft(primaryLinks, 'inactive code relations belong in the primary repository nav')
      .toHaveLength(2);
    expect.soft(currentTab?.tagName, 'the current Code destination is non-interactive')
      .toBe('SPAN');
    expect.soft(contextualLinks, 'repository collection stays a canonical contextual link')
      .toHaveLength(1);
    expect.soft(refresh?.tagName, 'repository refresh stays a keyboard-operable button')
      .toBe('BUTTON');
    expect.soft(invoked, 'no router action runs before activation').toHaveLength(0);

    // Inactive section links, collection navigation, and refresh must all carry
    // working router activation. The current Code tab deliberately carries none.
    for (const control of [...primaryLinks, ...contextualLinks, refresh]) {
      const handlers = control.listeners?.get?.('click') ?? [];
      expect.soft(
        handlers.length,
        `repository control must not be dead: ${accessibleName(control)}`,
      ).toBeGreaterThan(0);
      handlers[0]({ button: 0, preventDefault() {} });
    }

    expect.soft(invoked.length, 'every actionable repository control must reach a router action')
      .toBe(4);
    expect.soft(invoked).not.toContain('code');
    expect.soft(invoked).toContain('commits');
    expect.soft(invoked).toContain('pull-requests');
    expect.soft(invoked).toContain('group');
    expect.soft(invoked).toContain('repository');
  });

  it('withholds the file workbench when no exact commit identity can open blobs (AC-LINK-1)', () => {
    const region = new TestElement('section');
    const router = {
      goCode() {},
      goCommits() {},
      goPullRequests() {},
      openDirectory() {},
      openFile() {},
    };
    renderRepositoriesView({
      region,
      router,
      state: {
        kind: 'repositories',
        title: 'road-runner',
        representation: {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          name: 'road-runner',
          canonicalPath: 'engineering/platform/road-runner',
          _links: {},
        },
        offline: false,
        section: 'code',
        code: { tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree', commits: null, pullRequests: null },
        rootTree: {
          representation: {
            repositoryId: '11111111-2222-3333-4444-555555555555',
            treePath: '',
            entries: [
              { path: 'src', kind: 'DIRECTORY', mode: '040755', objectId: 'abc111' },
              { path: 'pom.xml', kind: 'FILE', mode: '100644', objectId: 'abc222' },
            ],
            page: { complete: true, truncated: false },
          },
          offline: false,
          loading: false,
        },
      },
    });

    // V3 requires an exact captured commit before exposing the workbench. The
    // projection therefore withholds both stale-looking file and directory rows.
    const workbench = allElements(region).find((node) => (
      node.getAttribute('data-widget-id') === 'file-workbench'
    ));
    const fileEntries = allElements(region).filter((node) => (
      /file-browser-entry/.test(node.className)
    ));
    expect.soft(normalizedText(workbench)).toMatch(/commit unavailable/i);
    expect.soft(fileEntries, 'no exact snapshot means no file or directory action')
      .toHaveLength(0);
  });
});
