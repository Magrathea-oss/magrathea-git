# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original Magrathea web experience with GitHub/GitLab-familiar information architecture and interaction conventions, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP remains externally validated at the production host-socket boundary, and the same-origin management SPA retains bounded real HAL/browser evidence. The pure Namespace Catalog `Repository` aggregate remains JavaSpec-validated (23/23), and `REQ-SQLITE-005..012` retain their bounded migration, current-state, online-begin/replay, and conflict evidence. At implementation commit `405c3c07903620f46823ad2898101b61d747e326` (tree `80765f78fb5e371fd4dad0d2801aeeb9b0c9294b`), `REQ-REPO-005` now implements-and-validates the success-only online VANILLA completion core: load the exact revision-1 `INTENT`; reauthorize immediately before Git and again before SQLite; pass only `RepositoryId` through the Namespace-to-Git ACL; provision and verify the sole URL-safe Base64-without-padding encoding of UUID text plus `.git` (the raw-UUID directory topology is rejected); verify a real empty non-symlink bare repository-format-v1 reftable JGit store with symbolic `HEAD` at `refs/heads/main`; execute the aggregate's exact `RECOVERY_REQUIRED` -> `READY` transition; and atomically commit aggregate `READY` with WAL `COMPLETED` / result `READY` / revision 2 before emitting one `READY`. The existing read adapter reaches typed `INVALID_REF`, not `STORAGE_UNAVAILABLE`, for unborn `main`, and the existing SSH protocol adapter opens upload-pack for a flush-only client. Focused evidence is 1 scenario/24 steps, SHA-256 `eb3d5fc773650e380cd91ce239fed2397fb7a950ac012636f3663b13d4150c62`; relevant regression is 17/200, the SQLite-focused checkpoint is 2/48, and full verification is PASS. Clone URI publication, fixed-username assignment in this flow, full SSH-listener E2E, REST/HAL/browser cutover, completed-result replay, failure alternatives, and reconciliation remain absent or unvalidated. Overall [ADR-0017](docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) remediation remains partial. Current inventory: **21 feature files, 134 requirements, 208 concrete cases** — 102 implemented-and-validated, 5 implemented-not-e2e-validated, 10 partial, 1 placeholder, 16 not implemented, and 0 needs-review. See the [ARC42 hub](docs/arc42/index.adoc) and [requirements appendix](docs/arc42/appendix-requirements.adoc).
>
> **Repository workspace (REQ-WEB-001/002/003):** `REQ-WEB-001/002` remain declared `@implemented-and-validated`; `REQ-WEB-003` is declared `@partial` under [`BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1`](docs/baseline-reqweb-local-labels-and-capability-depth-receipt.md), SHA-256 `22218551d38609c3dbf1d2eabf4af843668c0da9b411cd019d3c8039f232696b`, because manual user acceptance remains pending. At revision `dc50230`, the technical correction is GREEN: visible labels are `Groups / manticore / magrathea / git`, while the canonical path `manticore/magrathea/git`, UUID hash routes, and HAL identities remain unchanged. Evidence is frontend 231/231 plus production build/icon verification; focused Cucumber 3/3 consecutive runs (1 scenario/48 steps each), combined REQ-WEB-001/002/003/020 3/3 (4 scenarios/90 steps each), standalone REQ-WEB-020 PASS; and strict deployed-browser 68/68 (the prior 61 checks plus 7 local-label/capability-depth checks). The pinned [`live-browser-validation-report.json`](graphical-web-frontend/test-results/req-web-001-003-browser-e2e/live-browser-validation-report.json) has SHA-256 `73da50fd1e158106009c2f171f7e5747dea9689e1a6ecc2474372475c99a5a54`; see the [requirements appendix](docs/arc42/appendix-requirements.adoc) and [quality evidence](docs/arc42/10-quality-requirements.adoc#req-web-003-v3-quality-evidence). All seven `Planned` widgets remain absent capabilities (`implementedCapabilityCount: 0`), not forge completion. The next recommended bounded capability is clone/access plus branch/tag discovery, subject to membership/visibility admission before broader collaboration claims. The live harness's ephemeral bearer and `.161` test proxy remain test-only; manual assistive-technology and broad-browser evidence remain residual. Semantic Icons retain owner authorization for Magrathea production use, while exact public-package SPDX/license text remains `needs-review`.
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
