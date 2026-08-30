# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original Magrathea web experience with GitHub/GitLab-familiar information architecture and interaction conventions, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP and same-origin management SPA retain bounded external evidence; `REQ-WEB-030` remains implemented-and-validated for read-only authorized HAL reference discovery. At clean implementation commit `c039e4e37aa05316697072c1706d30a4a298391b` (tree `3b5701f1c28823f029b9ec15f2ec43275178f7dc`), the production in-process `RouterFunction` under LOCAL security now routes stable-parent VANILLA creation through one authoritative ready-creation coordinator: one canonical `Idempotency-Key` and name-only body drive SQLite begin, UUID-only real JGit readiness, aggregate/WAL `READY` completion, deterministic 201/relative `Location`/self-only body, and byte-identical completed replay with zero repeated effects. Repository listings use the authoritative route projection; the production POST never invokes legacy `GroupCatalogService.createRepository` or writes `RepositoryRow`. The browser HAL client keeps pending keys only in client-instance closure memory, keyed by exact advertised href and serialized body, and reuses the key after a lost response. Focused `REQ-WEB-022` is GREEN at 1 scenario/32 steps and final full verification is 14,022 executions with zero failures/errors; frontend verification is 16/16 focused, 232/232 full, and production-build GREEN. `REQ-WEB-022` deliberately remains `@partial`: anonymous/body/name/malformed-route handling, changed-principal and changed-parent public variants, sibling/parent/infrastructure problem mappings, failure recovery through that public route, separate restart, scheduled/batched reconciliation, public packaged/live-socket deployment, residual legacy authority, and route-keyed inherited grants remain open. Dual-classified [`REQ-REPO-008`](docs/arc42/appendix-requirements.adoc#REQ-REPO-008) is now `@implemented-and-validated` under [`BL-REPOSITORY-STARTUP-RECONCILIATION-v1`](docs/baseline-repository-startup-reconciliation-receipt.md) at immutable evidence commit `0684c6622877c6bd576298cbe9f89b8f671093c7` (tree `6ff5d09703f62321a8e02f462347fc10e92d0fa7`). Production `dae061c2c85adb047db13c465d1973d9e08100cd` implements exactly one automatic key-only `0..1 Mono` reconciliation after full Spring application-context reconstruction in the same JVM: Bootstrap owns one startup subscription; SQLite uses deterministic indexed `LIMIT 1`; existing completion preserves both current reauthorizations, UUID-only compatible-existing Git verification, and atomic same-identity aggregate/WAL revision 2. [Focused 1/37, combined 5/128, `test-compile` PASS, and full 170 scenarios/2,118 steps plus 14,924/0 evidence](docs/reports/req-repo-008-startup-reconciliation/README.md) are bound by the [acceptance receipt](docs/reports/req-repo-008-startup-reconciliation/acceptance-receipt.json) and [manifest](docs/reports/req-repo-008-startup-reconciliation/manifest.json). The meaningful RED raw bytes are honestly absent after clean coverage and were not reconstructed; sanitized logs preserve all 6,572 normalized lines and the manifest validates repeatably. Separate JVM/process/container/crash or packaged restart, batching/multi-intent polling, detailed negative matrices, public REST/HAL/browser/live-socket behavior, new security, legacy cutover, SLOs, release, and public deployment remain absent or later; `REQ-REPO-010` separately validates only the bounded serial recurring lifecycle; ADR-0017 remains Accepted and partial overall. Dual-classified [`REQ-REPO-009`](docs/arc42/appendix-requirements.adoc#REQ-REPO-009) is now `@implemented-and-validated` under [`BL-REPOSITORY-SEPARATE-JVM-RECONCILIATION-v1`](docs/baseline-repository-separate-jvm-reconciliation-receipt.md). Independent pre-promotion PASS against `a5dcc3f46fa6961a49d7afcd3f0d6e7c150592da` preceded canonical promotion `2bcc0dad7a69a24399db5176a929dbfa4ac6dbc8` (tree `003c089419cbc0739099ca57d97b6f9501366071`; feature SHA-256 `b4e1a10eaa96309820122ffc7f63bc43803cc3e1ea80464e5602c325605d7612`); final independent same-revision PASS is recorded at `608ec16b2ef70e317248910d66ed5e0f6923c3cc` (tree `0c16e1d0743cccceadef72f32e09993dd3435f02`) without widening the requirement's bounded scope. The [corrected V2 evidence](docs/reports/req-repo-009-separate-jvm-reconciliation-v2/README.md), manifest SHA-256 `0351672d693f4f82fa2bfb52c501867e6cec364ed64e23c43cafd754673f4316`, proves one graceful sequential non-overlapping A/B OS/JVM pair running production source on the Maven acceptance classpath over real file SQLite, UUID-addressed JGit, and the owner-only installation lock. B recovers through production `ApplicationReadyEvent` alone; all five filesystem identities and the same IDs/totals/hosted bytes are verified. Focused 1/40, combined 6/168, 26-module `test-compile`, and full 171 scenarios/2,158 steps plus 15,169 Maven executions pass with zero failures/errors. V1 remains historical, not final authority, because reviewer blocker `RQR-REQ-REPO-009-FS-ID-001` found three captured identities absent from equality comparison. One prior full attempt failed later at `REQ-WEB-020`; the fresh committed full rerun passed, but `INTERMITTENT_REQ_WEB_020_CDP_TIMEOUT` remains unresolved without a causal-independence claim. The run used Java 25 with release 21; Java 21 runtime, abrupt crash/kill/power/corruption, host reboot, packaged/container/deployment/live-socket, scheduled/batched/multi-intent, detailed-negative, SLO, security/legacy-cutover, and release evidence remain unproven or excluded; `REQ-REPO-008` production and evidence are unchanged. The four invalid-header shapes are covered separately only at `REQ-WEB-032`'s exact in-process boundary. Dual-classified [`REQ-REPO-010`](docs/arc42/appendix-requirements.adoc#REQ-REPO-010) is now source-declared `@implemented-and-validated` under [`BL-REPOSITORY-SCHEDULED-SINGLE-CANDIDATE-RECONCILIATION-v1`](docs/baseline-repository-scheduled-single-candidate-reconciliation-receipt.md). Production `34469f462026482d50455bc308692820f1154885` owns one ready-event outer subscription and serial cold `Mono` `0..1` cycles; each cycle materializes and caches one terminal shared by the bounded outcome and actual-quiescence branches, and `Mono.when` prevents a successor until the real terminal plus the full fixed delay. A positive finite deadline emits one sanitized timed-out-draining outcome without making cancellation, timers, logs, or receipts authoritative; SQLite current state/WAL, current authorization, and UUID-addressed JGit remain authoritative. The [technical/RED bundle](docs/reports/req-repo-010-scheduled-reconciliation/README.md), corrected clean [V2 coverage](docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/README.md), [post-promotion verification](docs/reports/req-repo-010-scheduled-reconciliation-promotion/README.md), and clean [V3 coverage](docs/reports/req-repo-010-scheduled-reconciliation-coverage-v3/coverage-summary.md) validate five serial cycles, focused 1/56, combined 7/224, full first-attempt 172/2,214 plus 15,416/0, javaspec 20/20, and Cucumber 7/224. Independent pre-promotion PASS preceded `ad859e07d971afaca83925cb3aacc2d4f2d56494`; a fresh final independent same-revision review remains pending. Broader multi-intent/multi-node operation, non-cooperative physical termination, active-close and detailed deadline/fatal/configuration/saturation/race matrices, crash/package/deployment/public/security/legacy/SLO/release behavior, and REQ-REPO-009 child-JVM coverage remain open. Dual-classified [`REQ-REPO-011`](docs/arc42/appendix-requirements.adoc#REQ-REPO-011) is now source-declared `@implemented-and-validated` under [`BL-REPOSITORY-BOUNDED-BATCH-RECONCILIATION-v1`](docs/baseline-repository-bounded-batch-reconciliation-receipt.md). Production `1f1856820992bf1d10213fc9a0e799d128c9bc98` leaves omitted/configured-`1` on the exact single-result `Mono` and implements explicit `2..32` as a finite serial `Flux` over fresh key-only `LIMIT 1` lookups without prefetch, collection, or parallelism. The bounded A/B/C evidence records A committed then B failed with whole-cycle `FAILED_SAFELY` and no C lookup, a full delay, fresh B+C completion stopped at two, another full delay, then one empty lookup; five lookups, eight current authorizations, four UUID-only JGit verifications, and three committed/emitted READY results were observed under one lifecycle/deadline/quiescence fence. [Technical/RED](docs/reports/req-repo-011-bounded-batch-reconciliation/README.md), clean [aggregate coverage](docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/coverage-summary.md), and [promotion acceptance](docs/reports/req-repo-011-bounded-batch-reconciliation-promotion/README.md) bind focused 1/40 twice, unchanged default-one 1/56, combined 7/245, test compilation across 26 projects, affected/full 173/2,254, domain javaspec 169/169, and selected Cucumber 7/245. Independent pre-promotion PASS at `314fb079b954fa18b91728b4f9ab5868fc049ec3` preceded promotion `e8cee036035958b5ecb1023730efdd9bf16112a6`; a fresh final same-revision review remains pending. Detailed timeout/cancellation/noncooperation/fatal/saturation/repeated-failure, fairness/starvation/load, crash/backup, multi-node, legacy/grant-cutover, package/deployment/public/security/SLO/release matrices and the REQ-REPO-009 child-JVM coverage gap remain open. Dual-classified `REQ-WEB-031` is now `@implemented-and-validated` at clean status commit `2ad90dda5eb8d9f7a9bd3d459c3067a953106b31` (tree `3c78153b42b08ded8753e9724cdfb753387ade85`). Implementation commit `e5115b628ef414795e6bffa077c64502d4c25da9` (tree `d42f52850e6fc4fc5399a703727d20461c2e437b`) maps the existing typed `REQ-SQLITE-012` completed-key changed-valid-name fingerprint conflict through the production in-process LOCAL `RouterFunction` to one deterministic non-disclosing RFC 9457 409. Current stable-parent reauthorization precedes comparison; the single attempt emits no READY result/201/`Location`, performs no allocation, DML, grant, JGit/readiness, governance, legacy, fallback, replacement-key, or duplicate effect, preserves exact logical/file/hosted bytes, and leaves the later original `REQ-REPO-007` replay byte-identical and effect-free. Focused GREEN is 1 scenario/31 steps and full reactor `test` reports 14,261 executions with zero failures/errors. This is not packaged, browser/UI, live-socket, or public-deployment evidence; changed-principal/changed-parent variants and the other open matrices remain separate. Dual-classified `REQ-WEB-032` is now `@implemented-and-validated` at clean status commit `df84170715fa9b5ccb86299e2b18807360af08fc` (tree `346593f7dce2a6f6c3e7bf0c8627254fa9126331`). Implementation commit `81f9279226119f5d562987965aa1f2d3bf870e4b` (tree `79d998dc7521c05dff5a860296d6fb37171a8066`) uses one private adapter-only no-message/cause/stack marker to collapse absent, multiple, malformed, and noncanonical repository-create `Idempotency-Key` shapes to the same exact five-member `REQ-API-003` safe 400. The four authenticated, stable-route-parsed in-process requests stop before body subscription or any coordinator, Namespace Catalog, JGit, governance, legacy, fallback, or success work; safe fields differ only by opaque instances and real catalog/hosted bytes remain unchanged. Focused GREEN is 1 scenario/22 steps and full verification reports 14,502 executions with zero failures/errors. This is not anonymous/body/name/malformed-route, UI/browser, packaged/live-socket, or public-deployment evidence. The corrected 27/27 `REQ-WEB-020` live browser/backend host-socket run now traverses the authoritative aggregate/JGit create path with frontend `Idempotency-Key` support. `REQ-WEB-020` nevertheless remains `@partial`: exact replay after a lost response is owned by `REQ-WEB-022`, and its own problem, failure, restart, and reconciliation evidence remains missing. Historical `.161` deployed 22/22 evidence predates this cutover, and no new deployment was performed. The current `REQ-WEB-023` nested-create acceptance construction uses the authoritative ready coordinator and projection, but remains `@partial` because its named scenario has no dedicated durable-state, idempotent-replay, failure, or restart evidence and no independent status-promotion gate. [ADR-0017](docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) remains partial. Current inventory is **21 feature files, 145 requirements, 219 concrete cases, 132 functional-tagged and 123 non-functional-tagged requirements** (classifications overlap) — 115 implemented-and-validated, 5 implemented-not-e2e-validated, 8 partial, 1 placeholder, 16 not implemented, and 0 needs-review. See the [ARC42 hub](docs/arc42/index.adoc) and [requirements appendix](docs/arc42/appendix-requirements.adoc).
>
> **Repository workspace (REQ-WEB-001/002/003):** all three requirements are source-declared `@implemented-and-validated`; V9 is the current technical authority under [`BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1`](docs/baseline-reqweb-v9-common-template-axis-receipt.md). Canonical promotion revision `4ef664059947a071e68eb35da5c032e49ad4e171` (tree `6ae60af76f1b4eb70e894664fa6a0d5df8cadbb3`; feature SHA-256 `511b5a1f1ce5f08c62cac77e9b080b3292f597b28f96a64dab2968cb34f5b1d2`) follows, rather than precedes, the mandatory independent pre-promotion gate. Implementation/deployment source `0ae85a9` (tree `4bed600`) uses one shared `1080px` content axis, actual-capacity container reflow at `1080/808`, project-qualified icon provenance, and fail-closed emitted-output path checks. External Chrome passes `151/151` with exact axes `108–1188` and `180–1260`, zero responsive overflow, mobile gutters `12–378`, 27 pointer actions, 18 keyboard actions, and 14 restorations; frontend is `260/260`, focused Cucumber `1/68`, and full Maven `14,502/0`. See the [ARC42 status](docs/arc42/index.adoc#req-web-003-v9-status), [V9 evidence summary](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/summary.md), [evidence manifest](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/manifest.json) (SHA-256 `940b04524114d9cfc33442da25ef02c091cd2130c83b5141b31cff3bd22c628d), and [final technical receipt](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/verification/final-technical-verification-receipt.json) (SHA-256 `ea2840ffebd289f149ba8471253af7e1abb42c24818692b08a7393d5f3dde49e`). Capture-time `@partial` fields in that immutable package predate the current Gherkin promotion. The earlier premature promotion was corrected; the independent PRE-PROMOTION review then returned PASS against clean revision `49d1922be3219f038c3fdcff9e8a8469b01a024c` (tree `1556193cedbb63da5ace30567967dac3503508de`) while `REQ-WEB-003` remained `@partial`, satisfying `ALIGN-AC-01..05` plus AC-06 ordering with no blockers; only afterward did `4ef6640` promote the canonical source. A fresh final independent same-revision post-promotion review remains pending, so no final PASS, milestone, or release completion is claimed. This remains a Chrome 151/current-data, credential-isolated HTTP LAN test-preview result: production stays bearer-strict, and no anonymous product API, TLS, login, broad-browser compatibility, manual assistive-technology validation, supported deployment, release, or exact public-package SPDX completion claim follows; SPDX remains `needs-review`.
>
> **Historical no-login visual preview:** [`BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1`](docs/baseline-visual-preview-no-login-receipt.md) remains bounded pre-V8 evidence for the same test-only proxy/container shape. Its 79/79 Chrome run does not determine current requirement status and proves no anonymous API, production proxy, packaged backend, login, or TLS. See its [ARC42 evidence boundary](docs/arc42/index.adoc#no-login-visual-preview-status) and [specialist summary](graphical-web-frontend/test-results/no-login-visual-preview/summary.md); the current V9 correction and historical V8 boundary are linked above.
>
> **Security status:** the first authoritative OWASP Dependency-Check baseline is **blocked** by incomplete vulnerability-feed loading. The offline zero-finding diagnostic is not a clean result; see the [baseline analysis](security/reports/dependency-check/baseline-analysis.md).

## Build and verification

```bash
# Java reactor, Cucumber, and javaspec verification
./mvnw verify

# Opt-in aggregate coverage
./mvnw clean verify -Pcoverage -Dstyle.color=never

# Independent frontend checks
cd frontend
corepack pnpm install --frozen-lockfile
corepack pnpm format:check && corepack pnpm lint && corepack pnpm test && corepack pnpm build
```

Dependency security scanning is opt-in and requires a complete vulnerability feed; follow [`security/README.md`](security/README.md) before running `./mvnw -Psecurity verify`.

## Vanilla Git over SSH quickstart

This Linux/Docker quickstart provisions one ungoverned repository while the service is stopped, then starts the non-root image. It assumes `docker`, `sudo`, `ssh-keygen`, `ssh`, and `git` are installed. The container runs as UID/GID `10001`; the persistent bind mount and every file below it must remain owner-only.

```bash
# Build the exact executable-JAR image and prepare a dedicated client key.
docker build -t magrathea-git:local .
export MAGRATHEA_DATA="$PWD/.magrathea-git-data"
export MAGRATHEA_CLIENT="$PWD/.magrathea-git-client"
install -d -m 0700 "$MAGRATHEA_CLIENT"
test -f "$MAGRATHEA_CLIENT/id_ed25519" || \
  ssh-keygen -q -t ed25519 -N '' -f "$MAGRATHEA_CLIENT/id_ed25519"

# Create owner-only server data, its persistent host key, and the accepted client key.
sudo install -d -o 10001 -g 10001 -m 0700 "$MAGRATHEA_DATA"
sudo test -f "$MAGRATHEA_DATA/ssh-host-ed25519" || \
  sudo ssh-keygen -q -t ed25519 -N '' -f "$MAGRATHEA_DATA/ssh-host-ed25519"
sudo install -o 10001 -g 10001 -m 0600 \
  "$MAGRATHEA_CLIENT/id_ed25519.pub" "$MAGRATHEA_DATA/alice-ed25519.pub"
sudo chown 10001:10001 \
  "$MAGRATHEA_DATA/ssh-host-ed25519" "$MAGRATHEA_DATA/ssh-host-ed25519.pub"
sudo chmod 0600 \
  "$MAGRATHEA_DATA/ssh-host-ed25519" "$MAGRATHEA_DATA/ssh-host-ed25519.pub"
sudo awk '{print "[127.0.0.1]:2222 " $1 " " $2}' \
  "$MAGRATHEA_DATA/ssh-host-ed25519.pub" > "$MAGRATHEA_CLIENT/known_hosts"
chmod 0600 "$MAGRATHEA_CLIENT/known_hosts"

# With no service container running, provision the stable UUID, direct READ/PUSH
# grants, active key, and empty bare reftable repository with HEAD -> main.
docker run --rm \
  --mount "type=bind,src=$MAGRATHEA_DATA,dst=/var/lib/magrathea-git" \
  magrathea-git:local \
  ssh-git provision \
    --data-dir /var/lib/magrathea-git \
    --repository-path engineering/platform/road-runner \
    --principal alice \
    --public-key-file /var/lib/magrathea-git/alice-ed25519.pub

# Start the explicitly enabled SSH listener. Omitting the advertised host fails closed.
docker run -d --name magrathea-git \
  --mount "type=bind,src=$MAGRATHEA_DATA,dst=/var/lib/magrathea-git" \
  -p 127.0.0.1:2222:2222 -p 127.0.0.1:8080:8080 \
  -e MAGRATHEA_SSH_GIT_ENABLED=true \
  -e MAGRATHEA_SSH_GIT_DATA_DIRECTORY=/var/lib/magrathea-git \
  -e MAGRATHEA_SSH_GIT_BIND_HOST=0.0.0.0 \
  -e MAGRATHEA_SSH_GIT_BIND_PORT=2222 \
  -e MAGRATHEA_SSH_GIT_ADVERTISED_HOST=127.0.0.1 \
  -e MAGRATHEA_SSH_GIT_ADVERTISED_PORT=2222 \
  -e MAGRATHEA_SSH_GIT_HOST_KEY_PATH=/var/lib/magrathea-git/ssh-host-ed25519 \
  magrathea-git:local

# Clone with the fixed transport username and the pinned persistent host key.
export GIT_SSH_COMMAND="ssh -i '$MAGRATHEA_CLIENT/id_ed25519' -o IdentitiesOnly=yes -o StrictHostKeyChecking=yes -o UserKnownHostsFile='$MAGRATHEA_CLIENT/known_hosts'"
export MAGRATHEA_URI='ssh://git@127.0.0.1:2222/~/engineering/platform/road-runner.git'
git clone "$MAGRATHEA_URI" "$MAGRATHEA_CLIENT/first"
printf '%s\n' '# Road Runner' > "$MAGRATHEA_CLIENT/first/README.md"
git -C "$MAGRATHEA_CLIENT/first" add README.md
git -C "$MAGRATHEA_CLIENT/first" \
  -c user.name=Alice -c user.email=alice@example.test \
  commit -m 'Add road-runner README'
git -C "$MAGRATHEA_CLIENT/first" push origin HEAD:refs/heads/main

# A second clone sees main; a later one-ref push is pulled by fast-forward.
git clone "$MAGRATHEA_URI" "$MAGRATHEA_CLIENT/second"
printf '%s\n' 'Vanilla Git over restricted SSH.' >> "$MAGRATHEA_CLIENT/first/README.md"
git -C "$MAGRATHEA_CLIENT/first" add README.md
git -C "$MAGRATHEA_CLIENT/first" \
  -c user.name=Alice -c user.email=alice@example.test \
  commit -m 'Extend road-runner README'
git -C "$MAGRATHEA_CLIENT/first" push origin HEAD:refs/heads/main
git -C "$MAGRATHEA_CLIENT/second" pull --ff-only
```

No governance profile, binding, metadata, or governance query is required for this vanilla path. Current limits are one-writer setup, exactly one ref per push, and small repositories; crash-during-promotion recovery, multi-ref push atomicity, and high availability are not implemented. The external acceptance evidence used a host socket; Git-over-SSH through Docker's published bridge port still needs validation.

For a native Java 21 run, build `./mvnw -pl bootstrap-application -am -DskipTests package`, then use `java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar`. The same `ssh-git provision` arguments and `magrathea.ssh-git.*` settings apply, with owner-only data owned by the native service account.

## Documentation

- [ARC42 architecture hub](docs/arc42/index.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [GitLab open-repository-view gap analysis (non-normative)](docs/arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
- [C4 model and default-view workflow](docs/arc42/index.adoc#c4-viewing-workflow)
- [Authoritative Structurizr workspace](docs/c4/workspace.dsl)
