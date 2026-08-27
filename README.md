# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original Magrathea web experience with GitHub/GitLab-familiar information architecture and interaction conventions, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP and same-origin management SPA retain bounded external evidence; `REQ-WEB-030` remains implemented-and-validated for read-only authorized HAL reference discovery. At clean implementation commit `c039e4e37aa05316697072c1706d30a4a298391b` (tree `3b5701f1c28823f029b9ec15f2ec43275178f7dc`), the production in-process `RouterFunction` under LOCAL security now routes stable-parent VANILLA creation through one authoritative ready-creation coordinator: one canonical `Idempotency-Key` and name-only body drive SQLite begin, UUID-only real JGit readiness, aggregate/WAL `READY` completion, deterministic 201/relative `Location`/self-only body, and byte-identical completed replay with zero repeated effects. Repository listings use the authoritative route projection; the production POST never invokes legacy `GroupCatalogService.createRepository` or writes `RepositoryRow`. The browser HAL client keeps pending keys only in client-instance closure memory, keyed by exact advertised href and serialized body, and reuses the key after a lost response. Focused `REQ-WEB-022` is GREEN at 1 scenario/32 steps and final full verification is 14,022 executions with zero failures/errors; frontend verification is 16/16 focused, 232/232 full, and production-build GREEN. `REQ-WEB-022` deliberately remains `@partial`: anonymous/body/name/malformed-route handling, changed-principal and changed-parent public variants, sibling/parent/infrastructure problem mappings, failure recovery, actual restart, startup/scheduled reconciliation, public packaged/live-socket deployment, residual legacy authority, and route-keyed inherited grants remain open; the four invalid-header shapes are covered separately only at `REQ-WEB-032`'s exact in-process boundary. Dual-classified `REQ-WEB-031` is now `@implemented-and-validated` at clean status commit `2ad90dda5eb8d9f7a9bd3d459c3067a953106b31` (tree `3c78153b42b08ded8753e9724cdfb753387ade85`). Implementation commit `e5115b628ef414795e6bffa077c64502d4c25da9` (tree `d42f52850e6fc4fc5399a703727d20461c2e437b`) maps the existing typed `REQ-SQLITE-012` completed-key changed-valid-name fingerprint conflict through the production in-process LOCAL `RouterFunction` to one deterministic non-disclosing RFC 9457 409. Current stable-parent reauthorization precedes comparison; the single attempt emits no READY result/201/`Location`, performs no allocation, DML, grant, JGit/readiness, governance, legacy, fallback, replacement-key, or duplicate effect, preserves exact logical/file/hosted bytes, and leaves the later original `REQ-REPO-007` replay byte-identical and effect-free. Focused GREEN is 1 scenario/31 steps and full reactor `test` reports 14,261 executions with zero failures/errors. This is not packaged, browser/UI, live-socket, or public-deployment evidence; changed-principal/changed-parent variants and the other open matrices remain separate. Dual-classified `REQ-WEB-032` is now `@implemented-and-validated` at clean status commit `df84170715fa9b5ccb86299e2b18807360af08fc` (tree `346593f7dce2a6f6c3e7bf0c8627254fa9126331`). Implementation commit `81f9279226119f5d562987965aa1f2d3bf870e4b` (tree `79d998dc7521c05dff5a860296d6fb37171a8066`) uses one private adapter-only no-message/cause/stack marker to collapse absent, multiple, malformed, and noncanonical repository-create `Idempotency-Key` shapes to the same exact five-member `REQ-API-003` safe 400. The four authenticated, stable-route-parsed in-process requests stop before body subscription or any coordinator, Namespace Catalog, JGit, governance, legacy, fallback, or success work; safe fields differ only by opaque instances and real catalog/hosted bytes remain unchanged. Focused GREEN is 1 scenario/22 steps and full verification reports 14,502 executions with zero failures/errors. This is not anonymous/body/name/malformed-route, UI/browser, packaged/live-socket, or public-deployment evidence. The corrected 27/27 `REQ-WEB-020` live browser/backend host-socket run now traverses the authoritative aggregate/JGit create path with frontend `Idempotency-Key` support. `REQ-WEB-020` nevertheless remains `@partial`: exact replay after a lost response is owned by `REQ-WEB-022`, and its own problem, failure, restart, and reconciliation evidence remains missing. Historical `.161` deployed 22/22 evidence predates this cutover, and no new deployment was performed. The current `REQ-WEB-023` nested-create acceptance construction uses the authoritative ready coordinator and projection, but remains `@partial` because its named scenario has no dedicated durable-state, idempotent-replay, failure, or restart evidence and no independent status-promotion gate. [ADR-0017](docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) remains partial. Current inventory is **21 feature files, 141 requirements, 215 concrete cases, 128 functional-tagged and 119 non-functional-tagged requirements** (classifications overlap) — 110 implemented-and-validated, 5 implemented-not-e2e-validated, 9 partial, 1 placeholder, 16 not implemented, and 0 needs-review. See the [ARC42 hub](docs/arc42/index.adoc) and [requirements appendix](docs/arc42/appendix-requirements.adoc).
>
> **Repository workspace (REQ-WEB-001/002/003):** `REQ-WEB-001/002` remain declared `@implemented-and-validated`; `REQ-WEB-003` is declared `@partial` under [`BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1`](docs/baseline-reqweb-local-labels-and-capability-depth-receipt.md), SHA-256 `22218551d38609c3dbf1d2eabf4af843668c0da9b411cd019d3c8039f232696b`, because manual user acceptance remains pending. At revision `dc50230`, the technical correction is GREEN: visible labels are `Groups / manticore / magrathea / git`, while the canonical path `manticore/magrathea/git`, UUID hash routes, and HAL identities remain unchanged. Evidence is frontend 231/231 plus production build/icon verification; focused Cucumber 3/3 consecutive runs (1 scenario/48 steps each), combined REQ-WEB-001/002/003/020 3/3 (4 scenarios/90 steps each), standalone REQ-WEB-020 PASS; and strict deployed-browser 68/68 (the prior 61 checks plus 7 local-label/capability-depth checks). The pinned [`live-browser-validation-report.json`](graphical-web-frontend/test-results/req-web-001-003-browser-e2e/live-browser-validation-report.json) has SHA-256 `73da50fd1e158106009c2f171f7e5747dea9689e1a6ecc2474372475c99a5a54`; see the [requirements appendix](docs/arc42/appendix-requirements.adoc) and [quality evidence](docs/arc42/10-quality-requirements.adoc#req-web-003-v3-quality-evidence). All seven `Planned` widgets remain absent capabilities (`implementedCapabilityCount: 0`), not forge completion. The read-only branch/tag core is now exposed through the authorization-filtered HAL GET validated by `REQ-WEB-030`, but the branch/tag selector UI remains absent and Clone/access is a separate capability. The seven-widget report at `dc50230` predates this backend relation and remains bounded UI evidence; membership/visibility admission is still required before broader collaboration claims. The live harness's ephemeral bearer and `.161` test proxy remain test-only; manual assistive-technology and broad-browser evidence remain residual. Semantic Icons retain owner authorization for Magrathea production use, while exact public-package SPDX/license text remains `needs-review`.
>
> **Test-only no-login visual preview:** [`BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1`](docs/baseline-visual-preview-no-login-receipt.md) is validated only as an accelerated visual-test boundary. The separate preview opens at `http://192.168.5.161:8083/app/index.html#/groups` without browser login or credential entry while backend LOCAL security remains enabled and the test proxy attaches short-lived authorization only to proxy-to-backend requests. Chrome 151 passed 79/79 checks over real HAL/JGit/SQLite-backed fixture data, with 514 browser requests audited and no browser credential material, authentication-endpoint request, mutation, required-request failure, or unexpected console/page error. This is not an anonymous API, production proxy/container, packaged-backend deployment, or requirement promotion: `REQ-WEB-003` and `REQ-WEB-020` remain `@partial`. See the [ARC42 evidence boundary](docs/arc42/index.adoc#no-login-visual-preview-status) and [specialist summary](graphical-web-frontend/test-results/no-login-visual-preview/summary.md).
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
