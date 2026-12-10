# R-110 Packaged API + SSH Runtime Evidence

**Scope:** packaged-runtime evidence for the observed hosted-repository-root failure, including a Java 21 container run on the homelab host against an isolated data copy. This is not active-service deployment, release, or broad requirement-completion evidence.

**Disposition:** the runtime converges the supported legacy `repositories` root into `hosted-repositories`, merges the `.receive-pack-quarantine` subtrees while deduplicating only identical same-path content, and fails closed on divergent repository copies without deleting either tree. R-110 is resolved for the observed failure. R-109's owner-only runtime boundary is validated on an isolated homelab-host data copy without manual `chmod`; active deployment and authenticated Git flows remain unvalidated.

## Requirement and acceptance boundaries

- This checkpoint covers runtime convergence and migration on copied data. The later [local packaged clone run](repository-first-push.md#clone-an-authoritative-online-created-empty-repository) validates `REQ-SSH-SVC-008` for authoritative online-created READY storage and protocol-v2 empty clone.
- `REQ-SSH-SVC-010` is a separate `@implemented-and-validated` story for refusal of conflicting hosted roots. It does not reuse the `REQ-SSH-SVC-008` identity.
- The separate packaged API/SSH journey below supplies the earlier local runtime evidence for this checkpoint. ADR-0017 retains its separate release gates.

## Executable verification

Current-source commands and results:

```bash
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc008AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
# BUILD SUCCESS; 1 scenario / 44 steps passed; 0 failures/errors.

./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc010AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
# BUILD SUCCESS; 1 scenario / 5 steps passed; 0 failures/errors.

./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSshSvc008AcceptanceTest,ReqSshSvc010AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
# BUILD SUCCESS; 2 scenarios / 49 Gherkin steps; 298 Surefire tests,
# 0 failures/errors, 296 skipped.

./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test
# BUILD SUCCESS; 26 reactor projects; 18,630 Surefire tests, 0 failures,
# 0 errors, 18,445 skipped.

./mvnw -o -B --no-transfer-progress verify
# BUILD SUCCESS; 26 reactor projects; 18,630 Surefire tests, 0 failures,
# 0 errors, 18,445 skipped.
```

The latest combined focused clone/conflict run is captured at `/tmp/pi-bash-336573ed40002979.log`; full acceptance/verify logs are retained locally under `/tmp`. These are local run logs, not checked-in raw receipts.

## Packaged Java 21 combined runtime

The final executable JAR above (SHA-256 `ae8234056e99108ba1b44691d526f66a946cb332a7e5fd43eaa209c118e1c911`) was launched after full `verify` with `/usr/lib/jvm/java-21-openjdk/bin/java` (Java `21.0.12.1`), the `container` profile, LOCAL authentication enabled, and the SSH listener enabled. Both listeners bound only to loopback: HTTP `127.0.0.1:18080`, SSH `127.0.0.1:12222`. The isolated data directory was `/tmp/r110-package-api-ssh-data`; it is test data, not a homelab data root. The persistent SSH host key and known-host entry were used for strict host verification.

After starting the current artifact against the existing isolated state:

1. `GET /api` returned 200.
2. `python3 /tmp/r110-package-api-ssh-e2e.py replay` completed LOCAL credential exchange and an exact completed-key replay. The response body bytes and `Location` matched the saved pre-restart 201 response, and the listing still contained one stable RepositoryId.
3. An external Git client using the active key for the current RepositoryId cloned the repository and pushed a descendant commit over the advertised SSH socket. The final-artifact push advanced `refs/heads/main` to `4c28402`; `python3 /tmp/r110-package-api-ssh-e2e.py refs` confirmed the authenticated REST ref inventory returned that same commit and canonical route.
4. The separate SSH key mapped to principal `r109`, which has no current direct READ or PUSH grant for this RepositoryId, was denied for both `git-upload-pack` discovery and a changed `git-receive-pack` attempt. The ref snapshot remained at `4c28402` after denied operations. No administrator fallback was present.
5. The runtime shut down through Spring's graceful shutdown hook.

The final artifact started at `2026-10-24T01:51:46.996+02:00` and completed graceful shutdown at `2026-10-24T01:52:11.992+02:00`; startup and shutdown logs are `/tmp/r110-final-package-java21-runtime.log`. The artifact digest was recorded before startup and matches the final full-verification package above. The test script reads a secret from a mode-restricted temporary file and does not print it; no credential value is included here.

## Legacy-root migration and conflict preservation

A separate launch of the packaged runtime under Java 21 migrated an isolated legacy `repositories` root into `hosted-repositories`. The test's before/after tree manifests record relative paths and POSIX modes, and the SHA-256 manifests record every regular file; the migrated repository content hashes and modes matched, and the old root was absent after successful startup. Source logs and manifests are retained locally as `/tmp/r110-package-migration-java21-runtime.log`, `/tmp/r110-before-*.git.tree`, `/tmp/r110-after-*.git.tree`, `/tmp/r110-before-*.git.sha256`, and `/tmp/r110-java21-after-*.git.tree`.

The conflict story independently creates divergent owner-only bare trees for one RepositoryId in both roots plus an unrelated later-sorted legacy repository. Production startup refuses before listener binding; the acceptance harness verifies both conflicting copies, both roots, and the unrelated repository remain available for safe retry. The named implementation is `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlyLegacyHostedRepositoryMigration.java`; the executable story is `src/test/resources/features/vanilla-git-over-ssh.feature`, with glue and harness under `acceptance-tests/src/test/java/works/magrathea/git/reqsshsvc008/acceptance/`.

## Explicit limitations

- The earlier tests use local isolated data and loopback listeners; they do not establish public network behavior or deployment of the active service.
- The homelab's active data root was not modified. A read-only source manifest was captured and a separate isolated copy was used for the runtime test below.
- The owner-only portion of R-109 is resolved at the tested host-copy boundary. The test does not resolve R-101, R-108/reservation reconciliation, repository import, REQ-REPO-016 independent review, REQ-GOV-019, or ADR-0017's complete graphical release gates.

## Later packaged runtime follow-up (2026-10-24)

The distinct current Java 21 executable artifact has SHA-256 `1bab025e55e6365a5c71322be40fedc0f2e69f80d1572449f1c0f475e3310ed9`. Its production startup refusal, LOCAL loopback API+SSH runtime, credential replay, authorized clone/push, REST-ref agreement, current-grant denial, and shutdown evidence are documented in the separate [R-101 startup validation report](r101-security-startup-validation.md), with captured log SHA-256 `22be14f489a997c267e4d25db39d59e6b61cbd9fb9b05ba311952184008c037c`. That artifact/run remains local isolated loopback evidence; the later homelab-host test is a separate image and isolated-copy run.

## Isolated homelab-host copy runtime follow-up (2026-10-24)

Image `magrathea-git:r110-quarantine-20261024` has digest `sha256:4bef637fb129938050cc837c103deeee28ba607262c84f3c0203c27ce99f3187`. It ran on `pop@192.168.5.161` against `/tmp/magrathea-r110-quarantine-homelab-final-20261024`, a separate copy of `/home/pop/magrathea-homelab-data`; the source manifest remained unchanged at 60 nodes with SHA-256 `6d16dadafa26fbb5cb998887f42d60eb7c77be3b0f384a36f9654761c3c10dce`. The test container ran as UID/GID `10001:10001` without a manual `chmod`. The copied data converged to four bare repositories under `hosted-repositories`, retained the `.receive-pack-quarantine` directory, removed the former `repositories` root, and had no owner/mode violations. This copy's quarantine was empty; nonempty and identical-attempt merging is covered by the local `REQ-SSH-SVC-008` acceptance scenario, not by this host-copy runtime.

The corrected run used host networking with API and SSH configured for loopback. `GET /api` returned HTTP 200; the SSH socket opened; the observed host-key fingerprint `SHA256:332lt4hgjmDdJ0ef1/lm5xHqT2dbsLgMIPy3/wDIxbM` matched the persisted key. After graceful container restart, the API and SSH listeners were available again and the complete persistent-data manifest was identical. The initial attempts with invalid environment-file/configuration values were rejected by pre-bind validation (`NONE` with cleartext bound to `0.0.0.0`); only the corrected configuration is counted. `/actuator/health` returned 401 and is not used as health evidence.

No local private key matched the SSH identities in the copied catalog, so this run did not exercise authenticated REST creation/replay, SSH clone/push, or REST ref inventory. It validates owner-only packaged startup, migration of the copied legacy root, listener availability, host-key continuity, and graceful-restart persistence only. The source was a separate copy, and the test used host networking. The later local packaged test covers the empty clone under `REQ-SSH-SVC-008`. The test container was stopped after the run.
