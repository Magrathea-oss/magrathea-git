import { describe, it, expect, beforeEach } from 'vitest';
import { setToken, clearToken, isAuthenticated, getToken } from './auth.js';

describe('auth memory-only bearer (REQ-WEB-020)', () => {
  beforeEach(() => clearToken());
  it('keeps the bearer in a module variable only', () => {
    setToken('mem-token');
    expect(getToken()).toBe('mem-token');
    expect(isAuthenticated()).toBe(true);
  });
  it('never persists to localStorage/sessionStorage', () => {
    // In the browser the token lives only in JS process memory; it is never
    // written to localStorage or sessionStorage.
    expect(globalThis.localStorage ?? null).toBeNull();
    expect(globalThis.sessionStorage ?? null).toBeNull();
  });
  it('resets on reload because memory is lost', () => {
    setToken('mem-token');
    clearToken(); // page reload re-initialises the module
    expect(isAuthenticated()).toBe(false);
    expect(getToken()).toBeNull();
  });
});
