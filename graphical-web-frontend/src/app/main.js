import { getToken } from './auth.js';
import { createBrowserApplication } from './browser-app.js';
import { createHalClient } from './hal-client.js';
import { offerLocalSignIn } from './local-sign-in.js';
import { admitEphemeralTestBearer } from './test-bearer-bootstrap.js';

// Only the explicitly enabled server posture emits this shell marker. Normal
// LOCAL/OIDC shells keep the existing caller-owned in-memory bearer transport.
const openAccess = document.querySelector('meta[name="magrathea-web-access"]')?.content === 'open';

function repositoryCreationStorage() {
  try {
    return window.sessionStorage;
  } catch {
    return undefined;
  }
}

const halClient = openAccess
  ? createHalClient({
    request: (path, init = {}) => fetch(path, { ...init, credentials: 'omit', mode: 'same-origin', redirect: 'error' }),
    repositoryCreationStorage: repositoryCreationStorage(),
  })
  : createHalClient({ getToken });
const application = createBrowserApplication({ document, window, halClient });

async function boot() {
  // The static production shell defines no __MAGRATHEA_TEST_BEARER__. An explicit
  // authenticated test may provide it ephemerally before boot; admission moves it
  // into process-memory auth and discards the global before router or HAL work starts.
  if (openAccess) {
    const status = document.createElement('span');
    status.className = 'open-access-status';
    status.textContent = 'Development · No login';
    document.querySelector('.global-navigation')?.append(status);
  } else if (!admitEphemeralTestBearer() && await offerLocalSignIn({ document, window, start: application.start })) {
    return;
  }
  void application.start();
}

window.addEventListener('DOMContentLoaded', boot);
