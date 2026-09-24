package works.magrathea.git.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyValidationDiagnostic;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.application.RequestProfileBindingCommand;
import works.magrathea.git.governance.application.RequestProfileBindingUseCase;
import works.magrathea.git.governance.infrastructure.GovernanceGitRequestProfileBindingAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteRequestProfileBindingStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** Acceptance orchestration kept outside Cucumber glue for REQ-GOV-017. */
final class NextSchemaCompletenessAcceptanceHarness implements AutoCloseable {

    private static final String FAMILY = "magrathea:git-flow";
    private static final String ACTIVE_VERSION = "1.0.0";
    private static final String CANDIDATE_VERSION = "2.0.0";
    private static final String ACTOR = "authorized-governance-publisher";
    private static final String CANONICAL_PATH = "engineering/platform/road-runner";
    private static final String SECRET = "SUBMITTED-NEXT-SCHEMA-SECRET";

    private final StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
    private Path root;
    private SqliteNamespaceCatalogAdapter catalog;
    private SqliteRequestProfileBindingStore requestStore;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalFilesystemGovernanceProjectionStore projections;
    private PublishProfileVersionUseCase publication;
    private RequestProfileBindingUseCase requestBinding;
    private String repositoryId;
    private PublishedProfileVersion activeProfile;
    private RepositoryProfileBinding activeBinding;
    private Object catalogBefore;
    private int governanceCommitsBefore;
    private PolicyYamlValidation validation;
    private RuntimeException publicationFailure;
    private RuntimeException bindingFailure;

    void prepare() {
        try {
            root = Path.of("target", "req-gov-017", UUID.randomUUID().toString());
            Files.createDirectories(root);
            String jdbcUrl = "jdbc:sqlite:" + root.resolve("application.sqlite");
            catalog = new SqliteNamespaceCatalogAdapter(jdbcUrl, 2, 64);
            catalog.initialize().block();
            requestStore = new SqliteRequestProfileBindingStore(jdbcUrl, 2, 64);
            requestStore.initialize().block();
            governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
            projections = new LocalFilesystemGovernanceProjectionStore(root.resolve("projections"));
            publication = new PublishProfileVersionUseCase(validator, governanceGit);

            UUID id = UUID.randomUUID();
            repositoryId = id.toString();
            catalog.createGroup(new GroupRow(path("engineering"), null)).block();
            catalog.createGroup(new GroupRow(path("engineering/platform"), path("engineering"))).block();
            catalog.createGovernedRepositoryPending(
                    new RepositoryRow(id, path("engineering/platform"), "road-runner", path(CANONICAL_PATH)),
                    new GovernedRepositoryMetadataRow(
                            id, CANONICAL_PATH, FAMILY, "GOVERNANCE_BOOTSTRAP_PENDING"))
                    .block();
            activeProfile = publication.publish(new PublishProfileVersionCommand(
                    ACTOR, FAMILY, ACTIVE_VERSION, schemaV1Yaml())).block();
            activeBinding = governanceGit.create(new RepositoryProfileBinding(
                    repositoryId, 1, FAMILY, ACTIVE_VERSION, activeProfile.semanticHash())).block();
            new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
            requestStore.grantRequester(ACTOR, repositoryId).block();
            var authority = new GovernanceGitRequestProfileBindingAdapter(governanceGit);
            requestBinding = new RequestProfileBindingUseCase(
                    requestStore, authority, authority, requestStore, requestStore);
            catalogBefore = catalog.findGovernanceByCanonicalPath(CANONICAL_PATH).block();
            governanceCommitsBefore = governanceGit.commitCount().block();
        } catch (IOException failure) {
            throw new IllegalStateException("Unable to prepare REQ-GOV-017 acceptance harness", failure);
        }
    }

    void verifySchemaV1Boundary() {
        require(activeProfile != null, "published schema-v1 profile");
        requireEqual(activeProfile, governanceGit.resolve(FAMILY, ACTIVE_VERSION).block(),
                "unchanged schema-v1 profile");
        requireEqual(activeBinding, governanceGit.resolve(repositoryId).block(),
                "active schema-v1 binding");
    }

