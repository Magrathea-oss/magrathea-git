import { getToken } from './auth.js';
import { createHalClient } from './hal-client.js';
import { createRouter } from './router.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';
import { renderBreadcrumbs } from './breadcrumbs.js';

const appRoot = document.querySelector('#app');
const breadcrumbRegion = document.querySelector('#breadcrumbs');
const viewRegion = document.querySelector('#view-region');

const halClient = createHalClient({ getToken });

const router = createRouter({ rootEl: appRoot, halClient, render });

function render(state) {
  renderBreadcrumbs(breadcrumbRegion, state.breadcrumbs ?? []);
  if (state.kind === 'groups') {
    renderGroupsView({ region: viewRegion, state, router });
  } else {
    renderRepositoriesView({ region: viewRegion, state, router });
  }
}

function boot() {
  // Preview mode: login is excluded. The graphical layout is validated
  // browser-bounded as test-only infrastructure; REQ-WEB-020 is not delivered
  // as a production capability (@not-implemented, fixture-bound only, no
  // production bearer ingress). The SPA opens directly on the namespace group page.
  router.goHome();
}

window.addEventListener('DOMContentLoaded', boot);
