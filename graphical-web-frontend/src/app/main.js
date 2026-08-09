// graphical-web SPA boot (REQ-WEB-020). Scaffold entry point: mounts the
// sign-in region, breadcrumbs, and view region, then wires the one-level
// HAL router into the views. Full rendering and navigation are TODO seams
// for the core/UI coder.

import { getToken, isAuthenticated, mountSignInForm } from './auth.js';
import { createRouter } from './router.js';
import { renderBreadcrumbs, buildBreadcrumbs } from './breadcrumbs.js';
import { guardRepositoryRendering } from './vanilla-render-guard.js';
import { renderGroupView } from '../views/groups.js';
import { renderRepositoryView } from '../views/repositories.js';

const appRoot = document.querySelector('#app');
const signInRegion = appRoot?.querySelector('#sign-in-region');
const breadcrumbsRegion = appRoot?.querySelector('#breadcrumbs');
const viewRegion = appRoot?.querySelector('#view-region');

const router = createRouter({
  onView(next) {
    // TODO(core-coder): dispatch next.representation to the right view:
    // group page -> renderGroupView, repository page -> renderRepositoryView.
    switch (next?.view) {
      case 'group':
        renderGroupView(viewRegion, next.representation);
        break;
      case 'repository':
        renderRepositoryView(viewRegion, next.representation);
        break;
      default:
        break;
    }
    // TODO(core-coder): rebuild and render the breadcrumb trail from the
    // one-level representation (visible root -> current group + children).
    const trail = buildBreadcrumbs({
      visibleRoot: next?.trail?.visibleRoot ?? null,
      currentGroup: next?.trail?.currentGroup ?? null,
      immediateChildren: next?.trail?.immediateChildren ?? [],
    });
    renderBreadcrumbs(breadcrumbsRegion, trail);
  },
});

// Boot: show the sign-in form only while unauthenticated; the memory-only
// token (auth.js) is never persisted, so every reload starts signed out.
function boot() {
  if (signInRegion && !isAuthenticated()) {
    signInRegion.hidden = false;
    mountSignInForm(signInRegion);
  }
  // TODO(core-coder): initial navigation — fetch the visible root group and
  // render its one-level children as the first page.
}

boot();
export { appRoot, signInRegion, breadcrumbsRegion, viewRegion, router, getToken };
