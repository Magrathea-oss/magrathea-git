import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as auth from './auth.js';
import {
  admitEphemeralTestBearer,
  EPHEMERAL_TEST_BEARER_GLOBAL,
} from './test-bearer-bootstrap.js';

const EXISTING_MEMORY_TOKEN = 'existing-memory-token';
const TEST_BEARER = 'explicit-test-preview-bearer';

function hasEphemeralBearerGlobal() {
  return Object.prototype.hasOwnProperty.call(globalThis, EPHEMERAL_TEST_BEARER_GLOBAL);
}

function forbidGlobalReads(names, action) {
  const descriptors = new Map();
  const accesses = [];

  for (const name of names) {
    descriptors.set(name, Object.getOwnPropertyDescriptor(globalThis, name));
    Object.defineProperty(globalThis, name, {
      configurable: true,
      get() {
        accesses.push(`read:${name}`);
        throw new Error(`${name} must not be read while admitting the test bearer`);
      },
      set() {
        accesses.push(`write:${name}`);
        throw new Error(`${name} must not be written while admitting the test bearer`);
      },
    });
  }

  try {
    return { result: action(), accesses };
  } finally {
    for (const [name, descriptor] of descriptors) {
      if (descriptor == null) {
        Reflect.deleteProperty(globalThis, name);
      } else {
        Object.defineProperty(globalThis, name, descriptor);
      }
    }
  }
}

describe('ephemeral test bearer bootstrap', () => {
  beforeEach(() => {
    auth.clearToken();
    Reflect.deleteProperty(globalThis, EPHEMERAL_TEST_BEARER_GLOBAL);
  });

  afterEach(() => {
    auth.clearToken();
    Reflect.deleteProperty(globalThis, EPHEMERAL_TEST_BEARER_GLOBAL);
    vi.restoreAllMocks();
  });

  it('admits a nonblank bearer into existing memory-only auth and immediately removes the global', () => {
    globalThis[EPHEMERAL_TEST_BEARER_GLOBAL] = TEST_BEARER;

    expect(admitEphemeralTestBearer()).toBe(true);

    expect(auth.getToken()).toBe(TEST_BEARER);
    expect(auth.isAuthenticated()).toBe(true);
    expect(hasEphemeralBearerGlobal()).toBe(false);
  });

  it('clears the global value when its host refuses deletion', () => {
    globalThis[EPHEMERAL_TEST_BEARER_GLOBAL] = TEST_BEARER;
    vi.spyOn(Reflect, 'deleteProperty').mockReturnValueOnce(false);

    expect(admitEphemeralTestBearer()).toBe(true);

    expect(auth.getToken()).toBe(TEST_BEARER);
    expect(hasEphemeralBearerGlobal()).toBe(true);
    expect(globalThis[EPHEMERAL_TEST_BEARER_GLOBAL]).toBeUndefined();
  });

  it('leaves existing authentication unchanged when the ephemeral global is absent', () => {
    auth.setToken(EXISTING_MEMORY_TOKEN);

    expect(admitEphemeralTestBearer()).toBe(false);

    expect(auth.getToken()).toBe(EXISTING_MEMORY_TOKEN);
    expect(hasEphemeralBearerGlobal()).toBe(false);
  });

  it.each([
    ['blank', '   \n\t'],
    ['empty', ''],
    ['null', null],
    ['number', 42],
    ['boolean', true],
    ['object', { bearer: TEST_BEARER }],
  ])('rejects and clears a %s test bearer without changing existing authentication', (_label, value) => {
    auth.setToken(EXISTING_MEMORY_TOKEN);
    globalThis[EPHEMERAL_TEST_BEARER_GLOBAL] = value;

    expect(admitEphemeralTestBearer()).toBe(false);

    expect(auth.getToken()).toBe(EXISTING_MEMORY_TOKEN);
    expect(hasEphemeralBearerGlobal()).toBe(false);
  });

  it('fails safely and cleans up when reading the ephemeral global throws', () => {
    auth.setToken(EXISTING_MEMORY_TOKEN);
    Object.defineProperty(globalThis, EPHEMERAL_TEST_BEARER_GLOBAL, {
      configurable: true,
      get() {
        throw new Error('host getter refused access');
      },
    });

    expect(admitEphemeralTestBearer()).toBe(false);

    expect(auth.getToken()).toBe(EXISTING_MEMORY_TOKEN);
    expect(hasEphemeralBearerGlobal()).toBe(false);
  });

  it('does not inspect browser navigation, DOM, cookies, or persistent storage and does not log the bearer', () => {
    globalThis[EPHEMERAL_TEST_BEARER_GLOBAL] = TEST_BEARER;
    const consoleSpies = ['log', 'info', 'warn', 'error', 'debug']
      .map((method) => vi.spyOn(console, method).mockImplementation(() => {}));

    const { result, accesses } = forbidGlobalReads([
      'window',
      'document',
      'location',
      'URL',
      'localStorage',
      'sessionStorage',
      'indexedDB',
      'caches',
      'cookieStore',
    ], admitEphemeralTestBearer);

    expect(result).toBe(true);
    expect(accesses).toEqual([]);
    expect(auth.getToken()).toBe(TEST_BEARER);
    expect(hasEphemeralBearerGlobal()).toBe(false);
    for (const spy of consoleSpies) {
      expect(spy).not.toHaveBeenCalled();
    }
  });
});
