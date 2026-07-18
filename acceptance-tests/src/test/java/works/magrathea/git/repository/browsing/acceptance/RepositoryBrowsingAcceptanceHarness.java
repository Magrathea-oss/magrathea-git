package works.magrathea.git.repository.browsing.acceptance;

/** Scenario state and production-boundary orchestration shared by REQ-REPO-002 and REQ-REPO-003. */
final class RepositoryBrowsingAcceptanceHarness implements AutoCloseable {

    private static final String PRODUCTION_JOURNEY =
            "works.magrathea.git.repository.browsing.acceptance.RepositoryBrowsingProductionJourney";

    private final Journey journey = loadProductionJourney();

    void resolveCanonicalRoute(String canonicalRoute) {
        journey.resolveCanonicalRoute(canonicalRoute);
    }

    void allowCurrentRead(String permission, String principalId) {
        journey.allowCurrentRead(permission, principalId);
    }

    void symbolicHeadPointsTo(String head, String exactRef, String commitLabel) {
        journey.symbolicHeadPointsTo(head, exactRef, commitLabel);
    }

    void rootFileContains(String path, String commitLabel, String content) {
        journey.rootFileContains(path, commitLabel, content);
    }

    void browseRoot(String principalId, String canonicalRoute) {
        journey.browseRoot(principalId, canonicalRoute);
    }

    void moveRef(String exactRef, String oldCommitLabel, String newCommitLabel) {
        journey.moveRef(exactRef, oldCommitLabel, newCommitLabel);
    }

    void openRootFileFromBrowse(String principalId, String path) {
        journey.openRootFileFromBrowse(principalId, path);
    }

    void requireEachReadAuthorizedBeforeStorage(String principalId, String permission) {
        journey.requireEachReadAuthorizedBeforeStorage(principalId, permission);
    }

    void requireTreeAndFileAtCommit(String commitLabel) {
        journey.requireTreeAndFileAtCommit(commitLabel);
    }

    void requireTreeEntry(String path) {
        journey.requireTreeEntry(path);
    }

    void requireOpenedContent(String expected, String rejected) {
        journey.requireOpenedContent(expected, rejected);
    }

    void requireTreeBoundedWithExplicitCompleteness() {
        journey.requireTreeBoundedWithExplicitCompleteness();
    }

    void requireBrowsingRefsUnchanged() {
        journey.requireBrowsingRefsUnchanged();
    }

    void exactRefPointsToMerge(String exactRef, String commitLabel) {
        journey.exactRefPointsToMerge(exactRef, commitLabel);
    }

    void commitHasParent(String commitLabel, String parentLabel) {
        journey.commitHasParent(commitLabel, parentLabel);
    }

    void mergeHasParents(String commitLabel, String firstParent, String secondParent) {
        journey.mergeHasParents(commitLabel, firstParent, secondParent);
    }

    void unrelatedCommit(String commitLabel, String reachableFromLabel) {
        journey.unrelatedCommit(commitLabel, reachableFromLabel);
    }

    void browseHistory(String principalId, String exactRef) {
        journey.browseHistory(principalId, exactRef);
    }

    void requireHistoryAuthorizedBeforeStorage(String principalId, String permission) {
        journey.requireHistoryAuthorizedBeforeStorage(principalId, permission);
    }

    void requireCapturedHistoryTip(String commitLabel) {
        journey.requireCapturedHistoryTip(commitLabel);
    }

    void requireCommitsExactlyOnce(String labels) {
        journey.requireCommitsExactlyOnce(labels);
    }

    void requireSideHistory(String commitLabel) {
        journey.requireSideHistory(commitLabel);
    }

    void requireCommitExcluded(String commitLabel) {
        journey.requireCommitExcluded(commitLabel);
    }

    void requireHistoryBoundedWithExplicitCompleteness() {
        journey.requireHistoryBoundedWithExplicitCompleteness();
    }

    void requireHistoryRefsUnchanged() {
        journey.requireHistoryRefsUnchanged();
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
            throw new IllegalStateException("Cannot start repository browsing acceptance journey", failure);
        }
    }

    interface Journey extends AutoCloseable {
        default void resolveCanonicalRoute(String canonicalRoute) { }
        default void allowCurrentRead(String permission, String principalId) { }
        default void symbolicHeadPointsTo(String head, String exactRef, String commitLabel) { }
        default void rootFileContains(String path, String commitLabel, String content) { }

        default void browseRoot(String principalId, String canonicalRoute) {
            throw new AssertionError("REQ-REPO-002 production browsing behavior is not implemented");
        }

        default void moveRef(String exactRef, String oldCommitLabel, String newCommitLabel) { }
        default void openRootFileFromBrowse(String principalId, String path) { }
        default void requireEachReadAuthorizedBeforeStorage(String principalId, String permission) { }
        default void requireTreeAndFileAtCommit(String commitLabel) { }
        default void requireTreeEntry(String path) { }
        default void requireOpenedContent(String expected, String rejected) { }
        default void requireTreeBoundedWithExplicitCompleteness() { }
        default void requireBrowsingRefsUnchanged() { }
        default void exactRefPointsToMerge(String exactRef, String commitLabel) { }
        default void commitHasParent(String commitLabel, String parentLabel) { }
        default void mergeHasParents(String commitLabel, String firstParent, String secondParent) { }
        default void unrelatedCommit(String commitLabel, String reachableFromLabel) { }

        default void browseHistory(String principalId, String exactRef) {
            throw new AssertionError("REQ-REPO-003 production history behavior is not implemented");
        }

        default void requireHistoryAuthorizedBeforeStorage(String principalId, String permission) { }
        default void requireCapturedHistoryTip(String commitLabel) { }
        default void requireCommitsExactlyOnce(String labels) { }
        default void requireSideHistory(String commitLabel) { }
        default void requireCommitExcluded(String commitLabel) { }
        default void requireHistoryBoundedWithExplicitCompleteness() { }
        default void requireHistoryRefsUnchanged() { }

        @Override
        default void close() { }
    }
}
