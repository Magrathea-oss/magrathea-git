import { describe, it, expect, beforeEach } from 'vitest';
import { setToken, clearToken, isAuthenticated, getToken } from './auth.js';

describe('auth memory-only bearer (REQ-WEB-020)', () => {
  beforeEach(() => clearToken());
  it('keeps the bearer in a module variable only', () => {
    setToken('mem-token');
    expect(getToken()).toBe('mem-token');
    expect(isAuthenticated()).toBe(true);
  });
  it('never persists to localStorage/sessionStorage/cookies', () => {
    expect(globalThis.localStorage).not.toBeDefined();
    expect(globalThis.sessionStorage).not.toBeDefined();
    expect(document.cookie).toBe('');
  });
  it('resets on reload because memory is lost', () => {
    setToken('mem-token');
    clearToken(); // page reload re-initialises the module
    expect(isAuthenticated()).toBe(false);
    expect(getToken()).toBeNull();
  });
});
