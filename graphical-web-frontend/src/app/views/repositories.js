// views/repositories.js — render repository info for the live backend model.
//
// The live backend denies repository detail (403 READ_REPOSITORY), so the
// preview renders the repository item already present in the group listing
// (name + canonicalPath) without fetching a denied detail representation.
export function renderRepositoriesView(state, { region }) {
  region.innerHTML = '';

  const repository = state.representation ?? {};
  const heading = document.createElement('h2');
  heading.textContent = repository.name ?? 'Repository';
  region.append(heading);

  const card = document.createElement('div');
  card.className = 'repo-card';
  card.textContent = repository.canonicalPath ?? repository.name ?? 'Repository';
  region.append(card);

  const note = document.createElement('p');
  note.className = 'offline-note';
  note.textContent = 'Repository detail is not available in this preview (the backend denies it).';
  region.append(note);
}