    void verifyExactRefValidation() {
        requireReason(validator.validate(nextSchemaWithProductionRef("main")).block(),
                PolicyRejectionReason.SCHEMA_SHAPE, "non-canonical production ref");
        requireReason(validator.validate(completeDisabledCandidate()
                        .replace("development: refs/heads/develop", "development: develop")).block(),
                PolicyRejectionReason.SCHEMA_SHAPE, "non-canonical development ref");
        requireReason(validator.validate(completeDisabledCandidate()
                        .replace("defaultBranch: develop", "defaultBranch: refs/heads/develop")).block(),
                PolicyRejectionReason.SCHEMA_SHAPE, "non-canonical default branch");
    }

    void verifyFirstPartyDefaultBranch(String branch) {
        requireEqual("develop", branch, "first-party default branch requirement");
        String candidate = completeDisabledCandidate().replace("any-family", FAMILY);
        require(candidate.contains("defaultBranch: " + branch),
                "first-party candidate default branch declaration");
        requireReasonCode(validator.validate(candidate).block(), "GOV-SCHEMA-UNSUPPORTED",
                "complete first-party next-schema normalization");
    }

    void verifyLifecycleOrder(DataTable expectedOrder) {
        requireEqual(
                List.of("feature", "release", "hotfix", "support"),
                expectedOrder.asMaps().stream().map(row -> row.get("lifecycle class")).toList(),
                "lifecycle schema order");
    }

    void verifyEnabledOperationChoices() {
        List<String> diagnostics = diagnosticsOf(validator.validate(featureStartMissingChoices()).block());
        requireEqual(List.of(
                "GOV-COMPLETE-002 lifecycles.feature.start.origin",
                "GOV-COMPLETE-002 lifecycles.feature.start.destination"),
                diagnostics,
                "enabled operation choice completeness");
    }

    void verifyDisabledCapabilityBoundary(String decisionCode) {
        requireEqual("GOV-CAPABILITY-DISABLED", decisionCode, "disabled capability decision code");
        requireEqual(
                List.of("GOV-COMPLETE-003 lifecycles.feature.start.origin"),
                diagnosticsOf(validator.validate(disabledFeatureWithChild()).block()),
                "disabled class child rejection");
    }

    void verifyGlobalCapabilityOrder(DataTable expectedOrder) {
        requireEqual(List.of(
                        "controlled disposable-ref rebuild",
                        "signed-tag trust",
                        "release and hotfix interaction",
                        "cross-repository integration",
                        "post-R1 family migration"),
                expectedOrder.asMaps().stream().map(row -> row.get("global capability")).toList(),
                "global capability schema order");
    }

    void verifyDisabledMigrationCompleteness() {
        PolicyYamlValidation complete = validator.validate(completeDisabledCandidate()).block();
        requireReasonCode(complete, "GOV-SCHEMA-UNSUPPORTED",
                "complete but unsupported next-schema candidate");
        requireEqual(List.of(), diagnosticsOf(complete), "disabled migration without edge");
    }

    void selectIncompleteCandidate() {
        validation = null;
        publicationFailure = null;
        bindingFailure = null;
    }

    void validateThroughAuthorizedPublicationBoundary() {
        String candidate = nextSchemaAllOmitted();
        validation = validator.validate(candidate).block();
        publicationFailure = expectRuntimeFailure(() -> publication.publish(new PublishProfileVersionCommand(
                ACTOR, FAMILY, CANDIDATE_VERSION, candidate)).block(), "incomplete publication");
        bindingFailure = expectRuntimeFailure(() -> requestBinding.request(new RequestProfileBindingCommand(
                ACTOR, CANONICAL_PATH, FAMILY, CANDIDATE_VERSION)).block(), "unpublished candidate binding");
    }

