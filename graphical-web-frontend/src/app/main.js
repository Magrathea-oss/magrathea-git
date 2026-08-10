import { isAuthenticated, renderSignInForm, clearToken } from './auth.js';
import { createHalClient } from './hal-client.js';
import { createRouter } from './router.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';
import { renderBreadcrumbs } from './breadcrumbs.js';

const appRoot = document.querySelector('#app');
const signInRegion = document.querySelector('#sign-in-region');
const breadcrumbRegion = document.querySelector('#breadcrumbs');
const viewRegion = document.querySelector('#view-region');

import { getToken } from './auth.js';
const halClient = createHalClient({ getToken });

const router = createRouter({ rootEl: appRoot, halClient, render });

function render(state) {
  renderBreadcrumbs(breadcrumbRegion, state.breadcrumbs ?? []);
  if (state.kind === 'groups') {
    renderGroupsView({ region: viewRegion, state, router });
  } else {
    renderRepositoriesView({ region: viewRegion, state });
  }
}

function boot() {
  // The SPA opens on the namespace group page (REQ-WEB-020 scenario); sign-in
  // is an affordance, not a gate.
  if (isAuthenticated()) {
    signInRegion.hidden = false;
    signInRegion.innerHTML = '<button id="sign-out">Sign out</button>';
    signInRegion.querySelector('#sign-out').addEventListener('click', () => {
      clearToken();
      window.location.reload();
    });
  } else {
    signInRegion.hidden = false;
    signInRegion.innerHTML = '<button id="sign-in">Sign in</button>';
    signInRegion.querySelector('#sign-in').addEventListener('click', () => {
      renderSignInForm(signInRegion);
    });
  }
  router.goHome();
}

window.addEventListener('DOMContentLoaded', boot);
