import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderBreadcrumbs } from './breadcrumbs.js';

// Presentation harness: a minimal DOM node that records children, attributes,
// and click listeners so we can assert real activation wiring (AC-LINK-1).
class TestElement {
  constructor(tagName) {
    this.tagName = String(tagName).toUpperCase();
    this.children = [];
    this.parentElement = null;
    this.dataset = {};
    this.attributes = new Map();
    this.listeners = new Map();
    this.className = '';
    this._text = '';
    this._innerHTML = '';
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

function crumbLinks(root) {
  return allElements(root).filter((node) => (
    node.tagName === 'A' && /(^|\s)crumb(\s|$)/.test(node.className)
  ));
}

function crumbSpans(root) {
  return allElements(root).filter((node) => (
    node.tagName === 'SPAN' && /(^|\s)crumb(\s|$)/.test(node.className)
  ));
}

describe('breadcrumbs presentation (AC-LINK-1)', () => {
  beforeEach(() => installTestDocument());

  it('routes the Groups crumb to the root collection instead of synthesizing a group repository URL', () => {
    const region = new TestElement('nav');
    const router = { goHome: vi.fn(), goGroup: vi.fn() };
    renderBreadcrumbs(region, [
      {
        title: 'Groups',
        kind: 'groups',
        href: '#/groups',
        resourceHref: '/api/groups',
      },
      {
        title: 'engineering',
        kind: 'group',
        href: '#/groups/11111111-2222-3333-4444-555555555555',
        resourceHref: '/api/groups/11111111-2222-3333-4444-555555555555',
      },
    ], router);

    const root = crumbLinks(region)[0];
    expect(root.getAttribute('href')).toBe('#/groups');
    expect(root.getAttribute('data-hal-href')).toBe('/api/groups');
    root.listeners.get('click')[0]({ button: 0, preventDefault() {} });
    expect(router.goHome).toHaveBeenCalledTimes(1);
    expect(router.goGroup).not.toHaveBeenCalled();
  });

  it('a group crumb with a resolvable kind reaches the router goGroup action (preventDefault + primary activation)', () => {
    const region = new TestElement('nav');
    const invoked = [];
    const router = {
      goGroup(...args) { invoked.push(['goGroup', ...args]); },
      goRepository(...args) { invoked.push(['goRepository', ...args]); },
    };
    const trail = [
      {
        title: 'engineering',
        href: '#/groups/11111111-2222-3333-4444-555555555555',
        resourceHref: '/api/groups/11111111-2222-3333-4444-555555555555',
        kind: 'group',
      },
      {
        title: 'engineering/platform',
        href: '#/groups/22222222-2222-3333-4444-555555555555',
        resourceHref: '/api/groups/22222222-2222-3333-4444-555555555555',
        kind: 'group',
      },
    ];

    renderBreadcrumbs(region, trail, router);

    const links = crumbLinks(region);
    // Only the non-current group crumb is a working link; the last crumb is the
    // current page and must never be a link.
    expect(links).toHaveLength(1);
    const link = links[0];
    expect(link.getAttribute('href')).toBe('#/groups/11111111-2222-3333-4444-555555555555');
    expect(link.getAttribute('data-hal-href'))
      .toBe('/api/groups/11111111-2222-3333-4444-555555555555');
    expect(link.listeners.get('click') ?? []).toHaveLength(1);

    const handler = link.listeners.get('click')[0];
    handler({ button: 0, preventDefault() {} });

    expect(invoked).toHaveLength(1);
    expect(invoked[0][0]).toBe('goGroup');
    // goGroup(groupHref, title, destinationTrail): the clicked crumb becomes the
    // new current (trail up to and including it).
    expect(invoked[0][1]).toBe('/api/groups/11111111-2222-3333-4444-555555555555');
    expect(invoked[0][2]).toBe('engineering');
    expect(invoked[0][3].map((c) => c.title)).toEqual(['engineering']);
  });

  it('a repository crumb with a resolvable kind reaches the router goRepository action', () => {
    const region = new TestElement('nav');
    const invoked = [];
    const router = {
      goGroup(...args) { invoked.push(['goGroup', ...args]); },
      goRepository(...args) { invoked.push(['goRepository', ...args]); },
    };
    const repository = {
      repositoryId: '33333333-4444-5555-6666-777777777777',
      name: 'road-runner',
      canonicalPath: 'engineering/road-runner',
      _links: { self: { href: '/api/repositories/33333333-4444-5555-6666-777777777777' } },
    };
    const trail = [
      {
        title: 'engineering',
        href: '#/groups/11111111-2222-3333-4444-555555555555',
        resourceHref: '/api/groups/11111111-2222-3333-4444-555555555555',
        kind: 'group',
      },
      {
        title: 'engineering/road-runner',
        href: '#/repositories/33333333-4444-5555-6666-777777777777/code',
        resourceHref: '/api/repositories/33333333-4444-5555-6666-777777777777',
        kind: 'repository',
        representation: repository,
      },
      { title: 'current-page' },
    ];

    renderBreadcrumbs(region, trail, router);

    const links = crumbLinks(region);
    // Non-current crumbs: engineering (group) + road-runner (repository); the
    // last crumb is the current page and must never be a link.
    expect(links).toHaveLength(2);
    const repoLink = links.find((node) => node.textContent === 'engineering/road-runner');
    expect(repoLink).toBeTruthy();
    const handler = repoLink.listeners.get('click')[0];
    handler({ button: 0, preventDefault() {} });

    expect(invoked).toHaveLength(1);
    expect(invoked[0][0]).toBe('goRepository');
    expect(invoked[0][1]).toBe(repository);
    expect(invoked[0][2]).toBe('engineering/road-runner');
    // The clicked repository crumb becomes the new current (trail up to it).
    expect(invoked[0][3].map((c) => c.title))
      .toEqual(['engineering', 'engineering/road-runner']);
  });

  it('a crumb without activation renders a truthful inert span, never a link-styled dead click', () => {
    const region = new TestElement('nav');
    const invoked = [];
    const router = {
      goGroup(...args) { invoked.push(['goGroup', ...args]); },
      goRepository(...args) { invoked.push(['goRepository', ...args]); },
    };
    // This crumb has an href but NO resolvable kind -> no router action exists,
    // so it must render as an inert span instead of a dead link (AC-LINK-1).
    const trail = [
      { title: 'engineering', href: '/api/groups/11111111-2222-3333-4444-555555555555' },
      { title: 'current-page' },
    ];

    renderBreadcrumbs(region, trail, router);

    expect(crumbLinks(region), 'no crumb may be a link-styled dead click').toHaveLength(0);
    const inert = crumbSpans(region).filter((node) => /crumb--inert/.test(node.className));
    expect(inert, 'the non-current crumb without activation must render inert').toHaveLength(1);
    expect(inert[0].textContent).toBe('engineering');
    // The current page remains an aria-current span, never a link.
    const current = crumbSpans(region).filter((node) => /crumb--current/.test(node.className));
    expect(current).toHaveLength(1);
    expect(current[0].hasAttribute('aria-current')).toBe(true);
    expect(invoked, 'no router action may run without a click').toHaveLength(0);
  });

  it('an inert crumb never dispatches even when a primary click is attempted', () => {
    const region = new TestElement('nav');
    const invoked = [];
    const router = {
      goGroup(...args) { invoked.push(['goGroup', ...args]); },
      goRepository(...args) { invoked.push(['goRepository', ...args]); },
    };
    const trail = [
      { title: 'engineering', href: '/api/groups/11111111-2222-3333-4444-555555555555' },
      { title: 'current-page' },
    ];

    renderBreadcrumbs(region, trail, router);

    const inert = crumbSpans(region).filter((node) => /crumb--inert/.test(node.className));
    const handlers = inert[0].listeners.get('click') ?? [];
    expect(handlers, 'an inert crumb must carry no click listener').toHaveLength(0);
    expect(invoked).toHaveLength(0);
  });
});
