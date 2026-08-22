import {
  appendViewChildren,
  clearView,
  createViewElement,
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './views/shell-components.js';

// crumbActivation — the working router action a non-current crumb maps to, or
// null when no resolvable activation exists. Every non-current crumb either
// becomes a genuine working link wired to the router (preventDefault +
// isUnmodifiedPrimaryActivation) or renders as a truthful inert span; no crumb
// may LOOK like a link yet dead-click to a raw HAL endpoint (AC-LINK-1).
//
// Dispatch is by crumb kind. Canonical hash hrefs belong to browser history;
// exact HAL resource hrefs remain separate inputs to router/application fetches.
function crumbActivation(crumb, index, trail, router) {
  if (!crumb) return null;
  const destinationTrail = trail.slice(0, index + 1);

  if (crumb.kind === 'groups' && typeof router?.goHome === 'function') {
    return () => {
      void router.goHome();
    };
  }

  if (crumb.kind === 'group' && typeof router?.goGroup === 'function') {
    const destination = crumb.representation ?? crumb.resourceHref;
    if (destination == null) return null;
    return () => {
      void router.goGroup(destination, crumb.title, destinationTrail);
    };
  }

  if (crumb.kind === 'repository'
    && crumb.representation != null
    && typeof router?.goRepository === 'function') {
    return () => {
      void router.goRepository(crumb.representation, crumb.title, destinationTrail);
    };
  }

  return null;
}

export function renderBreadcrumbs(region, trail = [], router = {}) {
  clearView(region);
  setViewAttribute(region, 'aria-label', 'Context breadcrumbs');

  const crumbs = Array.isArray(trail) && trail.length > 0
    ? trail
    : [{ title: 'Groups', kind: 'groups', href: '#/groups', resourceHref: '/api/groups' }];
  const list = createViewElement('ol', { className: 'breadcrumb-list' });

  crumbs.forEach((crumb, index) => {
    const item = createViewElement('li', {
      className: `breadcrumb-item${index === 0 ? ' breadcrumb-item--root' : ''}`,
    });
    const label = crumb?.title ?? 'Groups';
    const isCurrent = index === crumbs.length - 1;

    if (index === 0) {
      appendViewChildren(item, createViewElement('span', {
        className: 'crumb-home-mark',
        attributes: { 'aria-hidden': 'true' },
      }));
    }

    if (isCurrent) {
      // The current location is never a link; it renders as an aria-current span.
      appendViewChildren(item, createViewElement('span', {
        className: 'crumb crumb--current',
        text: label,
        attributes: {
          title: label,
          'aria-current': 'page',
        },
      }));
      appendViewChildren(list, item);
      return;
    }

    const href = typeof crumb?.href === 'string' && crumb.href.trim()
      ? crumb.href
      : null;
    const activate = crumbActivation(crumb, index, crumbs, router);

    if (href && typeof activate === 'function') {
      const link = createViewElement('a', {
        className: 'crumb',
        text: label,
        attributes: {
          href,
          title: label,
          'data-hal-href': crumb?.resourceHref,
        },
      });
      link.addEventListener('click', (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        activate();
      });
      appendViewChildren(item, link);
    } else {
      // Truthful inert span: a crumb without a resolvable activation never
      // renders as a link-styled dead click (AC-LINK-1).
      appendViewChildren(item, createViewElement('span', {
        className: 'crumb crumb--inert',
        text: label,
        attributes: { title: label },
      }));
    }

    appendViewChildren(list, item);
  });

  appendViewChildren(region, list);
}
