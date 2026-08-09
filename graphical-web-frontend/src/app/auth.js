// Memory-only bearer-token store for the graphical-web SPA (REQ-WEB-020).
//
// Contract: the returned bearer token lives ONLY in JavaScript process memory.
// It is never written to localStorage, sessionStorage, cookies, or any
// persistent store, so a page reload or close loses it and the user must
// sign in again before any protected request.
let token = null;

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

export function isAuthenticated() {
  return token !== null && token.length > 0;
}

// TODO(core-coder): sign-in form wiring. Render the sign-in region from
// index.html, submit the local credential exchange endpoint, and call
// setToken() only after the exchange succeeds. Never persist the token.
export function mountSignInForm(rootElement) {
  // Scaffold only: the form is mounted in main.js. Rendering and the
  // credential-exchange fetch are implemented by the core coder.
}
