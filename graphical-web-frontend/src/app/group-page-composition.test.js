import { beforeEach, describe, expect, it, vi } from 'vitest';
import { renderGroupsView } from './views/groups.js';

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
  return node.className.split(/\s+/).includes(className);
}

function byClass(root, className) {
  return allElements(root).filter((node) => hasClass(node, className));
}

describe('repository-first group composition (BL-REQWEB-FORGE-UX-STRUCTURE-v1)', () => {
  beforeEach(() => {
    globalThis.document = { createElement: (tagName) => new TestElement(tagName) };
  });

  it('keeps hierarchy and repository listings before collapsed secondary create actions', () => {
    const calls = [];
    const state = {
      kind: 'groups',
      title: 'engineering/platform',
      representation: {
        slug: 'platform',
        route: 'engineering/platform',
        children: [{
          slug: 'runtime',
          route: 'engineering/platform/runtime',
          _links: { self: { href: '/api/groups/runtime' } },
        }],
        _links: { self: { href: '/api/groups/platform' } },
      },
      repositories: {
        repositories: [{
          name: 'road-runner',
          canonicalPath: 'engineering/platform/road-runner',
          _links: { self: { href: '/api/repositories/road-runner' } },
        }],
      },
      create: {
        subgroup: '/api/groups/platform/children',
        repository: '/api/groups/platform/repositories',
      },
      offline: false,
      loading: false,
    };
    const router = {
      goGroup: vi.fn(),
      goHome: vi.fn(),
      goRepository: vi.fn(),
      createSubgroup: (href, slug) => calls.push(['subgroup', href, slug]),
      createRepository: (href, name) => calls.push(['repository', href, name]),
    };
    const region = new TestElement('section');

    renderGroupsView({ state, region, router });

    const view = region.children[0];
    const heading = allElements(view).find((node) => node.tagName === 'H1');
    expect(heading.textContent).toBe('platform');
    expect(heading.getAttribute('aria-label')).toMatch(/platform.*engineering/i);
    expect(byClass(view, 'entity-title').map((node) => node.textContent))
      .toEqual(['runtime', 'road-runner']);
    expect(byClass(view, 'entity-card--group')[0].getAttribute('data-group-route'))
      .toBe('engineering/platform/runtime');
    expect(byClass(view, 'entity-card--repository')[0].getAttribute('data-repository-path'))
      .toBe('engineering/platform/road-runner');

    const listingGrid = byClass(view, 'live-content-grid')[0];
    const actions = byClass(view, 'catalog-section--create')[0];
    expect(view.children.indexOf(listingGrid)).toBeLessThan(view.children.indexOf(actions));
    const details = allElements(actions).find((node) => node.tagName === 'DETAILS');
    expect(details).toBeTruthy();
    expect(details.hasAttribute('open')).toBe(false);
    expect(details.getAttribute('data-contextual-action')).not.toBeNull();

    const forms = allElements(actions).filter((node) => node.tagName === 'FORM');
    expect(forms).toHaveLength(2);
    const buttons = forms.map((form) => allElements(form).find((node) => node.tagName === 'BUTTON'));
    expect(buttons.every((button) => hasClass(button, 'button--secondary'))).toBe(true);
    expect(buttons.every((button) => !hasClass(button, 'button--primary'))).toBe(true);

    const subgroupInput = allElements(forms[0]).find((node) => node.tagName === 'INPUT');
    subgroupInput.value = 'runtime';
    forms[0].dispatch('submit');
    const repositoryInput = allElements(forms[1]).find((node) => node.tagName === 'INPUT');
    repositoryInput.value = 'road-runner';
    forms[1].dispatch('submit');
    expect(calls).toEqual([
      ['subgroup', '/api/groups/platform', 'runtime'],
      ['repository', '/api/groups/platform/repositories', 'road-runner'],
    ]);
  });
});
