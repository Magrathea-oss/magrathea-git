# Recover interrupted branch audit observations from Git

Status `implemented-and-validated` for [REQ-WEB-204](../../src/test/resources/features/repository-branch-audit-recovery.feature) in the acknowledged development web.

A branch creation or merged deletion can publish in Git before its final SQLite observation commits. Both effects now write the attempt UUID in the reflog of the affected full ref in the same atomic reftable batch as the ref transition. Creation records absence and the resolved commit. Deletion records the captured commit and absence while the existing batch guards the symbolic default and its captured tip. The Git reflog remains readable after the demonstrated deletion.

## Ownership and recovery

- Git Repository owns the original application commands and conditional Git effect. The reflog entry is immutable publication evidence while retained by Git. Its identity is the hosted repository UUID, exact branch ref, attempt UUID and old and replacement Git IDs. The conditional Git transaction remains the consistency boundary for the ref and this witness.
- RecoverBranchAudit is the application service. Its candidate and cycle records are immutable read projections. Its pending-attempt and publication-evidence ports read the current audit store and hosted Git. The exact pending-row compare-and-set is the consistency boundary for the separate SQLite outcome. Recovery preserves the original command, principal, policy provenance and existing observations.
- Bootstrap starts one bounded worker at application readiness. It reads at most 16 pending attempts per pass, with one lookahead, and waits two seconds after completing the pass. It inspects at most 128 reflog entries per candidate. It advances by audit sequence, returns to the beginning after each sweep and retries temporary read or write failures in later passes.
- Recovery compares the ref's reflog entry against both exact IDs and the attempt UUID. It can record `APPLIED` even after a subsequent native write has changed the branch. It only updates the pending audit row and makes no Git changes. The terminal timestamp records the observation time.
- An absent, expired or mismatched witness preserves `PENDING`. This includes attempts created before reflog witnesses were introduced and interrupted writes whose publication cannot be demonstrated. The [installation-owner audit query](repository-branch-audit.md) retains the original selection for inspection. A new branch command goes through current permissions, policy and Git checks.
- A ref conflict is a terminal observation when Git reports a failed comparison or reservation. The pinned JGit reftable implementation also reports an I/O exception as a lock failure with an `io error` message, including after publishing the table list. That response preserves pending evidence for the same recovery path.

## Verification

The semantic RED reached a fresh application context with two pending attempts whose effects were already in Git. Neither acquired a terminal observation. The focused GREEN passed five scenarios and 62 steps. The recovery scenario covered a governed creation followed by a subsequent native move, an independently admitted VANILLA merged deletion, 36 older ambiguous rows with matching native state, exact original provenance and preservation of all refs. The audit regression also kept its injected SQLite failure active through restart and verified that the affected attempt stayed pending.

An isolated Java 21 executable recovered an observation after SQLite became writable while it was running. A separate JVM recovered a deletion after SIGKILL of the publishing process while its observation was still pending. Native Git 2.56.1 saw the deletion reflog and the absent branch before restart, and every native ref and reftable file matched byte for byte after restart. The probe also retained pending evidence for an entry with the expected attempt UUID and current ref but a different reflog transition. The verified executable SHA-256 is `64a270a584f323e593664d74c4f3c1c9b0ef2f717a481cafa822153f390cc786`.

The affected reactor passed 34 Cucumber suites, 95 scenarios and 975 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully.

```bash
run=$(cat target/repository-branch-audit-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb204AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb204AcceptanceTest,ReqWeb203AcceptanceTest,ReqWeb202AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb199AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture-source")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Git Repository application** · [RecordBranchMutation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RecordBranchMutation.java), [RecoverBranchAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RecoverBranchAudit.java)
- **Infrastructure** · [SqliteRepositoryBranchAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryBranchAudit.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java), [LocalBareBranchPublicationEvidence.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareBranchPublicationEvidence.java), [LocalBareHostedBranchCreation.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchCreation.java), [LocalBareHostedBranchDeletion.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchDeletion.java)
- **Bootstrap** · [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [BranchAuditRecoveryLifecycle.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/BranchAuditRecoveryLifecycle.java)
- **Acceptance** · [repository-branch-audit-recovery.feature](../../src/test/resources/features/repository-branch-audit-recovery.feature), [ReqWeb204AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb204AcceptanceTest.java), [RepositoryBranchAuditJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryBranchAuditJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Branch audit](repository-branch-audit.md), [Branch creation](repository-branch-creation.md), [Merged deletion](repository-merged-branch-deletion.md), [Governed branch mutations](repository-governed-branch-mutations.md)
