// auth.js — sign-in and memory-only bearer token (REQ-WEB-020).
// The returned bearer lives ONLY in this module's variable (JS process memory).
// It is NEVER written to any persistent web storage (browser stores,
// cookies, or disk), so a page reload or close resets it and the user must
// sign in again.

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

// signIn(credentials) — POST the sign-in endpoint and keep the returned
// bearer only in memory. On any non-2xx response, throw with the RFC 9457
// problem detail so the UI can render the safe error.
export async function signIn(credentials) {
  const response = await fetch('/api/v1/auth/sign-in', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(credentials),
  });
  if (!response.ok) {
    let problem = null;
    try {
      problem = await response.json();
    } catch {
      problem = null;
    }
    throw new Error(problem?.title ?? `sign-in failed (${response.status})`);
  }
  const body = await response.json();
  if (!body?.token || typeof body.token !== 'string') {
    throw new Error('sign-in response did not carry a token');
  }
  setToken(body.token);
  return body;
}

export function renderSignInForm(region) {
  // index.html keeps #sign-in-region hidden until boot; the form must become
  // visible or the first screen renders blank (REQ-WEB-020).
  region.hidden = false;
  region.innerHTML = `
    <form id="sign-in-form" class="signin">
      <h2>Sign in</h2>
      <label>Username <input name="username" autocomplete="username" required></label>
      <label>Password <input name="password" type="password" autocomplete="current-password" required></label>
      <button type="submit">Sign in</button>
      <p class="signin-error" hidden></p>
    </form>`;
  region.querySelector('#sign-in-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const errorEl = region.querySelector('.signin-error');
    try {
      await signIn({
        username: data.get('username'),
        password: data.get('password'),
      });
      errorEl.hidden = true;
    } catch (err) {
      errorEl.textContent = err.message;
      errorEl.hidden = false;
    }
  });
}
