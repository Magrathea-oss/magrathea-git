export interface ProfileIdentity {
  readonly family: string;
  readonly version: string;
  readonly semanticHash: string;
}

export interface ProvenanceSummary {
  readonly publisher: string;
  readonly sourceRevision: string;
  readonly contentHash: string;
}

export type CompatibilityStatus = 'compatible' | 'incompatible' | 'unknown';

export interface VersionCompatibility {
  readonly required: string;
  readonly status: CompatibilityStatus;
}

export interface CompatibilitySummary {
  readonly schema: VersionCompatibility;
  readonly compiler: VersionCompatibility;
}

export interface BootstrapSummary {
  readonly required: boolean;
  readonly requiredRefs: readonly string[];
  readonly atomicRefCreationRequired: boolean;
  readonly verificationRequiredBeforeWritability: true;
}

export interface PolicyCatalogEntry {
  readonly identity: ProfileIdentity;
  readonly displayName: string;
  readonly summary: string;
  readonly provenance: ProvenanceSummary;
  readonly compatibility: CompatibilitySummary;
  readonly bootstrap: BootstrapSummary;
  readonly familyPermanence: 'permanent-for-repository-in-r1';
}

export interface PolicyCatalog {
  readonly revision: string;
  /** Entries remain in the authorization-filtered order supplied by the catalog. */
  readonly entries: readonly PolicyCatalogEntry[];
}

export interface PreviewFreshnessBasis {
  readonly catalogRevision: string;
  readonly refsRevision: string;
  readonly pullRequestsRevision: string;
  readonly permissionsRevision: string;
  readonly policyFactsRevision: string;
}

export type PreviewFreshnessDimension =
  'catalog' | 'refs' | 'pull-requests' | 'permissions' | 'policy-facts';

export type PreviewFreshness =
  | {
      readonly kind: 'current';
      readonly basis: PreviewFreshnessBasis;
    }
  | {
      readonly kind: 'stale';
      readonly basis: PreviewFreshnessBasis;
      readonly changed: readonly PreviewFreshnessDimension[];
    };

/**
 * A local view intent. Its literal false effects prevent this state from being
 * mistaken for repository creation, profile binding, or a writability result.
 */
export interface LocalProfilePreviewRequest {
  readonly kind: 'requested';
  readonly profile: ProfileIdentity;
  readonly freshness: PreviewFreshness;
  readonly effects: {
    readonly createsRepository: false;
    readonly bindsProfile: false;
    readonly makesRepositoryWritable: false;
  };
}

export type PolicySelectionState =
  | {
      readonly kind: 'unselected';
      readonly catalogRevision: string;
    }
  | {
      readonly kind: 'selected';
      readonly catalogRevision: string;
      readonly entry: PolicyCatalogEntry;
      readonly preview: LocalProfilePreviewRequest;
    };

export interface RefTopologyPreview {
  readonly productionRef: string;
  readonly developmentRef: string | null;
  readonly initialRefs: readonly string[];
}

export interface ProfilePreviewSummary {
  readonly identity: ProfileIdentity;
  readonly topology: RefTopologyPreview;
  readonly provenance: ProvenanceSummary;
  readonly compatibility: CompatibilitySummary;
  readonly bootstrap: BootstrapSummary;
  readonly freshness: PreviewFreshness;
}

export type SemanticChangeCategory =
  'protections' | 'gates' | 'lifecycle-effects' | 'current-work-impact';

export interface SemanticChangeSummary {
  readonly category: SemanticChangeCategory;
  readonly description: string;
}

export interface UpgradePreviewSummary {
  readonly source: ProfileIdentity;
  readonly candidate: ProfileIdentity;
  readonly changes: readonly SemanticChangeSummary[];
  readonly candidateHashAcknowledged: boolean;
  readonly semanticDiffAcknowledged: boolean;
  readonly freshness: PreviewFreshness;
}

export interface ConformanceViolationSummary {
  readonly code: string;
  readonly description: string;
  readonly remediation: string;
}

export interface ConformanceReportSummary {
  readonly evaluatedProfileHash: string;
  readonly repositorySnapshot: string;
  readonly violations: readonly ConformanceViolationSummary[];
  readonly freshness: PreviewFreshness;
}

export interface PolicyBindingHistoryEntry {
  readonly profile: ProfileIdentity;
  readonly bindingRevision: string;
  readonly actor: string;
  readonly reason: string;
  readonly outcome: string;
}

export interface PolicyDecisionAuditEntry {
  readonly profile: ProfileIdentity;
  readonly oldObjectId: string | null;
  readonly newObjectId: string | null;
  readonly outcome: string;
}

export interface RollbackProposal {
  readonly kind: 'new-same-family-binding-revision';
  readonly current: ProfileIdentity;
  readonly target: ProfileIdentity;
}
