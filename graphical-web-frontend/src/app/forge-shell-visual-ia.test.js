import { describe, it, expect, beforeEach } from 'vitest';
import { readFile } from 'node:fs/promises';
import { renderRepositoriesView } from './views/repositories.js';

// GitHub-familiar VISUAL/IA contract (REQ-WEB-003).
//
// This suite certifies the presentation layer that the lower-level
// forge-shell-presentation contract deliberately does not: header information
// architecture, repository tab chrome, file-browser/tree styling, commit-list
// styling, and responsive mobile layout. It complements (never replaces) the
// semantic presentation contract.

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
    tree: {
      representation: {
        treePath: '',
        entries: [
          { path: 'src', kind: 'DIRECTORY', mode: '040755', objectId: 'abc111' },
          { path: 'pom.xml', kind: 'FILE', mode: '100644', objectId: 'abc222' },
        ],
      },
      offline: false,
      loading: false,
    },
  };
}

describe('GitHub-familiar visual/IA chrome (REQ-WEB-003)', () => {
  beforeEach(() => installTestDocument());

  it('exposes distinct Catalog and Explore primary-nav items with truthful planned state', async () => {
    const html = await readFile(new URL('../../index.html', import.meta.url), 'utf8');
    const nav = html.match(/<nav\b[^>]*>[\s\S]*?<\/nav>/i)?.[0] ?? '';
    const primaryItems = [...nav.matchAll(/<(?:(?:a|span))\b[^>]*class="[^"]*global-navigation-link[^"]*"[^>]*>/g)]
      .map((match) => match[0]);

    // The Catalog primary item is the current live surface.
    expect.soft(
      primaryItems.some((tag) => /<a\b/.test(tag) && /\baria-current="page"/.test(tag)),
      'Catalog must be a primary nav link marking the current page',
    ).toBe(true);

    // The header must expose a distinct Explore primary item in addition to Catalog.
    expect.soft(
      primaryItems.length >= 2,
      'the primary nav must expose at least two distinct items (Catalog + Explore)',
    ).toBe(true);

    // A truthful Explore item must be planned/inert: a non-link span with aria-disabled.
    expect.soft(
      /\bexplore\b/i.test(nav),
      'an Explore primary item copy must be present in the header nav',
    ).toBe(true);
    const plannedItems = primaryItems.filter((tag) => (
      /<span\b/.test(tag)
      && /\baria-disabled\s*=\s*"true"/.test(tag)
    ));
    expect.soft(
      plannedItems.length,
      'a truthful planned (non-link, aria-disabled) primary item must exist',
    ).toBeGreaterThan(0);
    expect.soft(
      primaryItems.some((tag) => /<a\b/.test(tag) && /\bdisabled\b/.test(tag)),
      'no planned primary item may be an enabled link',
    ).toBe(false);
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
    expect.soft(
      [...allElements(region)].filter((node) => node.tagName === 'A' && /repository-tab/.test(node.className)).length,
      'the tab nav must still render the advertised Code/Commits/Pull requests affordances',
    ).toBe(3);
  });

  it('styles the repository page with GitHub-familiar tab, file-browser, blob and commit chrome', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const requiredRules = [
      '.repository-tabs',
      '.repository-tab',
      '.repository-tab--active',
      '.repository-tab--inert',
      '.file-browser-list',
      '.file-browser-item',
      '.file-browser-entry',
      '.file-kind',
      '.file-blob',
      '.commit-list',
      '.commit-item',
      '.commit-object-id',
    ];
    const missing = requiredRules.filter((rule) => !css.includes(rule));
    expect(missing, 'GitHub-familiar repository chrome rules must exist in style.css')
      .toEqual([]);
  });

  it('keeps the repository tab chrome responsive on mobile without obscuring controls', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    const responsiveTabs = [...css.matchAll(/@media[\s\S]*?\.repository-tabs[\s\S]*?\}/g)].filter(
      (match) => /max-width/.test(match[0].slice(0, 40)),
    );
    expect.soft(
      responsiveTabs.length,
      'a max-width media query must style the repository tabs for mobile',
    ).toBeGreaterThan(0);
  });

  it('removes closed creation controls from layout and separates narrow brand and navigation rows', async () => {
    const css = await readFile(new URL('../../style.css', import.meta.url), 'utf8');
    expect(css).toMatch(
      /\.contextual-actions:not\(\[open\]\) > :not\(summary\)\s*\{\s*display:\s*none;/,
    );
    expect(css).toMatch(
      /grid-template-areas:\s*"brand search"\s*"navigation navigation";/,
    );
  });
});
