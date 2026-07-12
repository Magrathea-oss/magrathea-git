import type {
  PolicyCatalog,
  PolicySelectionState,
  PreviewFreshnessBasis,
  PreviewFreshnessDimension,
  ProfileIdentity,
} from './contracts';

export function initialPolicySelectionState(
  catalog: PolicyCatalog,
): PolicySelectionState {
  return {
    kind: 'unselected',
    catalogRevision: catalog.revision,
  };
}

export function profilesAreIdentical(
  left: ProfileIdentity,
  right: ProfileIdentity,
): boolean {
  return (
    left.family === right.family &&
    left.version === right.version &&
    left.semanticHash === right.semanticHash
  );
}

export function selectExactCatalogEntry(
  state: PolicySelectionState,
  catalog: PolicyCatalog,
  identity: ProfileIdentity,
  basis: PreviewFreshnessBasis,
): PolicySelectionState {
  const entry = catalog.entries.find((candidate) =>
    profilesAreIdentical(candidate.identity, identity),
  );

  if (entry === undefined) {
    return state;
  }

  return {
    kind: 'selected',
    catalogRevision: catalog.revision,
    entry,
    preview: {
      kind: 'requested',
      profile: entry.identity,
      freshness: {
        kind: 'current',
        basis: { ...basis, catalogRevision: catalog.revision },
      },
      effects: {
        createsRepository: false,
        bindsProfile: false,
        makesRepositoryWritable: false,
      },
    },
  };
}

const freshnessDimensions = [
  ['catalogRevision', 'catalog'],
  ['refsRevision', 'refs'],
  ['pullRequestsRevision', 'pull-requests'],
  ['permissionsRevision', 'permissions'],
  ['policyFactsRevision', 'policy-facts'],
] as const satisfies readonly (readonly [
  keyof PreviewFreshnessBasis,
  PreviewFreshnessDimension,
])[];

export function changedPreviewDimensions(
  previous: PreviewFreshnessBasis,
  current: PreviewFreshnessBasis,
): readonly PreviewFreshnessDimension[] {
  return freshnessDimensions.flatMap(([revision, dimension]) =>
    previous[revision] === current[revision] ? [] : [dimension],
  );
}

export function invalidatePreviewWhenBasisChanges(
  state: PolicySelectionState,
  currentBasis: PreviewFreshnessBasis,
): PolicySelectionState {
  if (state.kind === 'unselected') {
    return state;
  }

  const changed = changedPreviewDimensions(
    state.preview.freshness.basis,
    currentBasis,
  );
  if (changed.length === 0) {
    return state;
  }

  return {
    ...state,
    preview: {
      ...state.preview,
      freshness: {
        kind: 'stale',
        basis: state.preview.freshness.basis,
        changed,
      },
    },
  };
}

export function hasExactSelection(
  state: PolicySelectionState,
): state is Extract<PolicySelectionState, { readonly kind: 'selected' }> {
  return state.kind === 'selected';
}

export function isPreviewCurrent(state: PolicySelectionState): boolean {
  return (
    state.kind === 'selected' && state.preview.freshness.kind === 'current'
  );
}
