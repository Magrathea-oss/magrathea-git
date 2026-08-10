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
    const item = createViewElement('li', { className: 'breadcrumb-item' });
    const label = crumb?.title ?? 'Namespace catalog';
    const href = typeof crumb?.href === 'string' && crumb.href.trim()
      ? crumb.href
      : null;
    const isCurrent = index === crumbs.length - 1;

    if (!isCurrent && href) {
      appendViewChildren(item, createViewElement('a', {
        className: 'crumb',
        text: label,
        attributes: { href },
      }));
    } else {
      appendViewChildren(item, createViewElement('span', {
        className: `crumb${isCurrent ? ' crumb--current' : ''}`,
        text: label,
        attributes: isCurrent ? { 'aria-current': 'page' } : undefined,
      }));
    }
    appendViewChildren(list, item);
  });

  appendViewChildren(region, list);
}
