// auth.js — process-memory bearer token state (REQ-WEB-020).
// A page reload or close resets the token; browser storage is never used.

let token = null;

export function isAuthenticated() {
  return token !== null && token.length > 0;
}

export function getToken() {
  return token;
}

export function setToken(bearer) {
  if (bearer !== null && typeof bearer !== 'string') {
    throw new TypeError('bearer must be a string or null');
  }
  token = bearer;
}

export function clearToken() {
  token = null;
}
