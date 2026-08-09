// vanilla-render-guard.js — for "VANILLA" repositories the UI renders NO
// Governance, Policy, or pull-request affordance links, even if the HAL
// representation advertises them.

const GUARDED_RELS = new Set(['governance', 'policy', 'pull-request', 'pull-requests']);

export function isVanillaRepository(representation) {
  const kind = representation?.kind ?? representation?.repositoryKind ?? representation?.name ?? '';
  return /VANILLA/i.test(kind);
}

export function stripVanillaGovernanceLinks(representation) {
  if (!isVanillaRepository(representation)) {
    return representation;
  }
  const links = representation?._links;
  if (!links) {
    return representation;
  }
  const filtered = { ...representation };
  filtered._links = Object.fromEntries(
    Object.entries(links).filter(([rel]) => !GUARDED_RELS.has(rel)),
  );
  return filtered;
}

export function renderGuardedLinks(representation) {
  const links = stripVanillaGovernanceLinks(representation)?._links ?? {};
  const allowed = Object.entries(links).filter(([rel]) => !GUARDED_RELS.has(rel));
  if (allowed.length === 0) {
    return '<p class="muted">No actions available for this repository.</p>';
  }
  return allowed
    .map(([rel, link]) => `<a href="${encodeURI(link?.href ?? '')}" data-rel="${rel}">${rel}</a>`)
    .join(' ');
}
