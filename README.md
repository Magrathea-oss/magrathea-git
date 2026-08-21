# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original GitHub-familiar web experience, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP is implemented and externally validated at the production host-socket boundary. The original Magrathea graphical forge shell is now implemented as a same-origin vanilla management SPA — create-root-group → create-subgroup → create-repository via advertised HATEOAS affordances, post-create live reload, and truthful loading/empty/offline/truncated states — with observed frontend GREEN (`npm test` 45/45 (8 files) + Vite build), a GREEN management acceptance suite (1 scenario/27 steps against the real `NamespaceCatalogRestHandler`), and browser E2E BROWSER_E2E_PASS 22/22 on a deployed `magrathea-git:0.1.0-reqweb020-final (ad0fecf779f6)` LOCAL-auth container with a real admin JWT memory-only bearer. `REQ-WEB-020` is declared `@implemented-and-validated` in Gherkin after the independent requirements-quality-reviewer PASS at `f2b3c4b` (baseline `BL-REQWEB020-SPA-UI-v1`, matrix SATISFIED, no findings); deployment TLS, assistive-technology manual E2E, and a login UI remain separate release-journey gaps; real admin JWT issuance is E2E-validated via the deployed LOCAL credential-exchange (`POST /_internal/local-credential-exchange`). The current Gherkin inventory has **21 feature files, 125 requirements, and 198 concrete cases**; 111 requirements are functional-tagged and 103 are non-functional-tagged (overlapping). Status totals are 98 implemented-and-validated, 5 implemented-not-e2e-validated, 5 partial, 1 placeholder, 16 not implemented, and 0 needs-review. ADR-0016 remains Accepted with substantial but incomplete governance implementation evidence. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) and [ADR-0016](docs/adr/0016-unify-repository-governance-around-a-capability-complete-workflow-neutral-policy-model.md).
>
> **Repository code-view + PR slice (REQ-WEB-001/002/003):** the repository-browsing REST surface is implemented — `RepositoryBrowsingRestHandler` exposes `GET /api/repositories/{repositoryId}/tree|file|commits` (tree/blob/commits) behind `authenticated()` and `RepositoryReadAuthorizationPort`, and `PullRequestRestHandler` exposes `GET /api/repositories/{repositoryId}/pull-requests` (open-PR listing via `ListOpenPullRequestsPort`) and `/pull-requests/{pullRequestId}` (PR detail via `LoadPullRequestPort`), resolving the stable repository identity before authorization and re-authorizing reads at execution time. The repository detail HAL advertises additive code-tree/commits/pull-requests nav rels where the `pull-requests` rel now resolves to a real handler. The same-origin vanilla SPA adds a GitHub-familiar repository page (Code / Commits / Pull-requests tabs, one-level file browser, decoded blob, bounded commit list) and a live Pull-requests section (open-PR listing, PR detail identifying engineering/platform/road-runner + PR number, preserved repository context, return to Code) with ORIGINAL Magrathea branding and no GitHub/GitLab/Octocat/Tanuki marks. Evidence is `implemented-and-validated`: commit `417ae60` exposed the repository-detail route to authenticated principals (`LocalAuthenticationConfiguration` allowlist, REQ-AUTH-006) and is verified GREEN by `ReqAuth006AcceptanceIT`; commit `44de9b2` ran a live browser E2E against the REAL deployed backend on machine `.161` with `LIVE_BROWSER_E2E_PASS` 19 checks GREEN (real JGit tree/blob/commits + a real SQLite open PR 42, status OPEN, via the auto-auth proxy on `http://192.168.5.161:8083/app/index.html`). Supporting evidence: REQ-WEB-001 Cucumber scenario GREEN (9/9), REQ-WEB-AUTH-001 context GREEN, test-compile PASS (commit `4184e96`), npm 67/67 + build + test-compile PASS (commit `95b9253`), REQ-WEB 010-028 regression GREEN, and an earlier local-harness browser E2E (21 checks GREEN, REST browsing + PR endpoints stubbed). A REQ-WEB-003 visual-resemblance + link-integrity refinement (baseline `BL-REQWEB-GHFAM-VISUAL-v1`) is now observed `implemented-and-validated`: the deployed SPA visually evokes a GitHub/GitLab-familiar forge (light surface `--canvas:#f6f8fa`/`--surface:#fff`, blue links `--accent:#0969da`, GitHub-style repository page, planned items non-interactive) with ORIGINAL Magrathea branding and no-vendor-marks guaranteed, and advertised navigation/file-entry/entity-card/breadcrumb links are wired (AC-VIS-1/AC-LINK-1/AC-LINK-2; 73 unit tests GREEN, live browser E2E 26 checks GREEN against deployed `.161` via proxy 8083 with a real backend, no stubs: `brandLinkWorks`, `catalogLinkWorks`, `anchorInventoryComplete` added to the prior 23-check run). REQ-WEB-001/002/003 are declared `@implemented-and-validated` in the [requirements appendix](docs/arc42/appendix-requirements.adoc). The deployed `.161` backend also carries a seeded demo catalog `manticore/magrathea/git` (root group `manticore` -> subgroup `magrathea` -> repository `git`) browsable end-to-end.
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
- [Gherkin backlog](src/test/resources/features/README.md)
- [C4 model and default-view workflow](docs/arc42/index.adoc#c4-viewing-workflow)
- [Authoritative Structurizr workspace](docs/c4/workspace.dsl)