    void verifyCompleteDiagnosticCatalogue(DataTable diagnosticMeanings) {
        requireEqual(List.of(
                        "GOV-COMPLETE-001", "GOV-COMPLETE-002",
                        "GOV-COMPLETE-003", "GOV-COMPLETE-004"),
                diagnosticMeanings.asMaps().stream().map(row -> row.get("diagnostic")).toList(),
                "documented diagnostic codes");
        requireReasonCode(validation, "GOV-COMPLETE",
                "incomplete next-schema validation");
        requireEqual(EXPECTED_FORTY_EIGHT, diagnosticsOf(validation),
                "complete finite omission catalogue");
    }

    void verifyCanonicalDiagnosticOrder() {
        requireEqual(EXPECTED_FORTY_EIGHT, diagnosticsOf(validation), "canonical schema order");
    }

    void verifyDiagnosticTieOrder() {
        requireEqual(List.of(
                        "GOV-COMPLETE-004 lifecycles.feature",
                        "GOV-COMPLETE-004 capabilities.signedTagTrust"),
                diagnosticsOf(validator.validate(conflictingDecisions()).block()),
                "conflicting decision order");
    }

    void verifyDiagnosticResourceCap() {
        requireEqual(48, diagnosticsOf(validation).size(), "untruncated completeness diagnostics");
        require(diagnosticsOf(validation).size() < 64, "diagnostic resource cap headroom");
    }

    void verifySanitizedDiagnostics() {
        for (String diagnostic : diagnosticsOf(validation)) {
            require(diagnostic.matches("GOV-COMPLETE-00[1-4] [A-Za-z]+(?:[A-Za-z.]*)"),
                    "canonical diagnostic shape");
            require(!diagnostic.contains(SECRET), "diagnostic excludes submitted content");
        }
        requireReason(validator.validate(nextSchemaWithUnknownField()).block(),
                PolicyRejectionReason.UNKNOWN_FIELD, "next-schema unknown field");
        requireReason(validator.validate(nextSchemaWithDuplicateField()).block(),
                PolicyRejectionReason.DUPLICATE_KEY, "next-schema duplicate field");
    }

    void verifyFailClosedPersistenceBoundaries() {
        require(publicationFailure != null, "publication rejection");
        require(bindingFailure != null, "binding rejection");
        require(!publicationFailure.getMessage().contains(SECRET),
                "publication rejection excludes submitted content");
        require(publicationFailure.getMessage().contains("GOV-COMPLETE-001 refs.production"),
                "publication rejection exposes canonical completeness evidence");
        requireEqual(governanceCommitsBefore, governanceGit.commitCount().block(),
                "no immutable profile or binding commit");
        requireEqual(activeBinding, governanceGit.resolve(repositoryId).block(),
                "unchanged active binding");
        requireEqual(catalogBefore, catalog.findGovernanceByCanonicalPath(CANONICAL_PATH).block(),
                "unchanged SQLite catalog governance state");
        expectRuntimeFailure(() -> governanceGit.resolve(FAMILY, CANDIDATE_VERSION).block(),
                "absent Governance Git candidate");
        expectRuntimeFailure(() -> projections.resolveProjectedProfile(FAMILY, CANDIDATE_VERSION).block(),
                "absent stale projected candidate");
        new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
        expectRuntimeFailure(() -> projections.resolveProjectedProfile(FAMILY, CANDIDATE_VERSION).block(),
                "absent rebuilt projected candidate");
        requireEqual(activeBinding, projections.resolveProjectedBinding(repositoryId).block(),
                "unchanged rebuilt binding projection");
    }

    void verifyNoSchemaV1Reinterpretation() {
        requireEqual(activeProfile, governanceGit.resolve(FAMILY, ACTIVE_VERSION).block(),
                "schema-v1 authority after rejection");
        requireReasonCode(validator.validate(completeDisabledCandidate()).block(),
                "GOV-SCHEMA-UNSUPPORTED",
                "no fabricated next-schema semantic compiler");
    }

    @Override
    public void close() {
        if (projections != null) {
            projections.close();
        }
        if (requestStore != null) {
            requestStore.close();
        }
        if (catalog != null) {
            catalog.close();
        }
        if (governanceGit != null) {
            governanceGit.close();
        }
    }

