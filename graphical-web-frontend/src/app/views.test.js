import { describe, it, expect, vi, beforeEach } from 'vitest';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';

function stubDom() {
  const created = [];
  global.document = {
    createElement: (tag) => {
      const el = {
        tag,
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
});
