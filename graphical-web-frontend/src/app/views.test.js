import { describe, it, expect, vi, beforeEach } from 'vitest';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';

function stubDom() {
  const created = [];
  global.document = {
    createElement: (tag) => {
      const attributes = new Map();
      const el = {
        tag,
        tagName: String(tag).toUpperCase(),
        textContent: '',
        className: '',
        dataset: {},
        children: [],
        append(child) {
          if (typeof child === 'object') {
            this.children.push(child);
          } else if (typeof child === 'string') {
            this.textContent += child;
          }
        },
        setAttribute(name, value) {
          attributes.set(String(name), String(value));
        },
        getAttribute(name) {
          return attributes.get(String(name)) ?? null;
        },
        hasAttribute(name) {
          return attributes.has(String(name));
        },
        addEventListener() {},
      };
      created.push(el);
      return el;
    },
  };
  return created;
}

function stubRegion() {
  return { append: vi.fn() };
}

describe('view renderers (REQ-WEB-020)', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('groups view renders the live root listing without throwing', () => {
    stubDom();
    const region = stubRegion();
    const state = {
      representation: {
        groups: [{ slug: 'engineering', route: 'engineering' }],
        _links: { self: { href: '/api/groups' } },
      },
      offline: false,
    };
    expect(() => renderGroupsView({ state, region })).not.toThrow();
    expect(region.append).toHaveBeenCalled();
  });

  it('groups view renders children when state has a group detail', () => {
    stubDom();
    const region = stubRegion();
    const state = {
      representation: {
        slug: 'engineering',
        children: [{ slug: 'platform', route: 'engineering/platform' }],
      },
      repositories: { repositories: [{ name: 'magrathea-core' }] },
      offline: false,
    };
    expect(() => renderGroupsView({ state, region })).not.toThrow();
    expect(region.append).toHaveBeenCalled();
  });

  it('repositories view renders the live repositories listing without throwing', () => {
    stubDom();
    const region = stubRegion();
    const state = {
      representation: { slug: 'engineering' },
      repositories: { repositories: [{ name: 'magrathea-core', canonicalPath: 'engineering/magrathea-core' }] },
      offline: false,
    };
    expect(() => renderRepositoriesView({ state, region })).not.toThrow();
    expect(region.append).toHaveBeenCalled();
  });

  it('repositories view renders the live open-PR listing and a PR detail (REQ-WEB-002)', () => {
    stubDom();
    const region = stubRegion();
    const state = {
      representation: {
        repositoryId: '11111111-2222-3333-4444-555555555555',
        name: 'road-runner',
        canonicalPath: 'engineering/platform/road-runner',
        _links: { self: { href: '/api/repositories/11111111-2222-3333-4444-555555555555' } },
      },
      offline: false,
      loading: false,
      section: 'pull-requests',
      code: {
        tree: '/api/repositories/11111111-2222-3333-4444-555555555555/tree',
        commits: null,
        pullRequests: '/api/repositories/11111111-2222-3333-4444-555555555555/pull-requests',
      },
      pullRequests: {
        representation: {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          canonicalPath: 'engineering/platform/road-runner',
          pullRequests: ['42'],
        },
        offline: false,
        loading: false,
      },
      pullRequestDetail: {
        representation: {
          repositoryId: '11111111-2222-3333-4444-555555555555',
          canonicalPath: 'engineering/platform/road-runner',
          pullRequestId: '42',
          title: 'Add roadmap',
          status: 'OPEN',
          sourceRef: 'feature/roadmap',
          targetRef: 'main',
        },
        offline: false,
        loading: false,
      },
    };
    expect(() => renderRepositoriesView({ state, region })).not.toThrow();
    expect(region.append).toHaveBeenCalled();
  });

  // REQ-WEB020-DRIFT-001: kind/VANILLA-driven UI behavior was removed. The
  // repository view must NOT infer a VANILLA repository kind from the
  // representation.name fallback and must NOT render a repository-kind guard
  // note. Governance/policy/pull-request affordances appear only when the
  // current HAL representation advertises the corresponding relation.
  it('repositories view does not infer VANILLA kind from representation.name (drift fix)', () => {
    const created = stubDom();
    const region = stubRegion();
    const state = {
      representation: {
        name: 'repo-vanilla-1',
        _links: {
          self: { href: '/r/repo-vanilla-1' },
        },
      },
      offline: false,
    };
    renderRepositoriesView({ state, region });

    function collect(nodes, acc = []) {
      for (const node of nodes) {
        if (typeof node?.className === 'string') {
          acc.push(node);
        }
        if (Array.isArray(node?.children)) {
          collect(node.children, acc);
        }
      }
      return acc;
    }

    const guardNotes = collect(created).filter((node) => node.className === 'guard-note');
    expect(guardNotes).toHaveLength(0);
  });
});
