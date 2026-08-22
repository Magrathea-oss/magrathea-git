import { getToken } from './auth.js';
import { createHalClient } from './hal-client.js';
import { admitEphemeralTestBearer } from './test-bearer-bootstrap.js';
import { createRouter } from './router.js';
import { createRouteHistory } from './route-history.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';
import { renderBreadcrumbs } from './breadcrumbs.js';

const appRoot = document.querySelector('#app');
const breadcrumbRegion = document.querySelector('#breadcrumbs');
const viewRegion = document.querySelector('#view-region');

const halClient = createHalClient({ getToken });
const routeHistory = createRouteHistory({
  location: window.location,
  history: window.history,
  eventTarget: window,
});

const router = createRouter({ rootEl: appRoot, halClient, render, routeHistory });

function render(state) {
  renderBreadcrumbs(breadcrumbRegion, state.breadcrumbs ?? [], router);
  if (state.kind === 'groups') {
    renderGroupsView({ region: viewRegion, state, router });
  } else {
    renderRepositoriesView({ region: viewRegion, state, router });
  }
}

function isUnmodifiedPrimaryActivation(event) {
  return event == null || (
    (event.button == null || event.button === 0)
    && !event.metaKey
    && !event.ctrlKey
    && !event.shiftKey
    && !event.altKey
  );
}

function wireGroupsRoot(link) {
  if (link == null) return;
  link.setAttribute?.('href', '#/groups');
  if (typeof link.setAttribute !== 'function') link.href = '#/groups';
  link.addEventListener?.('click', (event) => {
    if (!isUnmodifiedPrimaryActivation(event)) return;
    event.preventDefault?.();
    void router.goHome();
  });
}

function boot() {
  // index.html remains a static shell. Application composition upgrades Brand
  // and Catalog to the canonical Groups destination without exposing an API URL.
  wireGroupsRoot(document.querySelector('.brand'));
  wireGroupsRoot(document.querySelector('.global-navigation-link[href]'));

  // The static production shell defines no __MAGRATHEA_TEST_BEARER__. An explicit
  // test preview may provide it ephemerally before boot; admission moves it into
  // process-memory auth and discards the global before router or HAL work starts.
  // LOCAL and OIDC authentication configuration is otherwise unchanged.
  admitEphemeralTestBearer();
  void router.start();
}

window.addEventListener('DOMContentLoaded', boot);
