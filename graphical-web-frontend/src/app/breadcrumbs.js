// Breadcrumb builder for the graphical-web SPA (REQ-WEB-020).
//
// A page shows the visible navigation root -> the current group, plus the
// current group's IMMEDIATE child groups and repositories. This function
// produces that trail shape from the one-level HAL representation; it never
// walks ancestors beyond the visible root.

export function buildBreadcrumbs({ visibleRoot = null, currentGroup = null, immediateChildren = [] }) {
  const crumbs = [];
  if (visibleRoot) {
    crumbs.push({ label: visibleRoot.label ?? visibleRoot.slug ?? 'Root', type: 'root' });
  }
  if (currentGroup) {
    crumbs.push({ label: currentGroup.label ?? currentGroup.slug, type: 'group', id: currentGroup.id });
  }
  // Immediate children are siblings on the current page, not ancestors.
  const children = (immediateChildren ?? []).map((child) => ({
    label: child.label ?? child.slug ?? child.name,
    type: child.type ?? 'group',
    id: child.id ?? child.repositoryId ?? null,
  }));
  return { crumbs, children };
}

// TODO(core-coder): DOM rendering. Render `crumbs` into #breadcrumbs and
// render `children` as one-level navigation links inside the view region.
export function renderBreadcrumbs(_rootElement, _trail) {
  // Scaffold only.
}
