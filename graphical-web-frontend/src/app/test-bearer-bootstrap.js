import { setToken } from './auth.js';

export const EPHEMERAL_TEST_BEARER_GLOBAL = '__MAGRATHEA_TEST_BEARER__';

function discardEphemeralTestBearer() {
  let deleted = false;
  try {
    deleted = Reflect.deleteProperty(globalThis, EPHEMERAL_TEST_BEARER_GLOBAL);
  } catch {
    // Cleanup is best-effort when a host object refuses deletion.
  }

  if (deleted) return;

  try {
    globalThis[EPHEMERAL_TEST_BEARER_GLOBAL] = undefined;
  } catch {
    // A non-configurable, non-writable host property cannot be cleared further.
  }
}

export function admitEphemeralTestBearer() {
  let bearer;
  try {
    bearer = globalThis[EPHEMERAL_TEST_BEARER_GLOBAL];
  } catch {
    discardEphemeralTestBearer();
    return false;
  }

  try {
    if (typeof bearer !== 'string' || bearer.trim().length === 0) {
      return false;
    }
    setToken(bearer);
    return true;
  } finally {
    discardEphemeralTestBearer();
  }
}
