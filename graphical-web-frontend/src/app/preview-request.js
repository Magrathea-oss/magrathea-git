const RELATIVE_PATH_BASE = 'https://relative-preview-path.invalid';

function isRelativeApiPath(path) {
  if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) {
    return false;
  }

  try {
    const target = new URL(path, RELATIVE_PATH_BASE);
    return target.origin === RELATIVE_PATH_BASE
      && target.hash === ''
      && target.pathname.startsWith('/api/')
      && `${target.pathname}${target.search}` === path;
  } catch {
    return false;
  }
}

export function createPreviewRequest({ fetch: fetchImpl = globalThis.fetch } = {}) {
  if (typeof fetchImpl !== 'function') {
    throw new TypeError('preview fetch must be a function');
  }

  return async function previewRequest(path, init = {}) {
    if (!isRelativeApiPath(path)) {
      throw new Error('preview requests require a relative /api/** path');
    }

    const headers = new Headers(init.headers ?? {});
    headers.delete('Authorization');

    return fetchImpl(path, {
      ...init,
      headers,
      credentials: 'omit',
    });
  };
}
