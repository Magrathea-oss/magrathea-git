package works.magrathea.git.reqrepo006.acceptance;

import io.cucumber.datatable.DataTable;

/** Scenario state boundary for REQ-REPO-006 repository reference discovery. */
final class RepositoryRefDiscoveryAcceptanceHarness implements AutoCloseable {

    private static final String PRODUCTION_JOURNEY =
            "works.magrathea.git.reqrepo006.acceptance.RepositoryRefDiscoveryProductionJourney";

    private final Journey journey = loadProductionJourney();
    private String canonicalRoute;
    private String repositoryId;

    void resolveCanonicalRoute(String canonicalRoute, String repositoryId) {
        this.canonicalRoute = canonicalRoute;
        this.repositoryId = repositoryId;
        journey.resolveCanonicalRoute(canonicalRoute, repositoryId);
    }

    void allowCurrentRead(String permission, String principalId) {
        journey.allowCurrentRead(permission, principalId, repositoryId);
    }

    void addressManagedReftableRepository(String profile) {
        journey.addressManagedReftableRepository(repositoryId, profile);
    }

    void configureProfileCeilings(DataTable ceilings) {
        journey.configureProfileCeilings(ceilings);
    }

    void recordObjectLabels(String labels) {
        journey.recordObjectLabels(labels);
    }

    void establishAuthoritativeRefState(DataTable referenceState) {
        journey.establishAuthoritativeRefState(referenceState);
    }

    void requestSnapshot(String principalId, String canonicalRoute, DataTable windows) {
        journey.requestSnapshot(principalId, canonicalRoute, windows);
    }

    void requireAuthorizationBeforeGit(String permission, String repositoryId) {
        journey.requireAuthorizationBeforeGit(permission, canonicalRoute, repositoryId);
    }

    void requireUuidOnlyPort() {
        journey.requireUuidOnlyPort();
    }

    void requireNoNamespaceFactsInHostedStorage() {
        journey.requireNoNamespaceFactsInHostedStorage();
    }

    void requireOneImmutableMonoSnapshot() {
        journey.requireOneImmutableMonoSnapshot();
    }

    void requireDefaultBranch(String exactRef, String head, String rejectedHardcode) {
        journey.requireDefaultBranch(exactRef, head, rejectedHardcode);
    }

    void requireBranchWindow(DataTable expected) {
        journey.requireBranchWindow(expected);
    }

    void requireBranchHasMore() {
        journey.requireBranchHasMore();
    }

    void requireTagWindow(DataTable expected) {
        journey.requireTagWindow(expected);
    }

    void requireTagComplete() {
        journey.requireTagComplete();
    }

    void requireFullObjectIds() {
        journey.requireFullObjectIds();
    }

    void requireNoTotals() {
        journey.requireNoTotals();
    }

    void requireCaptureAndRecapture() {
        journey.requireCaptureAndRecapture();
    }

    void requireMatchingCaptures() {
        journey.requireMatchingCaptures();
    }

    void requireResourcesClosedBeforeEmission() {
        journey.requireResourcesClosedBeforeEmission();
    }

    void requireDiscoveryDoesNotMutateGit() {
        journey.requireDiscoveryDoesNotMutateGit();
    }

    void requireIndependentRejectMatrix(DataTable rejectedConditions) {
        journey.requireIndependentRejectMatrix(rejectedConditions);
    }

    void requireOwnerTamperCaveat() {
        journey.requireOwnerTamperCaveat();
    }

    void requireExcludedCapabilities() {
        journey.requireExcludedCapabilities();
    }

    @Override
    public void close() {
        journey.close();
    }

    private static Journey loadProductionJourney() {
        try {
            return (Journey) Class.forName(PRODUCTION_JOURNEY)
                    .getDeclaredConstructor()
                    .newInstance();
        } catch (ClassNotFoundException missingProductionSlice) {
            return new Journey() { };
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(
                    "Cannot start repository ref discovery acceptance journey", failure);
        }
    }

    interface Journey extends AutoCloseable {
        default void resolveCanonicalRoute(String canonicalRoute, String repositoryId) { }
        default void allowCurrentRead(
                String permission,
                String principalId,
                String repositoryId) { }
        default void addressManagedReftableRepository(String repositoryId, String profile) { }
        default void configureProfileCeilings(DataTable ceilings) { }
        default void recordObjectLabels(String labels) { }
        default void establishAuthoritativeRefState(DataTable referenceState) { }

        default void requestSnapshot(
                String principalId,
                String canonicalRoute,
                DataTable windows) {
            throw new AssertionError(
                    "REQ-REPO-006 production ref discovery behavior is not implemented");
        }

        default void requireAuthorizationBeforeGit(
                String permission,
                String canonicalRoute,
                String repositoryId) { }
        default void requireUuidOnlyPort() { }
        default void requireNoNamespaceFactsInHostedStorage() { }
        default void requireOneImmutableMonoSnapshot() { }
        default void requireDefaultBranch(
                String exactRef,
                String head,
                String rejectedHardcode) { }
        default void requireBranchWindow(DataTable expected) { }
        default void requireBranchHasMore() { }
        default void requireTagWindow(DataTable expected) { }
        default void requireTagComplete() { }
        default void requireFullObjectIds() { }
        default void requireNoTotals() { }
        default void requireCaptureAndRecapture() { }
        default void requireMatchingCaptures() { }
        default void requireResourcesClosedBeforeEmission() { }
        default void requireDiscoveryDoesNotMutateGit() { }
        default void requireIndependentRejectMatrix(DataTable rejectedConditions) { }
        default void requireOwnerTamperCaveat() { }
        default void requireExcludedCapabilities() { }

        @Override
        default void close() { }
    }
}
