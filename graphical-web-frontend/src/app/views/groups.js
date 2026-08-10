export function renderGroupsView({ region, state, router }) {
  const childrenGroups = state.representation?._links?.['child-groups']
    ?? state.representation?.children?.groups ?? [];
  const reposHref = state.representation?._links?.repositories?.href;
  const rows = [
    ...childrenGroups.map((g) => ({ title: g.title ?? g.name ?? 'Group', href: g.href ?? g })),
    ...(reposHref ? [{ title: 'Repositories', href: reposHref }] : []),
  ];
  region.innerHTML = `${state.offline ? (state.sample ? '<p class="offline-note">Sample data (API offline) — REQ-WEB-020 is @not-implemented; connect the backend for live data.</p>' : '<p class="offline-note">API offline — connect the backend to load live data.</p>') : ''}<ul class="children">${
    rows.map((row) => `<li><button class="child-link" data-href="${encodeURI(row.href ?? '')}">${row.title}</button></li>`).join('')
  }</ul>`;
  region.querySelectorAll('.child-link').forEach((button) => {
    button.addEventListener('click', async () => {
      const href = decodeURI(button.dataset.href);
      const title = button.textContent.trim();
      if (title === 'Repositories') {
        await router.goRepository(href, title, state.breadcrumbs);
      } else {
        await router.goGroup(href, title, state.breadcrumbs);
      }
    });
  });
}
