# First full-reactor attempt at the promotion boundary: acceptance teardown race

The first whole-reactor `mvn test` at the promotion boundary failed in `ReqWeb020AcceptanceTest`,
not in `REQ-REPO-016`. The scenario itself passed 26 of 27 steps; the failure surfaced in the
browser-profile teardown path:

    1 scenarios (1 failed)
    27 steps (26 passed, 1 failed)
    java.io.UncheckedIOException: java.nio.file.NoSuchFileException: <HOME>/req-web-020-mgmt-chrome-6865451969000281459/Default/Cache/Cache_Data/index-dir/temp-index
        at java.base/java.nio.file.FileTreeIterator.fetchNextIfNeeded(FileTreeIterator.java:85)
        at works.magrathea.git.acceptance.ReqWeb020ManagementAcceptanceHarness$CdpBrowser.deleteRecursively(ReqWeb020ManagementAcceptanceHarness.java:2176)
        at works.magrathea.git.acceptance.ReqWeb020ManagementAcceptanceHarness$CdpBrowser.close(ReqWeb020ManagementAcceptanceHarness.java:1859)
        at works.magrathea.git.acceptance.ReqWeb020ManagementAcceptanceHarness.close(ReqWeb020ManagementAcceptanceHarness.java:1251)
        at works.magrathea.git.acceptance.ReqWeb020ManagementSteps.closeHarness(ReqWeb020ManagementSteps.java:34)
    [ERROR] Tests run: 17022, Failures: 0, Errors: 1, Skipped: 16843

Chrome renames or removes cache entries while the harness walks the profile tree, and
`deleteRecursively` caught only `IOException`, so the walker's `UncheckedIOException` escaped and
aborted the module. Disposition: `TEST_HARNESS_TEARDOWN_RACE_NOT_PRODUCTION_RED`, with no causal
independence or flake-exclusion claim.

Correction: `ReqWeb020ManagementAcceptanceHarness.deleteRecursively` now tolerates the unchecked
walker failure, deletes with `deleteIfExists`, and retries once so entries skipped by an aborted
walk are covered. This is test-only cleanup code; no production path, no other requirement's
assertions, and no `REQ-REPO-016` semantics changed. `REQ-REPO-020`'s sibling Chrome helpers
(`ReqWeb020PackagedRuntimeHarness`, `ReqWeb003CdpBrowser`, and the stricter
`ReqWeb003RepositoryFirstAcceptanceHarness`) retain the same latent pattern and are recorded as an
open risk (R-100) rather than silently edited.

Raw-log retention: the raw log of this first attempt was overwritten by the corrected rerun
(`10-full-reactor.sanitized.log`); the exception text above is quoted from the attempt, not from a
retained file, and is therefore not sealed by a hash.
