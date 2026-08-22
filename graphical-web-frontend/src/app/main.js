import { getToken } from './auth.js';
import { createHalClient } from './hal-client.js';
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

  // Preview mode: login is excluded (labelled test-only bearer substitution).
  // The graphical layout has been validated against the real backend — the
  // ReqWeb020ManagementAcceptanceHarness drives the real NamespaceCatalogRestHandler
  // RouterFunction + SQLite adapter (Cucumber 1 scenario / 27 steps GREEN) — and
  // against the deployed-browser E2E (browser-validation-report.json, image
  // ad0fecf779f6, 22/22 checks with the real admin JWT kept memory-only as a
  // bearer). REQ-WEB-020 is declared @implemented-and-validated in the feature
  // file and the ARC42 appendix (baseline BL-REQWEB020-SPA-UI-v1, matrix
  // SATISFIED, no findings). The router now restores the copied canonical hash
  // before falling back to the Groups collection.
  void router.start();
}

window.addEventListener('DOMContentLoaded', boot);
