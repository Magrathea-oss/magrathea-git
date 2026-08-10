import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as auth from './auth.js';

describe('auth memory-only preview surface (REQ-WEB-020)', () => {
  beforeEach(() => auth.clearToken());

  afterEach(() => {
    auth.clearToken();
    vi.unstubAllGlobals();
  });

  it('exposes no embedded sign-in UI or credential-exchange function', () => {
    expect(auth).not.toHaveProperty('renderSignInForm');
    expect(auth).not.toHaveProperty('signIn');
    expect(auth).not.toHaveProperty('exchangeCredentials');
  });

  it('sets, gets, and clears only the in-memory token', () => {
    auth.setToken('test-only-memory-token');
    expect(auth.getToken()).toBe('test-only-memory-token');
    expect(auth.isAuthenticated()).toBe(true);

    auth.clearToken();
    expect(auth.getToken()).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
  });

  it('does not read or write browser storage while managing the token', () => {
    const localStorage = {
      getItem: vi.fn(),
      setItem: vi.fn(),
      removeItem: vi.fn(),
    };
    const sessionStorage = {
      getItem: vi.fn(),
      setItem: vi.fn(),
      removeItem: vi.fn(),
    };
    vi.stubGlobal('localStorage', localStorage);
    vi.stubGlobal('sessionStorage', sessionStorage);

    auth.setToken('test-only-memory-token');
    auth.getToken();
    auth.clearToken();

    for (const storage of [localStorage, sessionStorage]) {
      expect(storage.getItem).not.toHaveBeenCalled();
      expect(storage.setItem).not.toHaveBeenCalled();
      expect(storage.removeItem).not.toHaveBeenCalled();
    }
  });

  it('rejects non-string tokens', () => {
    expect(() => auth.setToken(123)).toThrow(TypeError);
    expect(() => auth.setToken({})).toThrow(TypeError);
  });
});
