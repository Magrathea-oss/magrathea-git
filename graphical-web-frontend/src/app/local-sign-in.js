import { clearToken, setToken } from './auth.js';
import { createViewElement } from './views/shell-components.js';

const EXCHANGE_REL = 'urn:magrathea-git:rel:local-credential-exchange';
const SAME_ORIGIN = { credentials: 'omit', mode: 'same-origin', redirect: 'error', cache: 'no-store' };
const SERVICE_UNAVAILABLE = 'Sign-in is unavailable. Try again.';

async function discoverExchange(origin) {
  try {
    const response = await fetch('/api', {
      ...SAME_ORIGIN,
      headers: { Accept: 'application/hal+json' },
    });
    if (!response.ok) return null;
    const relation = (await response.json())?._links?.[EXCHANGE_REL];
    if (relation?.templated !== false || typeof relation.href !== 'string' || !relation.href.trim()) return null;
    const url = new URL(relation.href, origin);
    if (url.origin !== origin || url.username || url.password || url.hash) return null;
    return url.pathname + url.search;
  } catch {
    return null;
  }
}

function field(name, label, type, autocomplete) {
  const control = createViewElement('input', {
    className: 'create-input',
    attributes: { name, type, autocomplete, required: '', autocapitalize: 'none', spellcheck: 'false' },
  });
  const wrapper = createViewElement('label', { className: 'create-field', text: label });
  wrapper.append(control);
  return { wrapper, control };
}

export async function offerLocalSignIn({ document, window, start }) {
  const exchange = await discoverExchange(window.location.origin);
  if (exchange == null) return false;

  const root = document.querySelector('#app');
  const region = document.querySelector('#view-region');
  const navigation = document.querySelector('.global-navigation');
  const username = field('username', 'Username', 'text', 'username');
  const password = field('secret', 'Password', 'password', 'current-password');
  const heading = createViewElement('h1', { text: 'Sign in', attributes: { tabindex: '-1' } });
  const status = createViewElement('p', { className: 'local-sign-in-status', attributes: { role: 'status' } });
  const submit = createViewElement('button', {
    className: 'local-sign-in-submit', text: 'Sign in', attributes: { type: 'submit' },
  });
  const form = createViewElement('form', {
    className: 'local-sign-in-form', attributes: { 'aria-label': 'Sign in', method: 'post' },
  });
  form.append(heading, username.wrapper, password.wrapper, status, submit);
  root.classList.add('local-sign-in-view');
  navigation.hidden = true;
  region.replaceChildren(form);
  heading.focus();

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submit.disabled) return;
    submit.disabled = true;
    submit.textContent = 'Signing in…';
    status.textContent = '';
    const body = JSON.stringify({ username: username.control.value, secret: password.control.value });
    password.control.value = '';
    let bearer = null;
    try {
      const response = await fetch(exchange, {
        ...SAME_ORIGIN,
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/hal+json' },
        body,
      });
      if (response.status === 401) {
        status.textContent = 'The username or password was incorrect.';
      } else if (response.status === 429) {
        status.textContent = 'Too many attempts. Try again later.';
      } else if (response.ok) {
        const result = await response.json();
        if (result?.token_type === 'Bearer' && typeof result.access_token === 'string' && result.access_token.trim()) {
          bearer = result.access_token;
        }
      }
    } catch {
      status.textContent = SERVICE_UNAVAILABLE;
    }
    if (bearer == null) {
      status.textContent ||= SERVICE_UNAVAILABLE;
      submit.disabled = false;
      submit.textContent = 'Sign in';
      password.control.focus();
      return;
    }

    setToken(bearer);
    const signOut = createViewElement('button', {
      className: 'local-sign-out', text: 'Sign out', attributes: { 'data-local-sign-out': '', type: 'button' },
    });
    signOut.addEventListener('click', () => {
      clearToken();
      window.location.reload();
    });
    navigation.append(signOut);
    navigation.hidden = false;
    root.classList.remove('local-sign-in-view');
    region.replaceChildren();
    void start();
  });
  return true;
}
