export function renderRepositoriesView({ region, state, router }) {
  const repos = state.representation?.repositories ?? [];
  const parentCrumb = state.breadcrumbs?.[state.breadcrumbs.length - 2] ?? null;
  const note = state.offline
    ? (state.sample
      ? '<p class="offline-note">Sample data (API offline) — REQ-WEB-020 is @not-implemented; connect the backend for live data.</p>'
      : '<p class="offline-note">API offline — connect the backend to load live data.</p>')
    : '';
  const crumbs = state.breadcrumbs
    .map((c, i) => `<a href="${c.href}" data-crumb="${i}" class="crumb">${c.title}</a>`)
    .join(' / ');
  const groupsTab = parentCrumb
    ? `<button class="tab groups-tab" data-href="${parentCrumb.href}" data-title="${parentCrumb.title}">Groups</button>`
    : '';
  const items = repos
    .map((repo) => `<li><span class="repo-name">📦 ${repo.name}</span><span class="vanilla-tag">VANILLA</span></li>`)
    .join('');
  region.innerHTML = `${note}
    <nav class="tabs">${groupsTab}<span class="tab active">Repositories</span></nav>
    <nav class="breadcrumbs">${crumbs}</nav>
    <h1>${state.title}</h1>
    <ul class="repositories">${items}</ul>
  `;
  region.querySelectorAll('.groups-tab').forEach((button) => {
    button.addEventListener('click', async () => {
      await router.goGroup(button.dataset.href, button.dataset.title, state.breadcrumbs.slice(0, -1));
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
