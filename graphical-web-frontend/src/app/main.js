import { getToken } from './auth.js';
import { createBrowserApplication } from './browser-app.js';
import { createHalClient } from './hal-client.js';
import { admitEphemeralTestBearer } from './test-bearer-bootstrap.js';

// Production keeps the strict default HAL transport: every request obtains the
// current caller-owned in-memory bearer through getToken.
const halClient = createHalClient({ getToken });
const application = createBrowserApplication({ document, window, halClient });

function boot() {
  // The static production shell defines no __MAGRATHEA_TEST_BEARER__. An explicit
  // authenticated test may provide it ephemerally before boot; admission moves it
  // into process-memory auth and discards the global before router or HAL work starts.
  // LOCAL and OIDC authentication configuration is otherwise unchanged.
  admitEphemeralTestBearer();
  void application.start();
}

window.addEventListener('DOMContentLoaded', boot);
