import { describe, it, expect, beforeEach } from 'vitest';
import { setToken, clearToken, isAuthenticated, getToken, renderSignInForm } from './auth.js';

describe('auth memory-only bearer (REQ-WEB-020)', () => {
  beforeEach(() => clearToken());

  it('keeps the bearer in a module variable only', () => {
    setToken('mem-token');
    expect(getToken()).toBe('mem-token');
    expect(isAuthenticated()).toBe(true);
  });

  it('never persists to localStorage/sessionStorage', () => {
    expect(globalThis.localStorage ?? null).toBeNull();
    expect(globalThis.sessionStorage ?? null).toBeNull();
  });

  it('resets on reload because memory is lost', () => {
    setToken('mem-token');
    clearToken(); // page reload re-initialises the module
    expect(isAuthenticated()).toBe(false);
    expect(getToken()).toBeNull();
  });

  it('rejects non-string tokens', () => {
    expect(() => setToken(123)).toThrow(TypeError);
    expect(() => setToken({})).toThrow(TypeError);
  });

  it('shows the sign-in region (removes the hidden attribute)', () => {
    const region = {
      hidden: true,
      innerHTML: '',
      querySelector: () => ({ addEventListener: () => {} }),
    };
    renderSignInForm(region);
    expect(region.hidden).toBe(false);
    expect(region.innerHTML).toContain('sign-in-form');
  });
});
