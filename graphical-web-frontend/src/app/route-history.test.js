import { describe, expect, it, vi } from 'vitest';
import { createRouteHistory } from './route-history.js';

function createBrowserBoundary(initialHash = '#/groups') {
  const location = {
    pathname: '/app/index.html',
    search: '',
    hash: initialHash,
  };
  const listeners = new Map();
  const entries = [initialHash];
  let index = 0;

  function setHashFromUrl(url) {
    const hashIndex = String(url).indexOf('#');
    location.hash = hashIndex === -1 ? '' : String(url).slice(hashIndex);
  }

  function emit(type) {
    for (const listener of listeners.get(type) ?? []) listener({ type });
  }

  const eventTarget = {
    addEventListener(type, listener) {
      const registered = listeners.get(type) ?? [];
      registered.push(listener);
      listeners.set(type, registered);
    },
    removeEventListener(type, listener) {
      listeners.set(type, (listeners.get(type) ?? []).filter((item) => item !== listener));
    },
  };
  const history = {
    pushState: vi.fn((_state, _title, url) => {
      setHashFromUrl(url);
      entries.splice(index + 1);
      entries.push(location.hash);
      index = entries.length - 1;
    }),
    replaceState: vi.fn((_state, _title, url) => {
      setHashFromUrl(url);
      entries[index] = location.hash;
    }),
    back() {
      if (index === 0) return;
      index -= 1;
      location.hash = entries[index];
      emit('popstate');
      emit('hashchange');
    },
    forward() {
      if (index >= entries.length - 1) return;
      index += 1;
      location.hash = entries[index];
      emit('popstate');
      emit('hashchange');
    },
  };

  return { location, history, eventTarget, emit, entries };
}

describe('injected canonical route history', () => {
  it('writes canonical hashes through the real history boundary without touching HAL URLs', () => {
    const boundary = createBrowserBoundary('');
    const routeHistory = createRouteHistory(boundary);

    expect(routeHistory.currentHash()).toBe('');
    expect(routeHistory.replace({ kind: 'groups' })).toBe('#/groups');
    expect(boundary.history.replaceState).toHaveBeenCalledWith(
      { forgeRoute: '#/groups' },
      '',
      '/app/index.html#/groups',
    );

    const groupId = '11111111-2222-3333-4444-555555555555';
    expect(routeHistory.push({ kind: 'group', groupId }))
      .toBe(`#/groups/${groupId}`);
    expect(boundary.history.pushState).toHaveBeenLastCalledWith(
      { forgeRoute: `#/groups/${groupId}` },
      '',
      `/app/index.html#/groups/${groupId}`,
    );
  });

  it('coalesces the popstate/hashchange pair and never emits for its own pushState call', () => {
    const boundary = createBrowserBoundary('#/groups');
    const routeHistory = createRouteHistory(boundary);
    const observed = [];
    routeHistory.subscribe((hash) => observed.push(hash));

    const groupId = '11111111-2222-3333-4444-555555555555';
    routeHistory.push({ kind: 'group', groupId });
    expect(observed).toEqual([]);

    boundary.history.back();
    boundary.history.forward();
    expect(observed).toEqual(['#/groups', `#/groups/${groupId}`]);
  });
});
