import { branchInventoryTemplateSuffix } from './repository-revisions.js';

function branchInventoryLocation(state) {
  const { route, branchInventory, code, representation } = state ?? {};
  const template = code?.branches;
  const page = branchInventory?.representation;
  if (!['repository-branches', 'repository-settings'].includes(route?.kind) || representation?.repositoryId !== route.repositoryId
    || page?.repositoryId !== route.repositoryId || typeof template !== 'string') return null;
  const suffix = branchInventoryTemplateSuffix(template);
  if (!suffix) return null;
  return { base: template.slice(0, -suffix.length), page };
}

function branchResource(state, relation, parameters) {
  const location = branchInventoryLocation(state);
  if (!location) return null;
  const { base, page } = location;
  const offered = name => page._links?.['urn:magrathea-git:rel:' + name]?.href;
  if (offered(relation) === base + parameters) return { href: offered(relation), names: null };
  const governed = offered('governed-' + relation);
  const names = page.permittedBranchNames;
  if (governed !== base + '/governed' + parameters || !Array.isArray(names) || !names.length
    || !names.every(name => typeof name === 'string' && name.length > 0 && name.length <= 255)) return null;
  return { href: governed, names: new Set(names) };
}

export function defaultBranchChangeResource(state) {
  const location = branchInventoryLocation(state);
  if (!location?.base.endsWith('/branches')) return null;
  const href = location.page._links?.['urn:magrathea-git:rel:change-default-branch']?.href;
  return href === location.base.slice(0, -'/branches'.length) + '/settings/default-branch' ? href : null;
}

export function repositorySettingsAvailable(state) {
  const policy = branchInventoryLocation(state)?.page.branchPolicy;
  return Boolean(defaultBranchChangeResource(state)) || ['profile-applied', 'unavailable'].includes(policy);
}

export function branchCreationResource(state) {
  if (state?.route?.kind !== 'repository-branches') return null;
  return branchResource(state, 'create-branch', '');
}

export function branchDeletionResource(state) {
  if (state?.route?.kind !== 'repository-branches') return null;
  return branchDeletionOffer(state);
}

export function branchDeletionOffer(state) {
  return branchResource(state, 'delete-merged-branch', '{?ref,expectedObjectId,defaultRef,expectedDefaultObjectId}');
}

export function canDeleteMergedBranch(branch, main, resource) {
  return !!resource && !!main?.fullCommitOid && branch.ref !== main.fullRefName
    && branch.divergence?.status === 'exact' && branch.divergence.ahead === 0
    && (!resource.names || resource.names.has(branch.ref.slice('refs/heads/'.length)));
}
