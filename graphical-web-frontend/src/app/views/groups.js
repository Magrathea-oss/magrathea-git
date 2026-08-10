// views/groups.js — render the groups view for the live backend model.
//
// LIVE MODEL:
//   Home  -> state.representation.groups    (root groups, inline)
//   Group -> state.representation.children  (subgroups, inline)
//           state.repositories.repositories (repositories, separate listing)
//
// Repository detail is denied by the backend (403 READ_REPOSITORY), so repo
// cards show name + canonicalPath only and do NOT navigate to a detail page.
export function renderGroupsView({ state, region, router }) {
  region.innerHTML = '';

  const representation = state.representation ?? {};
  const rootGroups = representation.groups ?? [];
  const children = representation.children ?? [];
  const repos = state.repositories?.repositories ?? [];
  const isHome = rootGroups.length > 0;

  const heading = document.createElement('h2');
  heading.textContent = isHome ? 'Groups' : 'Group';
  region.append(heading);

  const list = document.createElement('div');
  list.className = 'group-list';

  if (isHome) {
    rootGroups.forEach((group) => {
      const card = document.createElement('button');
      card.className = 'group-card';
      card.dataset.href = group._links?.self?.href ?? '';
      card.textContent = group.route ?? group.slug ?? 'Group';
      card.addEventListener('click', () => {
        if (card.dataset.href) {
          router.goGroup(card.dataset.href, group.route ?? group.slug ?? 'Group');
        }
      });
      list.append(card);
    });
  } else {
    children.forEach((child) => {
      const card = document.createElement('button');
      card.className = 'group-card';
      card.dataset.href = child._links?.self?.href ?? '';
      card.textContent = child.route ?? child.slug ?? 'Group';
      card.addEventListener('click', () => {
        if (card.dataset.href) {
          router.goGroup(card.dataset.href, child.route ?? child.slug ?? 'Group');
        }
      });
      list.append(card);
    });
  }

  const reposHeading = document.createElement('h3');
  reposHeading.textContent = 'Repositories';
  list.append(reposHeading);

  if (repos.length === 0) {
    const empty = document.createElement('p');
    empty.className = 'empty';
    empty.textContent = 'No repositories';
    list.append(empty);
  } else {
    repos.forEach((repo) => {
      const card = document.createElement('div');
      card.className = 'repo-card';
      card.textContent = repo.canonicalPath ?? repo.name ?? 'Repository';
      list.append(card);
    });
  }

  region.append(list);
}
