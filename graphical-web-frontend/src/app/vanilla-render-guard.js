// Render guard for repository links (REQ-WEB-020 / VANILLA repositories).
//
// A "VANILLA" repository exposes no Governance, Policy, or pull-request
// affordances in the graphical web. This guard drops those relation links
// before the view renders them so the UI never suggests actions VANILLA
// repositories cannot perform.

export const VANILLA_GUARDED_RELS = new Set([
  'governance',
  'policy',
  'pull-request',
  'pull-requests',
  'create-pull-request',
]);

export function isVanillaRepository(representation) {
  const kind = representation?.repositoryKind ?? representation?.kind ?? null;
  return kind === 'VANILLA' || kind === 'vanilla';
}

export function filterLinkRelsForRepository(repository, rels = []) {
  if (!isVanillaRepository(repository)) {
    return rels;
  }
  return rels.filter((rel) => !VANILLA_GUARDED_RELS.has(rel));
}

// TODO(core-coder): render-time guard. Apply filterLinkRelsForRepository to
// every repository link the views render; keep non-VANILLA rels untouched.
export function guardRepositoryRendering(_repository, _links) {
  // Scaffold only.
}
