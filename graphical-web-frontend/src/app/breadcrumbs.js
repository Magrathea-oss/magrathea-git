export function renderBreadcrumbs(region, trail) {
  region.innerHTML = trail.map((crumb, i) => {
    const label = crumb.title ?? 'Groups';
    const isLast = i === trail.length - 1;
    return isLast
      ? `<span class="crumb current">${label}</span>`
      : `<button class="crumb" data-href="${encodeURI(crumb.href ?? '')}">${label}</button>`;
  }).join(' / ');
}
