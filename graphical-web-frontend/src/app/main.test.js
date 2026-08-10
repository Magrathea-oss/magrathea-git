import { describe, it, expect, vi, beforeEach } from 'vitest';

function makeEl(tag) {
  return {
    tag,
    textContent: '',
    className: '',
    dataset: {},
    children: [],
    innerHTML: '',
    append(child) {
      if (typeof child === 'object') {
        this.children.push(child);
      } else if (typeof child === 'string') {
        this.textContent += child;
      }
    },
    addEventListener() {},
  };
}

function stubDocument() {
  const regions = {
    '#app': makeEl('section'),
    '#sign-in-region': makeEl('section'),
    '#breadcrumbs': makeEl('nav'),
    '#view-region': makeEl('section'),
  };
  global.document = {
    querySelector: (sel) => regions[sel] ?? makeEl('section'),
    createElement: (tag) => makeEl(tag),
  };
  return regions;
}

function stubWindow() {
  const handlers = {};
  global.window = {
    addEventListener: (event, cb) => {
      handlers[event] = cb;
    },
  };
  return handlers;
}

function stubFetch() {
  global.fetch = vi.fn(async (path, init) => {
    if (path === '/_internal/local-credential-exchange') {
      return { ok: true, json: async () => ({ access_token: 'tok', token_type: 'Bearer', expires_in: 900 }) };
    }
    if (path === '/api/groups') {
      return {
        ok: true,
        json: async () => ({
          groups: [
            {
              slug: 'engineering',
              route: 'engineering',
              _links: { self: { href: '/api/groups/35d1e0ca-23bb-4add-aea8-3b5e62e2a35b' } },
            },
          ],
          _links: { self: { href: '/api/groups' } },
        }),
      };
    }
    throw new Error('unexpected fetch: ' + path);
  });
}

describe('main.js live boot (REQ-WEB-020)', () => {
  beforeEach(() => {
    vi.resetModules();
  });

  it('boots, fetches the live root and renders groups into #view-region', async () => {
    const regions = stubDocument();
    const handlers = stubWindow();
    stubFetch();

    await import('./main.js');
    expect(handlers.DOMContentLoaded).toBeTruthy();
    handlers.DOMContentLoaded();

    // wait for the async goHome -> fetch -> render chain
    await vi.waitFor(() => {
      expect(regions['#view-region'].children.length).toBeGreaterThan(0);
    });

    function collectText(el) {
      let out = el.textContent || '';
      for (const c of el.children || []) {
        out += collectText(c);
      }
      return out;
    }
    const renderedText = collectText(regions['#view-region']);
    console.log('RENDERED TEXT:', JSON.stringify(renderedText));
    expect(renderedText).toContain('engineering');
  });
});
