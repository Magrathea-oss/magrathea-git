import {
  appendViewChildren,
  clearView,
  createViewElement,
  setViewAttribute,
} from './views/shell-components.js';

export function renderBreadcrumbs(region, trail = []) {
  clearView(region);
  setViewAttribute(region, 'aria-label', 'Context breadcrumbs');

  const crumbs = Array.isArray(trail) && trail.length > 0
    ? trail
    : [{ title: 'Namespace catalog' }];
  const list = createViewElement('ol', { className: 'breadcrumb-list' });

  crumbs.forEach((crumb, index) => {
    const item = createViewElement('li', {
      className: `breadcrumb-item${index === 0 ? ' breadcrumb-item--root' : ''}`,
    });
    const label = crumb?.title ?? 'Namespace catalog';
    const href = typeof crumb?.href === 'string' && crumb.href.trim()
      ? crumb.href
      : null;
    const isCurrent = index === crumbs.length - 1;

    if (index === 0) {
      appendViewChildren(item, createViewElement('span', {
        className: 'crumb-home-mark',
        attributes: { 'aria-hidden': 'true' },
      }));
    }

    if (!isCurrent && href) {
      appendViewChildren(item, createViewElement('a', {
        className: 'crumb',
        text: label,
        attributes: { href, title: label },
      }));
    } else {
      appendViewChildren(item, createViewElement('span', {
        className: `crumb${isCurrent ? ' crumb--current' : ' crumb--inert'}`,
        text: label,
        attributes: {
          title: label,
          ...(isCurrent ? { 'aria-current': 'page' } : {}),
        },
      }));
    }
    appendViewChildren(list, item);
  });

  appendViewChildren(region, list);
}
