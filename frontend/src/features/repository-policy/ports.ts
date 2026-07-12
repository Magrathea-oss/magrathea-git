import type {
  ConformanceReportSummary,
  LocalProfilePreviewRequest,
  PolicyBindingHistoryEntry,
  PolicyCatalog,
  PolicyDecisionAuditEntry,
  ProfilePreviewSummary,
  UpgradePreviewSummary,
} from './contracts';

export interface PolicyCatalogQuery {
  readonly repositoryId: string;
}

export interface UpgradePreviewQuery {
  readonly repositoryPath: string;
  readonly candidateSemanticHash: string;
}

export interface ConformanceReportQuery {
  readonly repositoryPath: string;
  readonly profileSemanticHash: string;
}

export interface PolicyHistoryQuery {
  readonly repositoryPath: string;
}

/** Inbound core port; adapters decide how authorization-filtered data is obtained. */
export interface PolicyCatalogPort {
  loadVisibleCatalog(query: PolicyCatalogQuery): Promise<PolicyCatalog>;
}

/** Inbound core port; this contract does not prescribe HTTP, fetch, or any runtime. */
export interface PolicyPreviewPort {
  loadProfilePreview(
    request: LocalProfilePreviewRequest,
  ): Promise<ProfilePreviewSummary>;
  loadUpgradePreview(
    query: UpgradePreviewQuery,
  ): Promise<UpgradePreviewSummary>;
  loadConformanceReport(
    query: ConformanceReportQuery,
  ): Promise<ConformanceReportSummary>;
}

export interface PolicyHistoryPort {
  loadBindingHistory(
    query: PolicyHistoryQuery,
  ): Promise<readonly PolicyBindingHistoryEntry[]>;
  loadDecisionAudit(
    query: PolicyHistoryQuery,
  ): Promise<readonly PolicyDecisionAuditEntry[]>;
}
