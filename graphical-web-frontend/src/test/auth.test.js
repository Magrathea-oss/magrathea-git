import { describe, it, expect, beforeEach } from 'vitest';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import { getToken, setToken, clearToken, isAuthenticated } from '../app/auth.js';

// REQ-WEB-020 contract: the bearer token is memory-only. The store must never
// read or write localStorage/sessionStorage/cookies, so a reload or close
// loses the token and the user must sign in again.
describe('auth memory-only token store', () => {
  beforeEach(() => clearToken());

  it('module never references persistent storage', async () => {
    const source = await readFile(
      path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../app/auth.js'),
      'utf8',
    );
    for (const forbidden of ['localStorage', 'sessionStorage', 'document.cookie', 'IndexedDB', 'indexedDB']) {
      expect(source).not.toContain(forbidden);
    }
  });

  it('sets, gets, and clears the in-memory token', () => {
    setToken('abc.bearer');
    expect(getToken()).toBe('abc.bearer');
    expect(isAuthenticated()).toBe(true);
    clearToken();
    expect(getToken()).toBeNull();
    expect(isAuthenticated()).toBe(false);
  });

  it('rejects non-string tokens', () => {
    expect(() => setToken(123)).toThrow(TypeError);
    expect(() => setToken({})).toThrow(TypeError);
  });
});
