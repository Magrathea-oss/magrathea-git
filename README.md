# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original Magrathea web experience with GitHub/GitLab-familiar information architecture and interaction conventions, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP and same-origin management SPA retain bounded external evidence; `REQ-WEB-030` remains implemented-and-validated for read-only authorized HAL reference discovery. At clean status revision `550d5a0420a8f1bb3917b973baf08993b99c8030`, `REQ-REPO-007` is implemented-and-validated for exact reconstructed `COMPLETED`/`READY` creation-result replay: fresh production creation-process, fingerprint, and SQLite instances reauthorize the current stable parent, recompute the fingerprint, validate one coherent read-only transaction without consulting mutable direct grants, and emit one post-commit `REPLAYED`/`READY` result with zero repeated allocation, DML, Git/readiness, governance, or legacy effect. At requirements revision `e943c8a74eb2042388d173eeeb295dbf92608cfa`, `REQ-WEB-022` now specifies the planned production in-process `RouterFunction` + LOCAL-security cutover: one required canonical `Idempotency-Key`, a name-only body, exactly one ready-creation coordinator delegation, authoritative SQLite begin, UUID-only real JGit readiness, `READY` completion, and byte-identical completed-result REST replay with deterministic 201/`Location`/body and zero duplicate effects; neither Repository Governance nor legacy creation participates. `REQ-WEB-022` remains `@partial` with no new RED/GREEN. Problem mappings, actual restart and failure recovery, scheduled reconciliation, UI/browser behavior, packaged validation, and live-socket validation remain later; `REQ-WEB-020/023` and [ADR-0017](docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) remain partial. Current inventory: **21 feature files, 139 requirements, 213 concrete cases, 126 functional-tagged and 117 non-functional-tagged requirements** (classifications overlap) — 108 implemented-and-validated, 5 implemented-not-e2e-validated, 9 partial, 1 placeholder, 16 not implemented, and 0 needs-review. See the [ARC42 hub](docs/arc42/index.adoc) and [requirements appendix](docs/arc42/appendix-requirements.adoc).
>
> **Repository workspace (REQ-WEB-001/002/003):** `REQ-WEB-001/002` remain declared `@implemented-and-validated`; `REQ-WEB-003` is declared `@partial` under [`BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1`](docs/baseline-reqweb-local-labels-and-capability-depth-receipt.md), SHA-256 `22218551d38609c3dbf1d2eabf4af843668c0da9b411cd019d3c8039f232696b`, because manual user acceptance remains pending. At revision `dc50230`, the technical correction is GREEN: visible labels are `Groups / manticore / magrathea / git`, while the canonical path `manticore/magrathea/git`, UUID hash routes, and HAL identities remain unchanged. Evidence is frontend 231/231 plus production build/icon verification; focused Cucumber 3/3 consecutive runs (1 scenario/48 steps each), combined REQ-WEB-001/002/003/020 3/3 (4 scenarios/90 steps each), standalone REQ-WEB-020 PASS; and strict deployed-browser 68/68 (the prior 61 checks plus 7 local-label/capability-depth checks). The pinned [`live-browser-validation-report.json`](graphical-web-frontend/test-results/req-web-001-003-browser-e2e/live-browser-validation-report.json) has SHA-256 `73da50fd1e158106009c2f171f7e5747dea9689e1a6ecc2474372475c99a5a54`; see the [requirements appendix](docs/arc42/appendix-requirements.adoc) and [quality evidence](docs/arc42/10-quality-requirements.adoc#req-web-003-v3-quality-evidence). All seven `Planned` widgets remain absent capabilities (`implementedCapabilityCount: 0`), not forge completion. The read-only branch/tag core is now exposed through the authorization-filtered HAL GET validated by `REQ-WEB-030`, but the branch/tag selector UI remains absent and Clone/access is a separate capability. The seven-widget report at `dc50230` predates this backend relation and remains bounded UI evidence; membership/visibility admission is still required before broader collaboration claims. The live harness's ephemeral bearer and `.161` test proxy remain test-only; manual assistive-technology and broad-browser evidence remain residual. Semantic Icons retain owner authorization for Magrathea production use, while exact public-package SPDX/license text remains `needs-review`.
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
