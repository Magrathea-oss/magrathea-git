export function renderGroupsView({ region, state, router }) {
  const childrenGroups = state.representation?._links?.['child-groups']
    ?? state.representation?._links?.groups ?? [];
  const childReposHref = state.representation?._links?.repositories?.href;
  const groupsCount = state.representation?._counts?.groups ?? childrenGroups.length ?? 0;
  const reposCount = state.representation?._counts?.repositories ?? 0;
  const note = state.offline
    ? (state.sample
      ? '<p class="offline-note">Sample data (API offline) — REQ-WEB-020 is @not-implemented; connect the backend for live data.</p>'
      : '<p class="offline-note">API offline — connect the backend to load live data.</p>')
    : '';
  const crumbs = state.breadcrumbs
    .map((c, i) => `<a href="${c.href}" data-crumb="${i}" class="crumb">${c.title}</a>`)
    .join(' / ');
  const children = childrenGroups
    .map((g) => `<li><button class="child-link" data-href="${g.href}" data-title="${g.title}">📁 ${g.title}</button></li>`)
    .join('');
  const reposTab = childReposHref
    ? `<button class="tab repositories-tab" data-href="${childReposHref}">Repositories</button>`
    : '';
  region.innerHTML = `${note}
    <nav class="tabs"><span class="tab active">Groups</span>${reposTab}</nav>
    <nav class="breadcrumbs">${crumbs}</nav>
    <h1>${state.title}</h1>
    <p class="counts">${groupsCount} group${groupsCount === 1 ? '' : 's'} · ${reposCount} repositor${reposCount === 1 ? 'y' : 'ies'}</p>
    <ul class="children">${children}</ul>
  `;
  region.querySelectorAll('.child-link').forEach((button) => {
    button.addEventListener('click', async () => {
      await router.goGroup(button.dataset.href, button.dataset.title, state.breadcrumbs);
    });
  });
  region.querySelectorAll('.repositories-tab').forEach((button) => {
    button.addEventListener('click', async () => {
      await router.goRepository(button.dataset.href, 'Repositories', state.breadcrumbs);
    });
  });
  region.querySelectorAll('.crumb').forEach((a) => {
    a.addEventListener('click', async (event) => {
      event.preventDefault();
      const href = a.getAttribute('href');
      if (href && href !== state.href) {
        await router.goGroup(href, a.textContent, state.breadcrumbs.slice(0, Number(a.dataset.crumb)));
      }
    });
  });
}
