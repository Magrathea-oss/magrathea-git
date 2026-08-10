import { isVanillaRepository, stripVanillaGovernanceLinks, renderGuardedLinks } from '../vanilla-render-guard.js';

export function renderRepositoriesView({ region, state }) {
  const repos = state.representation?.repositories ?? state.representation?.children?.repositories ?? [];
  region.innerHTML = `${state.offline ? (state.sample ? '<p class="offline-note">Sample data (API offline) — REQ-WEB-020 is @not-implemented; connect the backend for live data.</p>' : '<p class="offline-note">API offline — connect the backend to load live data.</p>') : ''}<ul class="repositories">${
    repos.map((repo) => {
      const guarded = stripVanillaGovernanceLinks(repo);
      return `<li>
        <span class="repo-name">${repo.name ?? 'Repository'}</span>
        <span class="repo-links">${renderGuardedLinks(guarded)}</span>
        ${isVanillaRepository(repo) ? '<span class="vanilla-tag">VANILLA</span>' : ''}
      </li>`;
    }).join('')
  }</ul>`;
}
