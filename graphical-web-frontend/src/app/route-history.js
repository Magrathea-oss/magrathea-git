import { format } from './route-codec.js';

// Browser history adapter for canonical forge hashes. Browser objects are
// injected so routing behavior can be verified without replacing jsdom globals.
export function createRouteHistory({ location, history, eventTarget }) {
  let observedHash = typeof location?.hash === 'string' ? location.hash : '';

  function currentHash() {
    const candidate = typeof location?.hash === 'string' ? location.hash : observedHash;
    return typeof candidate === 'string' ? candidate : '';
  }

  function urlFor(hash) {
    const pathname = typeof location?.pathname === 'string' && location.pathname
      ? location.pathname
      : '';
    const search = typeof location?.search === 'string' ? location.search : '';
    return `${pathname}${search}${hash}`;
  }

  function write(method, descriptor) {
    const hash = format(descriptor);
    observedHash = hash;
    const state = { forgeRoute: hash };
    const writer = history?.[method];
    if (typeof writer === 'function') {
      writer.call(history, state, '', urlFor(hash));
    }
    return hash;
  }

  function push(descriptor) {
    const hash = format(descriptor);
    if (hash === currentHash()) {
      observedHash = hash;
      return hash;
    }
    return write('pushState', descriptor);
  }

  function replace(descriptor) {
    return write('replaceState', descriptor);
  }

  function subscribe(listener) {
    if (typeof listener !== 'function' || typeof eventTarget?.addEventListener !== 'function') {
      return () => {};
    }

    observedHash = currentHash();
    const onHistoryChange = () => {
      const hash = currentHash();
      // Browsers can emit both popstate and hashchange for one traversal. Admit
      // the canonical location once and never echo application pushState writes.
      if (hash === observedHash) return;
      observedHash = hash;
      listener(hash);
    };
    eventTarget.addEventListener('popstate', onHistoryChange);
    eventTarget.addEventListener('hashchange', onHistoryChange);

    return () => {
      eventTarget.removeEventListener?.('popstate', onHistoryChange);
      eventTarget.removeEventListener?.('hashchange', onHistoryChange);
    };
  }

  return {
    currentHash,
    push,
    replace,
    subscribe,
  };
}
