import { describe, it, expect, beforeEach } from 'vitest';
import { readFile } from 'node:fs/promises';
import { renderRepositoriesView } from './views/repositories.js';

// V8 repository VISUAL/IA contract (REQ-WEB-003).
//
// This suite certifies compact morphology, content-first source order, local
// identity, inert planned disclosures, and responsive overflow behavior. It
// complements rather than replaces the semantic presentation contract.

const CONTENT_AXIS_WIDTH_PX = 1080;
const DESKTOP_PRIMARY_WIDTH_PX = 808;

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

  setAttribute(name, value) {
    const normalizedName = String(name).toLowerCase();
    const normalizedValue = String(value);
    this.attributes.set(normalizedName, normalizedValue);
    if (normalizedName === 'class') {
      this.className = normalizedValue;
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

function relativeLuminance(hexColor) {
  const channels = [1, 3, 5]
    .map((offset) => Number.parseInt(hexColor.slice(offset, offset + 2), 16) / 255)
    .map((channel) => (
      channel <= 0.04045
        ? channel / 12.92
        : ((channel + 0.055) / 1.055) ** 2.4
    ));
  return (0.2126 * channels[0]) + (0.7152 * channels[1]) + (0.0722 * channels[2]);
}

function contrastRatio(foreground, background) {
  const luminances = [relativeLuminance(foreground), relativeLuminance(background)]
    .sort((left, right) => right - left);
  return (luminances[0] + 0.05) / (luminances[1] + 0.05);
}

function cssHexToken(css, tokenName) {
  return css.match(new RegExp(`--${tokenName}:\\s*(#[0-9a-f]{6});`, 'i'))?.[1].toLowerCase();
}

function markupAttribute(tag, name) {
  return tag.match(new RegExp(`\\b${name}="([^"]*)"`, 'i'))?.[1] ?? null;
}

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

function repositoryTabChromeState() {
  return {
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
  };
}

describe('V8 repository visual/IA chrome (REQ-WEB-003)', () => {
  beforeEach(() => installTestDocument());

  it('keeps the slim global bar to the approved Magrathea brand and Catalog destination', async () => {
    const html = await readFile(new URL('../../index.html', import.meta.url), 'utf8');
    const header = html.match(/<header\b[^>]*>[\s\S]*?<\/header>/i)?.[0] ?? '';
    const nav = header.match(/<nav\b[^>]*>[\s\S]*?<\/nav>/i)?.[0] ?? '';
    const primaryItems = [...nav.matchAll(/<a\b[^>]*class="[^"]*global-navigation-link[^"]*"[^>]*>/g)]
      .map((match) => match[0]);

    expect.soft(header).toMatch(/\bMagrathea\b/);
    expect.soft(nav).toMatch(/\bCatalog\b/);
    expect.soft(primaryItems).toHaveLength(1);
    expect.soft(primaryItems[0]).toMatch(/\baria-current="page"/);
    expect.soft(header).not.toMatch(/\b(?:Explore|HAL catalog)\b/i);
    expect.soft(header).not.toMatch(/<input\b/i);
  });

  it('groups repository sections in a semantic tab nav landmark with an accessible name', () => {
    const region = renderRepository(repositoryTabChromeState());

    const tabNav = allElements(region).filter((node) => (
      node.tagName === 'NAV'
      && normalizedText(node).includes('Code')
      && normalizedText(node).includes('Commits')
    ));
    expect.soft(tabNav, 'repository sections must be grouped in a semantic nav landmark')
      .toHaveLength(1);

    const ariaLabel = tabNav[0]?.getAttribute?.('aria-label');
    expect.soft(ariaLabel, 'the repository tab nav needs an accessible name').toBeTruthy();
    const tabControls = [...allElements(region)].filter((node) => (
      ['A', 'SPAN'].includes(node.tagName)
      && /repository-tab/.test(node.className)
      && node.hasAttribute('data-widget-id')
    ));
    expect.soft(
      tabControls.length,
      'the tab nav must still render the Code/Commits/Pull requests semantics',
    ).toBe(3);
    expect.soft(tabControls[0].tagName, 'the selected Code tab is non-interactive')
      .toBe('SPAN');
    expect.soft(tabControls.slice(1).every((node) => node.tagName === 'A'))
      .toBe(true);
  });

  it('defines the compact V8 grid and removes obsolete V3 cards, pulse, and runway rules', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const requiredRules = [
      '.repository-identity',
      '.section-tabs',
      '.workspace-grid',
      '.repository-primary',
      '.repository-toolbar',
      '.planned-toolbar-scroll',
      '.control-shape',
      '.code-browser',
      '.commit-row',
      '.file-row',
      '.file-browser-entry',
      '.project-document',
      '.repository-sidebar',
      '.planned-summary',
      '.file-blob',
      '.commit-list',
      '.commit-item',
    ];
    const missing = requiredRules.filter((rule) => !css.includes(rule));

    expect(missing, 'production V8 repository presentation rules must exist in style.css')
      .toEqual([]);
    expect(css).toMatch(/--content-axis-width:\s*1080px;/s);
    expect(css).toMatch(
      /\.workspace-grid\s*\{[^}]*width:\s*var\(--content-axis-width\);[^}]*max-width:\s*100%;[^}]*margin-inline:\s*auto;[^}]*grid-template-columns:\s*808px\s+244px;[^}]*gap:\s*28px;/s,
    );
    for (const obsolete of [
      '.snapshot-identity',
      '.workspace-layout',
      '.workbench-toolbar',
      '.rail-widget',
      '.pulse-metrics',
      '.planned-item',
    ]) {
      expect(css).not.toContain(obsolete);
    }
  });

  it('pins accessible V8 tokens, contrast, focus, and forced-color support', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const focusOnLight = cssHexToken(css, 'focus-on-light');
    const focusOnDark = cssHexToken(css, 'focus-on-dark');
    const lightSurface = cssHexToken(css, 'surface-accent');
    const darkSurface = cssHexToken(css, 'night');
    const darkRaised = cssHexToken(css, 'night-raised');
    const darkInk = cssHexToken(css, 'night-ink');
    const darkMuted = cssHexToken(css, 'night-muted');

    expect(css).toMatch(/--canvas:\s*#eef3ef;/i);
    expect(css).toMatch(/--accent:\s*#0c776e;/i);
    expect(css).toMatch(/--night:\s*#08282d;/i);
    expect(css).toMatch(/--accent-strong:\s*#075f59;/i);
    expect(css).toMatch(/--surface-accent:\s*#e2f1ec;/i);
    expect(focusOnLight).toBe('#075f59');
    expect(focusOnDark).toBe('#ffbd4a');
    expect(darkInk).toBe('#f2faf7');
    expect(darkMuted).toBe('#d5e7e3');
    expect(css).toMatch(/\.global-navigation-link\s*\{[^}]*color:\s*var\(--night-ink\);/s);
    expect(css).not.toContain('color: #e6f2ef');
    expect(contrastRatio(darkInk, darkSurface)).toBeGreaterThanOrEqual(7);
    expect(contrastRatio(darkMuted, darkSurface)).toBeGreaterThanOrEqual(7);
    expect(contrastRatio(darkMuted, darkRaised)).toBeGreaterThanOrEqual(7);
    expect(contrastRatio('#075f59', '#e2f1ec')).toBeGreaterThanOrEqual(6.46);
    expect(contrastRatio('#10282b', '#eef3ef')).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio('#334e50', '#ffffff')).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio('#5d7272', '#ffffff')).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio('#674915', '#f6f0e6')).toBeGreaterThanOrEqual(4.5);
    expect(
      contrastRatio(focusOnLight, lightSurface),
      'dark teal focus against the strongest light tint needs a safety margin above 3:1',
    ).toBeGreaterThanOrEqual(4.5);
    expect(
      contrastRatio(focusOnDark, darkSurface),
      'light focus against the global bar needs a safety margin above 3:1',
    ).toBeGreaterThanOrEqual(4.5);
    expect(css).toMatch(
      /:where\(a, button, input, select, textarea, summary, \[tabindex\]\):focus-visible\s*\{[^}]*outline:\s*3px\s+solid\s+var\(--focus-on-light\);[^}]*outline-offset:\s*3px;/s,
    );
    expect(css).toMatch(
      /\.global-bar\s+:where\(a, button, input, select, textarea, summary, \[tabindex\]\):focus-visible\s*\{[^}]*outline-color:\s*var\(--focus-on-dark\);/s,
    );
    expect(css).not.toMatch(/outline\s*:\s*(?:none|0(?:\s|;|$))/i);
    const forcedColors = css.slice(css.indexOf('@media (forced-colors: active)'));
    expect(forcedColors).toMatch(/:focus-visible[^{}]*\{[^}]*outline:\s*3px\s+solid\s+Highlight;/s);
  });

  it('pins the exact V8 control, commit-row, file-row, and Code silhouette morphology', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const control = css.match(/\.control-shape\s*\{[^}]*\}/s)?.[0] ?? '';
    const code = css.match(/\.planned-control--code\s*\{[^}]*\}/s)?.[0] ?? '';
    const primary = css.match(/\.control-shape--primary\s*\{[^}]*\}/s)?.[0] ?? '';
    const commit = css.match(/\.commit-row\s*\{[^}]*\}/s)?.[0] ?? '';
    const file = css.match(/\.file-row\s*\{[^}]*\}/s)?.[0] ?? '';

    expect(control).toMatch(/height:\s*31px;/);
    expect(control).toMatch(/border:\s*1px\s+solid/);
    expect(control).toMatch(/border-radius:\s*6px;/);
    expect(code).toMatch(/width:\s*97px;/);
    expect(primary).toMatch(/color:\s*#ffffff;/);
    expect(primary).toMatch(/background:\s*#0c776e;/);
    expect(commit).toMatch(/height:\s*47px;/);
    expect(file).toMatch(/height:\s*37px;/);
  });

  it('exposes the local icon provenance manifest as honest document metadata', async () => {
    const html = await readFile(new URL('../../index.html', import.meta.url), 'utf8');
    const provenanceLink = [...html.matchAll(/<link\b[^>]*>/gi)]
      .map((match) => match[0])
      .find((tag) => /\bdata-icon-provenance\b/i.test(tag));

    expect(provenanceLink, 'the served document must identify its production icon provenance')
      .toBeTruthy();
    expect(markupAttribute(provenanceLink, 'href'))
      .toBe('/assets/forge-icons-v3/icon-provenance.json');
    expect(markupAttribute(provenanceLink, 'rel')).toBe('describedby');
    expect(markupAttribute(provenanceLink, 'type')).toBe('application/json');
    expect(provenanceLink).not.toMatch(/\brel="(?:license|manifest)"/i);
    expect(markupAttribute(provenanceLink, 'href')).not.toMatch(/^(?:https?:)?\/\//i);
  });

  it('provides capacity-driven reflow, one labelled toolbar overflow, and 44px mobile targets', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const mobile = css.slice(css.indexOf('@media (max-width: 48rem)'));

    expect(css).toMatch(new RegExp(
      `@container repository-page \\(inline-size < ${CONTENT_AXIS_WIDTH_PX}px\\)`
      + '[\\s\\S]*?\\.workspace-grid\\s*\\{[^}]*width:\\s*100%;'
      + '[^}]*grid-template-columns:\\s*minmax\\(0,\\s*1fr\\)',
    ));
    expect(css).toMatch(new RegExp(
      `@container repository-primary \\(inline-size < ${DESKTOP_PRIMARY_WIDTH_PX}px\\)`
      + '[\\s\\S]*?\\.planned-toolbar-scroll\\s*\\{'
      + '[^}]*overflow-x:\\s*auto;[^}]*overflow-y:\\s*hidden;',
    ));
    expect(css).toMatch(new RegExp(
      `@container repository-primary \\(inline-size < ${DESKTOP_PRIMARY_WIDTH_PX}px\\)`
      + '[\\s\\S]*?\\.planned-overflow-label\\s*\\{[^}]*display:\\s*flex;',
    ));
    expect(mobile).toMatch(/\.repository-tab[^{}]*\{[^}]*min-height:\s*44px/s);
    expect(mobile).toMatch(/\.file-browser-entry[^{}]*\{[^}]*min-height:\s*44px/s);
  });

  it('uses only approved local shell icons and no external or vendor resources', async () => {
    const [html, css] = await Promise.all([
      readFile(new URL('../../index.html', import.meta.url), 'utf8'),
      readFile(new URL('../../style.css', import.meta.url), 'utf8'),
    ]);
    const imageSources = [...html.matchAll(/<img\b[^>]*\bsrc="([^"]+)"/gi)]
      .map((match) => match[1]);
    const resourceReferences = [...html.matchAll(/\b(?:href|src)="([^"]+)"/gi)]
      .map((match) => match[1]);

    expect(imageSources).toHaveLength(2);
    expect(imageSources.every((source) => (
      source.startsWith('/app/assets/forge-icons-v3/icons/custom/')
    ))).toBe(true);
    expect(resourceReferences.some((reference) => /^(?:https?:)?\/\//i.test(reference)))
      .toBe(false);
    expect(css).not.toMatch(/url\(\s*['"]?(?:https?:)?\/\//i);
    expect(`${html}\n${css}`).not.toMatch(/\b(?:github|gitlab|octocat|tanuki)\b/i);
  });

  it('keeps closed creation controls out of layout after shell simplification', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    expect(css).toMatch(
      /\.contextual-actions:not\(\[open\]\) > :not\(summary\)\s*\{\s*display:\s*none;/,
    );
  });
});
