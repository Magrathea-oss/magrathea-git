import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

function makeEl(tag) {
  return {
    tag,
    textContent: '',
    className: '',
    href: null,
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
    setAttribute(name, value) {
      this[name] = String(value);
    },
    addEventListener() {},
  };
}

function stubDocument() {
  const regions = {
    '#app': makeEl('section'),
    '#breadcrumbs': makeEl('nav'),
    '#view-region': makeEl('section'),
    '.brand': makeEl('a'),
    '.global-navigation-link[href]': makeEl('a'),
  };
  vi.stubGlobal('document', {
    querySelector: (selector) => regions[selector] ?? null,
    createElement: (tag) => makeEl(tag),
  });
  return regions;
}

function stubWindow() {
  const handlers = {};
  vi.stubGlobal('window', {
    location: {
      origin: 'https://preview.magrathea.test',
      pathname: '/preview/app/',
      search: '',
      hash: '',
    },
    history: {
      pushState() {},
      replaceState() {},
    },
    addEventListener: (event, callback) => {
      handlers[event] = callback;
    },
    removeEventListener() {},
  });
  return handlers;
}

function stubFetch() {
  return vi.fn(async (requestPath) => {
    if (requestPath !== '/api/groups') {
      throw new Error(`unexpected fetch: ${requestPath}`);
    }
    return {
      ok: true,
      status: 200,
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
  });
}

function collectText(element) {
  let text = element.textContent || '';
  for (const child of element.children || []) {
    text += collectText(child);
  }
  return text;
}

describe('test-only no-login preview application entry', () => {
  beforeEach(() => {
    vi.resetModules();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('boots the shared application and fetches the root once without browser credentials', async () => {
    const regions = stubDocument();
    const handlers = stubWindow();
    const fetchMock = stubFetch();
    vi.stubGlobal('fetch', fetchMock);

    await import('./preview-main.js');
    expect(handlers.DOMContentLoaded).toBeTypeOf('function');
    handlers.DOMContentLoaded();

    await vi.waitFor(() => {
      expect(collectText(regions['#view-region'])).toContain('engineering');
    });

    expect(regions['.brand'].href).toBe('#/groups');
    expect(regions['.global-navigation-link[href]'].href).toBe('#/groups');
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [requestPath, init] = fetchMock.mock.calls[0];
    const headers = new Headers(init.headers);
    expect({
      requestPath,
      method: init.method ?? 'GET',
      authorization: headers.get('authorization'),
      cookie: headers.get('cookie'),
      credentials: init.credentials,
    }).toEqual({
      requestPath: '/api/groups',
      method: 'GET',
      authorization: null,
      cookie: null,
      credentials: 'omit',
    });
  });

  it('does not compose through either authentication entry point', async () => {
    const source = await readFile(
      path.resolve(path.dirname(fileURLToPath(import.meta.url)), 'preview-main.js'),
      'utf8',
    );

    expect(source).not.toMatch(/from\s+['"]\.\/auth\.js['"]/u);
    expect(source).not.toMatch(/from\s+['"]\.\/test-bearer-bootstrap\.js['"]/u);
  });
});
