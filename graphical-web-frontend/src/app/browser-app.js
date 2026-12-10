import { createRouter } from './router.js';
import { createRouteHistory } from './route-history.js';
import { renderGroupsView } from './views/groups.js';
import { renderRepositoriesView } from './views/repositories.js';
import { renderBreadcrumbs } from './breadcrumbs.js';

function isUnmodifiedPrimaryActivation(event) {
  return event == null || (
    (event.button == null || event.button === 0)
    && !event.metaKey
    && !event.ctrlKey
    && !event.shiftKey
    && !event.altKey
  );
}

export function createBrowserApplication({ document, window, halClient }) {
  const appRoot = document.querySelector('#app');
  const breadcrumbRegion = document.querySelector('#breadcrumbs');
  const viewRegion = document.querySelector('#view-region');

  const routeHistory = createRouteHistory({
    location: window.location,
    history: window.history,
    eventTarget: window,
  });

  let router;
  let renderedState;

  function render(state) {
    const previousState = renderedState;
    renderedState = state;
    if (state.breadcrumbs !== previousState?.breadcrumbs) {
      renderBreadcrumbs(breadcrumbRegion, state.breadcrumbs ?? [], router);
    }
    if (state.kind === 'groups') {
      renderGroupsView({ region: viewRegion, state, router });
    } else {
      renderRepositoriesView({ region: viewRegion, state, previousState, router });
    }
  }

  router = createRouter({ rootEl: appRoot, halClient, render, routeHistory });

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

  function start() {
    // The static shell is shared by every entry. Application composition upgrades
    // Brand and Catalog to the canonical Groups destination without exposing an API URL.
    wireGroupsRoot(document.querySelector('.brand'));
    wireGroupsRoot(document.querySelector('.global-navigation-link[href]'));
    return router.start();
  }

  return { start };
}