    private static List<String> diagnosticsOf(PolicyYamlValidation outcome) {
        if (!(outcome instanceof PolicyYamlValidation.Rejected rejected)) {
            throw new AssertionError("Expected rejected next-schema candidate but was: " + outcome);
        }
        return rejected.diagnostics().stream()
                .map(PolicyValidationDiagnostic::canonicalForm)
                .toList();
    }

    private static void requireReason(
            PolicyYamlValidation outcome,
            PolicyRejectionReason expected,
            String description) {
        if (!(outcome instanceof PolicyYamlValidation.Rejected rejected)) {
            throw new AssertionError("Expected rejection for " + description + " but was: " + outcome);
        }
        requireEqual(expected, rejected.reason(), description + " reason");
    }

    private static void requireReasonCode(
            PolicyYamlValidation outcome,
            String expectedCode,
            String description) {
        if (!(outcome instanceof PolicyYamlValidation.Rejected rejected)) {
            throw new AssertionError("Expected rejection for " + description + " but was: " + outcome);
        }
        requireEqual(expectedCode, rejected.reason().code(), description + " reason code");
    }

    private static RuntimeException expectRuntimeFailure(Runnable action, String description) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            return expected;
        }
        throw new AssertionError("Expected failure for " + description);
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static String schemaV1Yaml() {
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: Git Flow
                  family: magrathea:git-flow
                  version: 1.0.0
                policy:
                  rules:
                    - effect: allow
                      matcher: main
                    - effect: allow
                      matcher: develop
                """;
    }

    private static String nextSchemaAllOmitted() {
        return """
                apiVersion: magrathea.repository-governance.policy/v2
                kind: RepositoryPolicy
                metadata:
                  name: Git Flow Next %s
                  family: magrathea:git-flow
                  version: 2.0.0
                policy:
                  refs: {}
                  lifecycles:
                    feature:
                      decision: ENABLED
                      start: {decision: ENABLED}
                      finish: {decision: ENABLED}
                      abandon: {decision: ENABLED}
                    release:
                      decision: ENABLED
                      start: {decision: ENABLED}
                      finish: {decision: ENABLED}
                      abandon: {decision: ENABLED}
                    hotfix:
                      decision: ENABLED
                      start: {decision: ENABLED}
                      finish: {decision: ENABLED}
                      abandon: {decision: ENABLED}
                    support:
                      decision: ENABLED
                      start: {decision: ENABLED}
                      finish: {decision: ENABLED}
                      abandon: {decision: ENABLED}
                  capabilities: {}
                """.formatted(SECRET);
    }

    private static String nextSchemaWithProductionRef(String productionRef) {
        return completeDisabledCandidate().replace("production: refs/heads/main", "production: " + productionRef);
    }

    private static String featureStartMissingChoices() {
        return completeDisabledCandidate().replace(
                "feature: {decision: DISABLED}",
                """
                feature:
                      decision: ENABLED
                      start: {decision: ENABLED}
                      finish: {decision: DISABLED}
                      abandon: {decision: DISABLED}""");
    }

    private static String disabledFeatureWithChild() {
        return completeDisabledCandidate().replace(
                "feature: {decision: DISABLED}",
                """
                feature:
                      decision: DISABLED
                      start: {origin: refs/heads/develop}""");
    }

    private static String conflictingDecisions() {
        return completeDisabledCandidate()
                .replace("feature: {decision: DISABLED}", "feature: {decision: [ENABLED, DISABLED]}")
                .replace("signedTagTrust: UNSIGNED", "signedTagTrust: [UNSIGNED, SIGNED_REQUIRED]");
    }

    private static String nextSchemaWithUnknownField() {
        return completeDisabledCandidate().replace(
                "capabilities:", "capabilities:\n    submittedSecret: " + SECRET);
    }

    private static String nextSchemaWithDuplicateField() {
        return completeDisabledCandidate().replace(
                "production: refs/heads/main",
                "production: refs/heads/main\n    production: refs/heads/" + SECRET);
    }

    private static String completeDisabledCandidate() {
        return """
                apiVersion: magrathea.repository-governance.policy/v2
                kind: RepositoryPolicy
                metadata:
                  name: Generic Complete Next Schema
                  family: any-family
                  version: 2.0.0
                policy:
                  refs:
                    production: refs/heads/main
                    development: refs/heads/develop
                    defaultBranch: develop
                  lifecycles:
                    feature: {decision: DISABLED}
                    release: {decision: DISABLED}
                    hotfix: {decision: DISABLED}
                    support: {decision: DISABLED}
                  capabilities:
                    disposableRebuild: DISABLED
                    signedTagTrust: UNSIGNED
                    releaseHotfixInteraction: BLOCK_WHILE_RELEASE_ACTIVE
                    crossRepositoryIntegration: DISABLED
                    migration: {decision: DISABLED}
                """;
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static final List<String> EXPECTED_FORTY_EIGHT = List.of(
            "GOV-COMPLETE-001 refs.production",
            "GOV-COMPLETE-001 refs.development",
            "GOV-COMPLETE-001 refs.defaultBranch",
            "GOV-COMPLETE-002 lifecycles.feature.start.origin",
            "GOV-COMPLETE-002 lifecycles.feature.start.destination",
            "GOV-COMPLETE-002 lifecycles.feature.finish.origin",
            "GOV-COMPLETE-002 lifecycles.feature.finish.target",
            "GOV-COMPLETE-002 lifecycles.feature.finish.preconditions",
            "GOV-COMPLETE-002 lifecycles.feature.finish.topology",
            "GOV-COMPLETE-002 lifecycles.feature.finish.disposition",
            "GOV-COMPLETE-002 lifecycles.feature.finish.crossRepository",
            "GOV-COMPLETE-002 lifecycles.feature.abandon.disposition",
            "GOV-COMPLETE-002 lifecycles.release.start.origin",
            "GOV-COMPLETE-002 lifecycles.release.start.destination",
            "GOV-COMPLETE-002 lifecycles.release.finish.origin",
            "GOV-COMPLETE-002 lifecycles.release.finish.target",
            "GOV-COMPLETE-002 lifecycles.release.finish.preconditions",
            "GOV-COMPLETE-002 lifecycles.release.finish.topology",
            "GOV-COMPLETE-002 lifecycles.release.finish.disposition",
            "GOV-COMPLETE-002 lifecycles.release.finish.tagTrust",
            "GOV-COMPLETE-002 lifecycles.release.finish.interaction",
            "GOV-COMPLETE-002 lifecycles.release.abandon.disposition",
            "GOV-COMPLETE-002 lifecycles.hotfix.start.origin",
            "GOV-COMPLETE-002 lifecycles.hotfix.start.destination",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.origin",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.target",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.preconditions",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.topology",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.disposition",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.tagTrust",
            "GOV-COMPLETE-002 lifecycles.hotfix.finish.interaction",
            "GOV-COMPLETE-002 lifecycles.hotfix.abandon.disposition",
            "GOV-COMPLETE-002 lifecycles.support.start.origin",
            "GOV-COMPLETE-002 lifecycles.support.start.destination",
            "GOV-COMPLETE-002 lifecycles.support.start.tagTrust",
            "GOV-COMPLETE-002 lifecycles.support.finish.origin",
            "GOV-COMPLETE-002 lifecycles.support.finish.target",
            "GOV-COMPLETE-002 lifecycles.support.finish.preconditions",
            "GOV-COMPLETE-002 lifecycles.support.finish.topology",
            "GOV-COMPLETE-002 lifecycles.support.finish.disposition",
            "GOV-COMPLETE-002 lifecycles.support.finish.tagTrust",
            "GOV-COMPLETE-002 lifecycles.support.finish.crossRepository",
            "GOV-COMPLETE-002 lifecycles.support.abandon.disposition",
            "GOV-COMPLETE-001 capabilities.disposableRebuild",
            "GOV-COMPLETE-001 capabilities.signedTagTrust",
            "GOV-COMPLETE-001 capabilities.releaseHotfixInteraction",
            "GOV-COMPLETE-001 capabilities.crossRepositoryIntegration",
            "GOV-COMPLETE-001 capabilities.migration");
}
