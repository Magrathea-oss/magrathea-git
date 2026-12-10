import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { readFile } from 'node:fs/promises';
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
const BROWSER_ROUNDING_TOLERANCE_PX = 0.25;
const EXPOSED_SHRUNK_CHEVRON_WIDTH_PX = 9.640625;
const CONTENT_AXIS_WIDTH_PX = 1080;
const DESKTOP_SHELL_GUTTER_WIDTH_PX = 24;
const DESKTOP_PRIMARY_WIDTH_PX = 808;

const EXPECTED_TOOLBAR = [
  ['planned-branch-selector', 'main', 'No selection'],
  ['planned-branches-destination', 'Branches', 'Absent'],
  ['planned-tags-destination', 'Tags', 'Absent'],
  ['planned-go-to-file', 'Go to file', 'No browser'],
  ['planned-add-file', 'Add file', 'No write'],
  ['code-clone', 'Code', 'SSH'],
];

const EXPECTED_SIDEBAR = [
  ['planned-releases', 'Releases', 'Release relation unavailable'],
  ['planned-packages-artifacts', 'Packages / Artifacts', 'Package or artifact relation unavailable'],
  ['planned-contributors', 'Contributors', 'Contributor relation unavailable'],
  ['planned-languages', 'Languages', 'Language data unavailable'],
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

function ancestorWithClass(node, className) {
  let current = node?.parentElement;
  while (current != null) {
    if (hasClass(current, className)) return current;
    current = current.parentElement;
  }
  return null;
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

function cssRule(css, selector) {
  const escapedSelector = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  return css.match(new RegExp(`${escapedSelector}\\s*\\{[^}]*\\}`, 's'))?.[0] ?? '';
}

function cssBlock(css, prelude) {
  const start = css.indexOf(prelude);
  if (start === -1) return '';
  const openingBrace = css.indexOf('{', start + prelude.length);
  if (openingBrace === -1) return '';
  let depth = 0;
  for (let index = openingBrace; index < css.length; index += 1) {
    if (css[index] === '{') depth += 1;
    if (css[index] === '}') depth -= 1;
    if (depth === 0) return css.slice(start, index + 1);
  }
  return '';
}

function cssPixels(rule, property) {
  const escapedProperty = property.replaceAll('-', '\\-');
  const value = rule.match(
    new RegExp(`(?:^|[;{])\\s*${escapedProperty}:\\s*([0-9.]+)px\\s*;`, 's'),
  )?.[1];
  return value == null ? Number.NaN : Number(value);
}

function resolveProtectedFlexBox(rule, constrainedInlineSize) {
  const flex = rule.match(/(?:^|[;{])\s*flex:\s*([0-9.]+)\s+([0-9.]+)\s+([0-9.]+)px\s*;/s);
  const width = cssPixels(rule, 'width');
  const minimumWidth = cssPixels(rule, 'min-width');
  const maximumWidth = cssPixels(rule, 'max-width');
  const height = cssPixels(rule, 'height');
  const minimumHeight = cssPixels(rule, 'min-height');
  const maximumHeight = cssPixels(rule, 'max-height');
  const shrink = Number(flex?.[2]);
  const basis = Number(flex?.[3]);
  const flexedWidth = shrink === 0
    ? basis
    : Math.min(width, constrainedInlineSize);
  return {
    width: Math.min(maximumWidth, Math.max(minimumWidth, flexedWidth)),
    height: Math.min(maximumHeight, Math.max(minimumHeight, height)),
  };
}

function matchesRegisteredBox(box, declaredWidth, declaredHeight) {
  return Math.abs(box.width - declaredWidth) < BROWSER_ROUNDING_TOLERANCE_PX
    && Math.abs(box.height - declaredHeight) < BROWSER_ROUNDING_TOLERANCE_PX;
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
      { path: 'project.md', kind: 'BLOB', _links: {
        'urn:magrathea-git:rel:file': {
          href: `/api/repositories/${REPOSITORY_ID}/file?commitId=${COMMIT_ID}&path=project.md`, templated: false,
        },
      } },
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

describe('V8 repository semantic composition', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
    vi.stubGlobal('location', { origin: 'https://forge.test' });
  });
  afterEach(() => vi.unstubAllGlobals());

  it('renders the approved content-first grid from current projection data', () => {
    const { region } = render();
    const grid = byClass(region, 'workspace-grid')[0];
    const primary = byClass(region, 'repository-primary')[0];
    const toolbar = byClass(region, 'repository-toolbar')[0];
    const browser = byClass(region, 'code-browser')[0];
    const sidebar = byClass(region, 'repository-sidebar')[0];

    expect(grid.children).toEqual([primary, sidebar]);
    expect(primary.children[0]).toBe(toolbar);
    expect(primary.children[1]).toBe(browser);
    expect(toolbar.parentElement).toBe(primary);
    expect(browser.parentElement).toBe(primary);

    const identity = widget(region, 'repository-identity');
    expect(identity.textContent).toContain('git');
    expect(identity.getAttribute('data-repository-path')).toBe('manticore/magrathea/git');
    expect(identity.textContent).toContain('manticore/magrathea');
    expect(widget(region, 'current-ref').textContent).toContain('refs/heads/main');
    expect(widget(region, 'current-ref').getAttribute('data-repository-ref'))
      .toBe('refs/heads/main');

    const tabs = byClass(region, 'repository-tab');
    expect(tabs.map((tab) => tab.textContent)).toEqual(['Code', 'Commits', 'Pull requests']);
    expect(tabs[0].tagName).toBe('SPAN');
    expect(tabs[0].getAttribute('aria-current')).toBe('page');

    const rows = descendants(widget(region, 'file-workbench'))
      .filter((node) => node.tagName === 'TR' && node.hasAttribute('data-source-position'));
    expect(rows.map((row) => row.textContent)).toEqual(['pom.xml', 'project.md', 'src']);
    expect(widget(region, 'latest-commit').textContent).toContain(COMMIT_ID);
    expect(widget(region, 'about-summary').textContent)
      .toContain('Magrathea Git is a local-first Git forge.');
    expect(widget(region, 'about-summary').textContent).toContain('manticore/magrathea/git');
    expect(widget(region, 'project-document').textContent)
      .toContain('# Magrathea Git forge');

    expect(byClass(region, 'repository-runway')).toHaveLength(0);
    expect(byClass(region, 'repository-pulse')).toHaveLength(0);
    expect(byClass(region, 'rail-widget')).toHaveLength(0);
    expect(allElements(region).some((node) => (
      /refresh/i.test(node.getAttribute('data-widget-id') ?? '')
      || /refresh/i.test(node.getAttribute('data-icon-id') ?? '')
    ))).toBe(false);
  });

  it('renders five planned toolbar controls, unavailable SSH, and four sidebar disclosures in exact order with inert semantics', () => {
    const { region } = render();
    const planned = widgetNodes(region).filter(
      (node) => node.getAttribute('data-widget-status') === 'planned',
    );
    expect(planned).toHaveLength(9);

    const toolbar = byClass(region, 'repository-toolbar')[0];
    const toolbarControls = allElements(toolbar).filter((node) => (
      EXPECTED_TOOLBAR.some(([id]) => id === node.getAttribute('data-widget-id'))
    ));
    expect(toolbarControls.map((node) => node.getAttribute('data-widget-id')))
      .toEqual(EXPECTED_TOOLBAR.map(([id]) => id));

    for (const [id, label, reason] of [...EXPECTED_TOOLBAR, ...EXPECTED_SIDEBAR]) {
      const root = widget(region, id);
      expect(root.textContent).toContain(label);
      expect(root.textContent).toContain(id === 'code-clone' ? 'Unavailable' : 'Planned');
      expect(root.textContent).toContain(reason);
      expect(root.textContent).not.toMatch(/\d/);
      expect(root.getAttribute('aria-disabled')).toBe('true');
      expect(root.getAttribute('data-interaction')).toBe('none');
      expect(allElements(root).some((node) => ['A', 'BUTTON', 'INPUT'].includes(node.tagName)))
        .toBe(false);
      expect(allElements(root).every((node) => (
        [...node.listeners.values()].flat().length === 0
      ))).toBe(true);
    }

    const sidebarControls = allElements(byClass(region, 'repository-sidebar')[0])
      .filter((node) => EXPECTED_SIDEBAR.some(
        ([id]) => id === node.getAttribute('data-widget-id'),
      ));
    expect(sidebarControls.map((node) => node.getAttribute('data-widget-id')))
      .toEqual(EXPECTED_SIDEBAR.map(([id]) => id));

    const code = widget(region, 'code-clone');
    const surface = byClass(code, 'control-shape--primary')[0];
    expect(surface.children.map((node) => (
      node.getAttribute('data-primary-label') != null
        ? node.textContent
        : node.getAttribute('data-icon-id')
    ))).toEqual(['forge-code', 'Code', 'forge-chevron']);
    expect(byClass(code, 'split-boundary')).toHaveLength(0);
    expect(byClass(code, 'control-meta')[0].parentElement).toBe(code);
  });

  it('derives the desktop shell and workspace from one 1080px content axis and restores a fluid shared-gutter mobile column', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const rootRule = cssRule(css, ':root');
    const globalInnerRule = cssRule(css, '.global-bar__inner');
    const appMainRule = cssRule(css, '.app-main');
    const workspaceRule = cssRule(css, '.workspace-grid');
    const toolbarRule = cssRule(css, '.repository-toolbar');
    const browserRule = cssRule(css, '.code-browser');
    const goToFileRule = cssRule(css, '.planned-control--go-to-file');

    const contentAxisWidth = Number(
      rootRule.match(/--content-axis-width:\s*([0-9.]+)px\s*;/)?.[1],
    );
    const desktopGutterRem = Number(
      rootRule.match(/--space-5:\s*([0-9.]+)rem\s*;/)?.[1],
    );
    const desktopGutterWidth = desktopGutterRem * 16;
    const primaryWidth = DESKTOP_PRIMARY_WIDTH_PX;
    const gapWidth = cssPixels(workspaceRule, 'gap');
    const sidebarWidth = 244;

    expect(contentAxisWidth).toBe(CONTENT_AXIS_WIDTH_PX);
    expect(rootRule).toMatch(/--shell-gutter:\s*var\(--space-5\)\s*;/s);
    expect(rootRule).toMatch(
      /--shell-width:\s*calc\(\s*var\(--content-axis-width\)\s*\+\s*var\(--shell-gutter\)\s*\+\s*var\(--shell-gutter\)\s*\)\s*;/s,
    );
    for (const rule of [globalInnerRule, appMainRule]) {
      expect(rule).toMatch(
        /(?:^|[;{])\s*width:\s*min\(100%,\s*var\(--shell-width\)\)\s*;/s,
      );
      expect(rule).toMatch(/(?:^|[;{])\s*margin-inline:\s*auto\s*;/s);
      expect(rule).toMatch(/padding[^;]*var\(--shell-gutter\)[^;]*;/s);
    }
    expect(workspaceRule).toMatch(
      /(?:^|[;{])\s*width:\s*var\(--content-axis-width\)\s*;/s,
    );
    expect(workspaceRule).toMatch(/(?:^|[;{])\s*max-width:\s*100%\s*;/s);
    expect(workspaceRule).toMatch(/(?:^|[;{])\s*margin-inline:\s*auto\s*;/s);
    expect(workspaceRule).toMatch(
      /grid-template-columns:\s*808px\s+244px\s*;/s,
    );
    expect(gapWidth).toBe(28);
    expect(primaryWidth + gapWidth + sidebarWidth).toBe(contentAxisWidth);

    const shellWidth = contentAxisWidth + (2 * desktopGutterWidth);
    for (const clientWidth of [1296, 1440]) {
      const shellLeft = (clientWidth - shellWidth) / 2;
      const sharedContentLeft = shellLeft + desktopGutterWidth;
      expect(sharedContentLeft).toBe((clientWidth - contentAxisWidth) / 2);
      expect(sharedContentLeft + contentAxisWidth)
        .toBe((clientWidth + contentAxisWidth) / 2);
    }

    expect(toolbarRule).toMatch(/(?:^|[;{])\s*width:\s*100%\s*;/s);
    expect(browserRule).toMatch(/(?:^|[;{])\s*width:\s*100%\s*;/s);
    expect(cssPixels(goToFileRule, 'width')).toBe(199);

    const mobile = css.slice(css.indexOf('@media (max-width: 48rem)'));
    const mobileRootRule = cssRule(mobile, ':root');
    const fluidAxis = cssBlock(
      css,
      `@container repository-page (inline-size < ${CONTENT_AXIS_WIDTH_PX}px)`,
    );
    const fluidWorkspaceRule = cssRule(fluidAxis, '.workspace-grid');
    expect(mobileRootRule).toMatch(/--shell-gutter:\s*var\(--space-3\)\s*;/s);
    expect(fluidWorkspaceRule).toMatch(/(?:^|[;{])\s*width:\s*100%\s*;/s);
    expect(fluidWorkspaceRule).toMatch(
      /grid-template-columns:\s*minmax\(0,\s*1fr\)\s*;/s,
    );
  });

  it('reflows on actual 1080px axis and 808px toolbar capacity boundaries', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const repositoryPageRule = cssRule(css, '.repository-page');
    const primaryRule = cssRule(css, '.repository-primary');
    const htmlRule = cssRule(css, 'html');
    const bodyRule = cssRule(css, 'body');
    const axisContainer = cssBlock(
      css,
      `@container repository-page (inline-size < ${CONTENT_AXIS_WIDTH_PX}px)`,
    );
    const toolbarContainer = cssBlock(
      css,
      `@container repository-primary (inline-size < ${DESKTOP_PRIMARY_WIDTH_PX}px)`,
    );

    const desktopShellFitWidth = CONTENT_AXIS_WIDTH_PX
      + (2 * DESKTOP_SHELL_GUTTER_WIDTH_PX);
    const desktopToolbarFitWidth = DESKTOP_PRIMARY_WIDTH_PX
      + (2 * DESKTOP_SHELL_GUTTER_WIDTH_PX);
    expect(desktopShellFitWidth).toBe(1128);
    expect(desktopToolbarFitWidth).toBe(856);

    expect(repositoryPageRule).toMatch(
      /(?:^|[;{])\s*container:\s*repository-page\s*\/\s*inline-size\s*;/s,
    );
    expect(primaryRule).toMatch(
      /(?:^|[;{])\s*container:\s*repository-primary\s*\/\s*inline-size\s*;/s,
    );

    const fluidWorkspaceRule = cssRule(axisContainer, '.workspace-grid');
    expect(fluidWorkspaceRule).toMatch(/(?:^|[;{])\s*width:\s*100%\s*;/s);
    expect(fluidWorkspaceRule).toMatch(
      /grid-template-columns:\s*minmax\(0,\s*1fr\)\s*;/s,
    );

    const narrowToolbarRule = cssRule(toolbarContainer, '.repository-toolbar');
    const overflowLabelRule = cssRule(toolbarContainer, '.planned-overflow-label');
    const scrollRule = cssRule(toolbarContainer, '.planned-toolbar-scroll');
    const layoutRule = cssRule(toolbarContainer, '.planned-toolbar-layout');
    expect(narrowToolbarRule).toMatch(
      /grid-template-columns:\s*minmax\(0,\s*1fr\)\s*;/s,
    );
    expect(overflowLabelRule).toMatch(/(?:^|[;{])\s*display:\s*flex\s*;/s);
    expect(scrollRule).toMatch(/(?:^|[;{])\s*max-width:\s*100%\s*;/s);
    expect(scrollRule).toMatch(/(?:^|[;{])\s*overflow-x:\s*auto\s*;/s);
    expect(scrollRule).toMatch(/(?:^|[;{])\s*overflow-y:\s*hidden\s*;/s);
    expect(layoutRule).toMatch(/(?:^|[;{])\s*width:\s*max-content\s*;/s);

    for (const responsiveRule of [axisContainer, toolbarContainer]) {
      expect(responsiveRule).not.toMatch(/(?:^|[;{])\s*transform\s*:/s);
      expect(responsiveRule).not.toMatch(/margin(?:-inline|-left|-right)?\s*:\s*-/s);
    }
    expect(htmlRule).not.toMatch(/overflow-x:\s*hidden/s);
    expect(bodyRule).not.toMatch(/overflow-x:\s*hidden/s);
  });

  it('preserves every declared 16px toolbar chevron under the exposed flex constraint', async () => {
    const { region } = render();
    const toolbar = byClass(region, 'repository-toolbar')[0];
    const chevrons = allElements(toolbar).filter((node) => (
      node.getAttribute('data-icon-id') === 'forge-chevron'
    ));
    expect(chevrons).toHaveLength(3);
    expect(chevrons.map((chevron) => (
      ancestorWithClass(chevron, 'planned-control')?.getAttribute('data-widget-id')
    ))).toEqual([
      'planned-branch-selector',
      'planned-add-file',
      'code-clone',
    ]);

    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const chevronRule = cssRule(css, '.control-chevron');
    const splitBoundaryRule = cssRule(css, '.split-boundary');
    expect(chevronRule).not.toBe('');
    expect(splitBoundaryRule).toMatch(/(?:^|[;{])\s*flex:\s*0\s+0\s+auto\s*;/s);
    expect(splitBoundaryRule).toMatch(/(?:^|[;{])\s*overflow:\s*visible\s*;/s);

    expect(matchesRegisteredBox(
      { width: EXPOSED_SHRUNK_CHEVRON_WIDTH_PX, height: 16 },
      16,
      16,
    )).toBe(false);
    for (const chevron of chevrons) {
      const declaredWidth = Number(chevron.getAttribute('width'));
      const declaredHeight = Number(chevron.getAttribute('height'));
      expect(hasClass(chevron, 'control-chevron')).toBe(true);
      expect(declaredWidth).toBe(16);
      expect(declaredHeight).toBe(16);
      expect(matchesRegisteredBox(
        resolveProtectedFlexBox(chevronRule, EXPOSED_SHRUNK_CHEVRON_WIDTH_PX),
        declaredWidth,
        declaredHeight,
      )).toBe(true);
    }
  });

  it('suppresses retained repository facts when current envelopes are incomplete or unavailable', () => {
    const state = createState();
    state.rootTree = {
      status: 'incomplete',
      representation: state.rootTree.representation,
      reason: 'incomplete',
    };
    state.commits = {
      status: 'incomplete',
      representation: state.commits.representation,
      reason: 'incomplete',
    };
    state.pullRequests = {
      representation: state.pullRequests.representation,
      offline: true,
      loading: false,
    };
    state.projectDescription = { ...state.projectDescription, loading: true };

    const { region } = render(state);
    expect(widget(region, 'code-navigation').textContent).not.toMatch(/\b3\b/);
    expect(widget(region, 'commits-navigation').textContent).not.toMatch(/\b2\b/);
    expect(widget(region, 'pull-requests-navigation').textContent).not.toMatch(/\b1\b/);
    expect(widget(region, 'file-workbench').textContent).not.toContain('pom.xml');
    expect(widget(region, 'about-summary').textContent)
      .not.toContain('Magrathea Git is a local-first Git forge.');
    expect(descendants(widget(region, 'about-summary')).some((node) => node.tagName === 'A')).toBe(false);
    expect(widget(region, 'project-document').textContent).not.toContain('Second paragraph.');
    expect(widget(region, 'planned-branch-selector').textContent).toContain('Current ref');
    expect(region.textContent).not.toContain(COMMIT_ID);
  });

  it('identifies a heading-only source document without presenting an empty excerpt', () => {
    const state = createState();
    state.projectDescription.representation.content = btoa('# Heading only\n');
    const about = widget(render(state).region, 'about-summary');
    expect(byClass(about, 'about-copy')).toHaveLength(0);
    expect(about.textContent).toContain('Source document');
    const link = descendants(about).find((node) => node.tagName === 'A');
    expect(link.getAttribute('href')).toBe(`#/repositories/${REPOSITORY_ID}/blob/${COMMIT_ID}/project.md`);
    expect(link.getAttribute('aria-label')).toBe(`Open project.md at commit ${COMMIT_ID}`);
  });

  it('preserves canonical collection, commit, file, directory, PR, and tab navigation', () => {
    const { region, router } = render();
    const collection = widget(region, 'repository-collection-action');
    expect(collection.tagName).toBe('A');
    expect(collection.getAttribute('data-hal-href'))
      .toBe(`/api/groups/${GROUP_ID}/repositories`);
    collection.dispatch('click');
    expect(router.goGroup).toHaveBeenCalledTimes(1);

    expect(widget(region, 'refresh-repository-action')).toBeUndefined();
    expect(router.refreshCurrent).not.toHaveBeenCalled();

    const latest = widget(region, 'latest-commit');
    expect(latest.tagName).toBe('A');
    expect(latest.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/commits/${COMMIT_ID}`);
    latest.dispatch('click');
    expect(router.goCommit).toHaveBeenCalledWith(COMMIT_ID);

    const fileEntries = byClass(widget(region, 'file-workbench'), 'file-browser-entry');
    const project = fileEntries.find((entry) => entry.textContent === 'project.md');
    const directory = fileEntries.find((entry) => entry.textContent === 'src');
    expect(project.tagName).toBe('A');
    expect(project.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/blob/${COMMIT_ID}/project.md`);
    project.dispatch('click');
    expect(router.openFile).toHaveBeenCalledWith('project.md',
      `https://forge.test/api/repositories/${REPOSITORY_ID}/file?commitId=${COMMIT_ID}&path=project.md`);
    expect(directory.tagName).toBe('A');
    expect(directory.getAttribute('href')).toBe(`#/repositories/${REPOSITORY_ID}/tree/${COMMIT_ID}/src`);
    directory.dispatch('click');
    expect(router.openDirectory).toHaveBeenCalledWith('src');

    const commits = widget(region, 'commits-navigation');
    expect(commits.getAttribute('href')).toBe(`#/repositories/${REPOSITORY_ID}/commits`);
    commits.dispatch('click');
    expect(router.goCommits).toHaveBeenCalledTimes(1);

    const pullRequests = widget(region, 'pull-requests-navigation');
    expect(pullRequests.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/pull-requests`);
    pullRequests.dispatch('click');
    expect(router.goPullRequests).toHaveBeenCalledTimes(1);

    const pullState = createState('pull-requests');
    const { region: pullRegion, router: pullRouter } = render(pullState);
    const pullLink = byClass(pullRegion, 'pull-request-entry')[0];
    expect(pullLink.getAttribute('href'))
      .toBe(`#/repositories/${REPOSITORY_ID}/pull-requests/42`);
    pullLink.dispatch('click');
    expect(pullRouter.openPullRequest).toHaveBeenCalledWith('42');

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
    expect(byClass(blobRegion, 'file-blob')[0].textContent).toBe('<project></project>');
  });

  it('uses only registered decorative icons and keeps every icon visibly labelled', () => {
    const { region } = render();
    const images = allElements(region).filter((node) => (
      node.tagName === 'IMG' && node.hasAttribute('data-icon-id')
    ));
    const ids = [...new Set(images.map((image) => image.getAttribute('data-icon-id')))];
    expect(ids).toEqual([
      'semantic-repository',
      'forge-collection',
      'forge-branch-ref',
      'forge-code',
      'forge-commit',
      'forge-pull-request',
      'forge-chevron',
      'forge-file',
      'forge-directory',
      'semantic-codebase',
      'forge-release',
      'forge-package-artifact',
      'semantic-users',
    ]);
    for (const image of images) {
      expect(image.getAttribute('src')).toMatch(/^\/app\/assets\/forge-icons-v3\//);
      expect(image.getAttribute('alt')).toBe('');
      expect(image.getAttribute('aria-hidden')).toBe('true');
      let labelled = image.parentElement;
      while (labelled != null
        && labelled.tagName !== 'A'
        && labelled.tagName !== 'BUTTON'
        && !labelled.hasAttribute('data-widget-id')) {
        labelled = labelled.parentElement;
      }
      expect(labelled?.textContent.trim().length).toBeGreaterThan(0);
    }
  });
});
