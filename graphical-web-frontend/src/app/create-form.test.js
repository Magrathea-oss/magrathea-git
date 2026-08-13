// create-form.test.js — REQ-WEB-020 create-form rendering and submission.
// A create form must be backed ONLY by an advertised create-* affordance from
// router state `create.*`; submission calls the router create action. No form
// is rendered without an advertised affordance (never a synthesized route).
import { beforeEach, describe, expect, it } from 'vitest';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';

class TestElement {
  constructor(tagName) {
    this.tagName = String(tagName).toLowerCase();
    this.children = [];
    this.listeners = new Map();
    this.attributes = new Map();
    this.className = '';
    this.value = '';
    this.disabled = false;
    this._text = '';
    this.parentElement = null;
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
    this.append(...children);
  }

  setAttribute(name, value) {
    this.attributes.set(name, String(value));
    if (name === 'class') {
      this.className = String(value);
    }
    if (name === 'disabled') {
      this.disabled = true;
    }
  }

  getAttribute(name) {
    return this.attributes.has(name) ? this.attributes.get(name) : null;
  }

  addEventListener(type, listener) {
    const listeners = this.listeners.get(type) ?? [];
    listeners.push(listener);
    this.listeners.set(type, listeners);
  }

  dispatch(type, payload = {}) {
    const event = { preventDefault() {}, ...payload };
    for (const listener of this.listeners.get(type) ?? []) {
      listener(event);
    }
  }
}

function installDom() {
  globalThis.document = {
    createElement: (tagName) => new TestElement(tagName),
  };
}

function allElements(root) {
  return [root, ...root.children.flatMap((child) => allElements(child))];
}

function forms(root) {
  return allElements(root).filter((element) => element.tagName === 'form');
}

function formFor(root, affordance) {
  return forms(root).find(
    (form) => form.getAttribute('data-create-affordance') === affordance,
  );
}

function inputByName(form, name) {
  return allElements(form).find(
    (element) => element.tagName === 'input' && element.getAttribute('name') === name,
  );
}

describe('create forms (REQ-WEB-020)', () => {
  beforeEach(() => installDom());

  it('renders a root-group create form only from an advertised create-root-group affordance and submits via the router', () => {
    const calls = [];
    const router = {
      createRootGroup: async (slug) => calls.push(['root', slug]),
      goGroup() {},
      goHome() {},
      goRepository() {},
    };
    const state = {
      kind: 'groups',
      title: 'Groups',
      offline: false,
      loading: false,
      representation: {
        groups: [],
        _links: { self: { href: '/api/groups' } },
      },
      create: { rootGroup: '/api/groups/create' },
    };
    const region = new TestElement('section');
    renderGroupsView({ state, region, router });

    const form = formFor(region, '/api/groups/create');
    expect(form).toBeTruthy();
    const slug = inputByName(form, 'slug');
    expect(slug).toBeTruthy();
    slug.value = 'billing';
    form.dispatch('submit');
    expect(calls).toEqual([['root', 'billing']]);
  });

  it('renders no root-group create form when no create-root-group affordance is advertised', () => {
    const region = new TestElement('section');
    const state = {
      kind: 'groups',
      title: 'Groups',
      offline: false,
      loading: false,
      representation: { groups: [], _links: {} },
      create: { rootGroup: null },
    };
    renderGroupsView({ state, region, router: {} });
    expect(forms(region)).toHaveLength(0);
  });

  it('renders subgroup and repository create forms from advertised affordances and submits via the router', () => {
    const calls = [];
    const router = {
      createSubgroup: async (href, slug) => calls.push(['sub', href, slug]),
      createRepository: async (href, name) => calls.push(['repo', href, name]),
      goGroup() {},
      goHome() {},
      goRepository() {},
    };
    const state = {
      kind: 'groups',
      title: 'engineering',
      offline: false,
      loading: false,
      representation: {
        slug: 'engineering',
        children: [],
        repositories: [],
        _links: { self: { href: '/api/groups/1' } },
      },
      repositories: { repositories: [] },
      create: {
        subgroup: '/api/groups/1/children',
        repository: '/api/groups/1/repositories',
      },
    };
    const region = new TestElement('section');
    renderGroupsView({ state, region, router });

    const subForm = formFor(region, '/api/groups/1/children');
    const repoForm = formFor(region, '/api/groups/1/repositories');
    expect(subForm).toBeTruthy();
    expect(repoForm).toBeTruthy();

    inputByName(subForm, 'slug').value = 'platform';
    subForm.dispatch('submit');
    inputByName(repoForm, 'name').value = 'road-runner';
    repoForm.dispatch('submit');

    // The repository create form passes the advertised repository-listing create-*
    // href (state.create.repository), not a group href, to the router so submission
    // follows the advertised create-repository link.
    expect(calls).toEqual([
      ['sub', '/api/groups/1', 'platform'],
      ['repo', '/api/groups/1/repositories', 'road-runner'],
    ]);
  });

  it('renders no create forms on a group without advertised create affordances', () => {
    const region = new TestElement('section');
    const state = {
      kind: 'groups',
      title: 'engineering',
      offline: false,
      loading: false,
      representation: {
        slug: 'engineering',
        children: [],
        repositories: [],
        _links: {},
      },
      repositories: { repositories: [] },
      create: { subgroup: null, repository: null },
    };
    renderGroupsView({ state, region, router: {} });
    expect(forms(region)).toHaveLength(0);
  });

  it('renders a create-repository form in the repository view only when an advertised affordance and group context are present', () => {
    const calls = [];
    const router = {
      createRepository: async (href, name) => calls.push(['repo', href, name]),
    };
    const state = {
      kind: 'repositories',
      title: 'road-runner',
      offline: false,
      loading: false,
      representation: {},
      groupHref: '/api/groups/1',
      create: { repository: '/api/groups/1/repositories' },
    };
    const region = new TestElement('section');
    renderRepositoriesView({ state, region, router });
    const form = formFor(region, '/api/groups/1/repositories');
    expect(form).toBeTruthy();
    inputByName(form, 'name').value = 'comet-store';
    form.dispatch('submit');
    // The repository view form passes the advertised repository-listing create-*
    // href (state.create.repository), not the derived group href, to the router.
    expect(calls).toEqual([['repo', '/api/groups/1/repositories', 'comet-store']]);

    const absentState = { ...state, create: { repository: null } };
    const absentRegion = new TestElement('section');
    renderRepositoriesView({ state: absentState, region: absentRegion, router });
    expect(forms(absentRegion)).toHaveLength(0);
  });
});
