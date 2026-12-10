# R-101 Security Startup Validation Evidence

**Disposition:** the original R-101 gap is resolved at the production HTTP startup boundary. Security mode and transport validation now runs for a real Spring `WebServerApplicationContext` before `finishRefresh()` starts the HTTP listener. This does not establish the full security-operation matrix, homelab deployment, or release readiness.

## Production change

`SecurityValidationConfiguration` registers a `SmartInitializingSingleton` startup hook. For a real `WebServerApplicationContext`, the hook derives the configured mode, HTTP bind address, TLS protocol/material facts, and OIDC/local-mode configuration indicators, calls the existing aggregate `validate(...)`, and throws `IllegalStateException("Security startup validation failed: ...")` on a typed failure. Non-web contexts do not perform HTTP listener validation. TLS material checks require readable regular files, owner-read permission, no group/other permissions, and no symlink.

The canonical Story-BDD case in `stateless-local-and-oidc-security.feature` starts the production `MagratheaGitApplication` with security disabled and cleartext bound to `0.0.0.0`. It requires the aggregated failure and verifies the selected port is still unbound. The 12-row mode/transport/TLS/OIDC validator matrix is `REQ-SEC-001`; the real production startup integration is separately tagged `REQ-SEC-002` so the two behaviors have independent requirement identities.

## RED/GREEN and reactor evidence

- Meaningful RED (historical pre-split, now owned by `REQ-SEC-002`): the production application started with the deliberately invalid `NONE` + cleartext all-interface configuration instead of failing closed. The scenario failed with `Expected production startup to reject the unsecured listener, but it started`. Local captured log: `/tmp/pi-bash-75c3458e3446ea24.log`, SHA-256 `2b1446c9d4d4bfc6d04d3305889cbb10dc4375a2e06e97df6d41f00ae69c0cce`.
- Historical pre-split focused GREEN: `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqSec001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` — 13 scenarios / 90 steps passed before production-startup integration was separated as `REQ-SEC-002`; this result is retained as chronology, not current runner attribution. Captured log SHA-256 `3bff9cb55038772b8b83b8dfee26499b13df1638598d2709705c113717f44812`.
- Historical pre-split affected acceptance reactor: `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` — BUILD SUCCESS across 26 projects; Surefire reported 18,481 tests, zero failures, zero errors. Captured log SHA-256 `2b572bee54c8d7c347209b307ab7d76040bc308c246abd8c57de9e51a854dfb7`.
- Historical pre-split full reactor: `./mvnw -o -B --no-transfer-progress verify` — BUILD SUCCESS across 26 projects; Surefire reported 18,481 tests, zero failures, zero errors. Captured log SHA-256 `032049d995ba841c54b5df2942ec2a001e2a06d86d5e570fd06c2a0eb8772034`.
- Executable package: `./mvnw -o -B --no-transfer-progress -pl bootstrap-application -am -DskipTests package` — BUILD SUCCESS. The Java 21 executable JAR is `bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar`, SHA-256 `1bab025e55e6365a5c71322be40fedc0f2e69f80d1572449f1c0f475e3310ed9`.

## Current requirement-split validation

After splitting the production startup integration into `REQ-SEC-002`, the current focused command `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqSec001AcceptanceTest,ReqSec002AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` passes `REQ-SEC-001` at 12 scenarios / 84 Gherkin steps and `REQ-SEC-002` at 1 scenario / 4 steps (13 scenarios / 88 executed Gherkin steps total). The focused run is BUILD SUCCESS across all 26 reactor projects. Its captured tool output is `/tmp/pi-bash-ac08a44a69a63f13.log`. At the R-101 verification checkpoint, the official Cucumber inventory command and Java 21 parser reported 21 features, 157 unique requirements, 2,233 source steps, 231 concrete cases, F144/NF135, 126/5/9/0/1/0/16/0 effective status totals, and zero parse errors. The first post-split full acceptance run reached `ReqWeb020AcceptanceTest` but failed with `IllegalStateException: CDP Runtime.evaluate timed out` (captured at `/tmp/pi-bash-521678ad22fa3144.log`, SHA-256 `a9dadc086c15856da6e72cec8ad080d324820fb121b7e922cc0bf794647f3a91`). The isolated `ReqWeb020AcceptanceTest` then passed 1 scenario/27 steps (`/tmp/pi-bash-92206eecc74597b5.log`, SHA-256 `4893e7238d08a681273a00ef00e82a425fbe2500a21a3b85c539cfa125697512`), and the full acceptance reactor retry passed all 26 projects: 18,630 tests, 0 failures/errors, 18,445 skipped (`/tmp/pi-bash-02600e05e10a37b9.log`, SHA-256 `e43d91c82b067184e972309c6f1cdd18c771bc74c69bac11e0be4759eaa48f55`). Full `./mvnw -o -B --no-transfer-progress verify` also passed all 26 projects with the same Surefire totals (`/tmp/pi-bash-8b42e4041127a90b.log`, SHA-256 `32d2d4188323d7c2885b957ed646fac9b990aaba97a01f6d4e134f1b4faf34cf`).

## Earlier packaged runtime (prior artifact)

The packaged JAR above was launched with Java `21.0.12.1`, the `container` profile, and a fresh isolated copy of `/tmp/r110-package-api-ssh-data`; neither homelab storage nor the prior R-110 evidence data was changed. HTTP bound to `127.0.0.1:18080` and SSH to `127.0.0.1:12222` under explicit `LOCAL` mode and loopback cleartext.

The packaged runtime checks passed:

1. Production `GET /api` and LOCAL credential exchange.
2. Byte-identical completed idempotency-key replay and unchanged `Location`; the listing retained exactly one stable `RepositoryId`.
3. External Git clone using the enrolled key for the authorized principal, then push of commit `3d44729a2db2cf019d1f8d3187d41cf83039883b` over the real SSH socket.
4. Authenticated REST ref discovery returned the same stable `RepositoryId`, canonical route `platform/r110-package-e2e`, default `main`, and pushed commit.
5. A separate accepted SSH key with no current READ or PUSH grant for that `RepositoryId` was denied both `git-upload-pack` discovery and `git-receive-pack`; its stdout was empty and the authorized ref remained unchanged. No administrator fallback was used.
6. SIGTERM completed Spring graceful HTTP shutdown; both test listeners were absent afterward.

The captured packaged-runtime log is `/tmp/r101-package-api-ssh-runtime.log`, SHA-256 `22be14f489a997c267e4d25db39d59e6b61cbd9fb9b05ba311952184008c037c`. Test data and the credential file remain outside the repository and are not part of this evidence file.

## Current packaged runtime revalidation (2026-10-24)

The current host executable was rebuilt with `./mvnw -o -B --no-transfer-progress -pl bootstrap-application -am -DskipTests package`; SHA-256 is `838d52f6f3dd048de3f1b6a5e849cbd72f6c1e259019fb99c107f41e0755f69e`. It was launched with Java `21.0.12.1`, the `container` profile, valid LOCAL loopback-cleartext settings, and a new owner-only copy of isolated test data at `/tmp/r101-current-package-data`. HTTP bound to `127.0.0.1:18080` and SSH to `127.0.0.1:12222`; no homelab data was accessed and no manual `chmod` was used.

The current artifact returned 200 from `GET /api`, completed LOCAL credential exchange and byte-identical exact replay with unchanged `Location`, and returned an authenticated REST ref inventory matching the existing SSH-pushed commit. A real SSH clone and push advanced `refs/heads/main` to `1ad1a98742f2bb5c1f6cfd5892607ec0b7e1580c`; `git ls-remote` verified the same object ID, then SIGTERM completed graceful shutdown and both listeners were absent. Captured log: `/tmp/r101-current-packaged-runtime.log` (SHA-256 `cdb749149beb35154ccc04d5f92cf26a70bc7a77bbb7db9262e68a1b76fc0b33`). This specific copy did not repeat current-grant denial; a separate fresh-copy denial revalidation against the same current JAR is recorded below.

The Dockerfile builds local image `magrathea-git:roadmap-2026-10-24` (image ID `sha256:7001980ca865e4da0c71abfe932fdb9a341fdc98585e0d90f95fa8592ce5d5e8`; embedded executable JAR SHA-256 `73cf759808d6fe4faa3af6ca9ba744409567c3cf5cc6b3aabf104c853833b34b`), and the image received a bounded runtime test as its declared unprivileged UID `10001:10001`. It used a dedicated copy of test data, owner-only (`0700` directories / `0600` files) and loopback-only listeners; no manual `chmod` or homelab data was used.

The first image process performed LOCAL credential exchange and created `platform/magrathea-r101-image-1792804603` as READY (`RepositoryId` `24e91d64-0869-4f38-8cf0-9deb6ab47903`, `Location` `/api/repositories/24e91d64-0869-4f38-8cf0-9deb6ab47903`). The response bytes are retained outside the repository at `/tmp/r101-docker-created-response.bin` (SHA-256 `7958f6b8fc5a5a96c3880a2939c5c3601efa87e20fdd7aa006512fbe4baaa7df`); metadata is `/tmp/r101-docker-created-repository.json` (SHA-256 `086e16164bf01a853461df8861be25b06ac27a0a45688d2283e4a94ea8f5d9ef`). A later container process on the same test volume performed an authorized SSH clone and push, advanced `refs/heads/main` to `4c7a52d19c99e583dd0ea9bbbae8cfb95dd52459`, and the authenticated REST ref projection matched it. After stopping and starting that container with the same volume, exact completed-key replay returned byte-identical response and unchanged `Location`; the stable `RepositoryId` and pushed ref remained present. Graceful shutdown left neither listener bound. Captured final container log: `/tmp/r101-docker-image-runtime-final.log`, SHA-256 `094e4ede43a9e118881959c39d11bdf07ec1914e0c5d06f1df88790ccc19d0b9`.

The current host JAR also passes a second distinct REST creation against the exact persisted parent `GroupId` `ac8e86a1-a7e3-4a87-bf63-b775f283e80e`: group repository listing returned 200 with the create affordance, the existing exact replay returned 201 with byte-identical body/Location, and a distinct new name returned 201 READY with one matching listing entry (`RepositoryId` `80487461-df3d-4240-8c4e-106fdb1c3e3a`). Captured application log: `/tmp/r101-current-create-validation.log`, SHA-256 `4e24bfbf26f5ab0473cef70db9663f2be791d6e84209fec251ca9418495edeff`. Some exploratory requests used a mistyped parent ID (`...4a4a...`) and correctly returned denial/not-found; those were corrected to the persisted ID (`...4a87...`) and are not treated as production failures.

These are local packaged-artifact/container results, not deployment or homelab acceptance. The current host JAR and current Docker image have both now been independently exercised for no-current-grant SSH denial on isolated copies; the bounded evidence follows below.

### Current Java 21 JAR no-current-grant SSH denial revalidation (2026-10-24)

The same current host JAR (SHA-256 `838d52f6f3dd048de3f1b6a5e849cbd72f6c1e259019fb99c107f41e0755f69e`) was rerun under OpenJDK `21.0.12.1` against a fresh `cp -a` isolated copy of the prior test fixture; owner-only file modes were preserved and no `chmod` or homelab data was used. The production HTTP `/api` returned 200, and the SSH listener was explicitly observed bound on loopback before any Git probe.

The active accepted public key mapped to principal `r109`. For stable `RepositoryId` `80487461-df3d-4240-8c4e-106fdb1c3e3a` (`platform/magrathea-r101-current-repeat`), the fresh read-only SQLite inspection found zero direct READ/PUSH grants for `r109` and zero inherited group READ grants; the key itself remained active. After public-key authentication, real `git ls-remote` (`git-upload-pack`) and `git push` (`git-receive-pack`) were both rejected by the application with `SSH request rejected` (exit 128); upload-pack stdout was empty. The requests did not fail due to connection or route errors. A full target repository path/mode/content-digest snapshot was identical before and after (snapshot SHA-256 `c5852582ec4b1692158702ef8af84c1ed77d195fb5cf501f38c05e29e098fc15`), proving no refs or repository files changed. SIGTERM completed graceful shutdown and both listener ports were released.

The test log is `/tmp/r101-current-no-grant-runtime-20261024043131.log` (SHA-256 `3b6bbe5a3705f2d27f4f1b02c3c6e758faf907d6a04e5a405cd9f63d9a10c68f`); the captured Git stderr files are under `/tmp/r101-current-no-grant-work-20261024043131/`. An earlier invocation whose SSH listener settings were ineffective returned connection-refused and is excluded; the successful rerun checked the live SSH bind and authenticated sessions before interpreting denials. The corresponding current Docker-image denial check is recorded below; neither local run establishes homelab acceptance.

### Current Docker image no-current-grant SSH denial revalidation (2026-10-24)

Image `sha256:7001980ca865e4da0c71abfe932fdb9a341fdc98585e0d90f95fa8592ce5d5e8` (embedded JAR SHA-256 `73cf759808d6fe4faa3af6ca9ba744409567c3cf5cc6b3aabf104c853833b34b`) was started under its declared UID/GID `10001:10001` with Java 21 on a fresh isolated bind-volume copy. The copy retained `0700` directories and `0600` files; ownership was assigned to the service UID without changing modes or using `chmod`. The container used host networking with explicitly loopback-bound HTTP and SSH listeners, and both live binds were checked before requests; `/api` returned 200.

The same active key/principal and target stable `RepositoryId`/canonical route described in the preceding host-JAR test were used. Read-only inspection confirmed zero current direct READ/PUSH and inherited READ grants for `r109`, with its accepted key active. Authenticated `git ls-remote` and `git push` were both rejected by the image runtime as `SSH request rejected` (exit 128); upload-pack stdout was empty. Neither was a connection or route failure. The complete target repository path/mode/content snapshot was byte-identical before and after (snapshot SHA-256 `c085965dfc955bcb5dcdf599bdab4bec8551a1efdffde68ae0ae05fae1a9fc7f`). `docker stop` completed graceful shutdown and both loopback listener ports were released.

Container log: `/tmp/r101-docker-current-no-grant-runtime-20261024043551.log` (SHA-256 `e7c4ce441ee3d63fae715de29ae405047a52f582687b6044e821b672f43bf301`); request stderr and before/after snapshots are under `/tmp/r101-docker-current-no-grant-work-20261024043551/`. An initial host-network invocation omitted `SERVER_ADDRESS=127.0.0.1`; the production security startup gate correctly rejected cleartext `0.0.0.0` before bind, so it is excluded. The corrected run explicitly configured and observed loopback binds. This remains local runtime evidence and does not validate Docker bridge/NAT publication or homelab deployment.

## Verify security startup on the v0.1 candidate

The candidate image configuration was `sha256:59f19cf556f8129bfb23d4deadb67ea14012316304809bb2af3cd641f832ca6e`.
The probe verified the embedded executable SHA-256
`bae795a129cda5f5c4bb46c2394a9945c28b533f875caebdaa4da3c196539e59`
before starting a private rootless bridge. Each startup used its own copy
of an owner-only installation initialized by the packaged offline command.
Ports published only to host loopback.

Seven unsafe configurations exited before Netty started or served HTTP:
missing security mode, missing open-access acknowledgement, mixed open and
LOCAL bearer modes, non-loopback cleartext in each posture, a private key
readable by the group, and a symlinked private key. The successful control
bound TLS 1.3 to the container interface. A client that trusted the fixture
certificate discovered the credential exchange, authenticated and used the
issued bearer to read the protected catalog. An anonymous catalog read before
and after the exchange returned 401. The exchange set no cookie and the
runtime used UID 10001. The test removed its containers and network.

The canonical `REQ-AUTH-001/002/003/005/007` and `REQ-SEC-001/002/003`
suites passed 35 scenarios and 494 reported steps. They cover administrator
initialization and offline recovery, bearer admission, the acknowledged
development browser, and startup refusal. These results qualify the local
candidate with fixture TLS. Live deployment still requires verification
with the selected HTTPS name, certificate and installation data.

```sh
run=$(cat target/keyboard-release-security-location)
candidate=$(cat target/keyboard-release-candidate-location)
(cd "$run" && sha256sum --check SECURITY.SHA256SUMS)
TMPDIR="$run/canonical-tmp" python3 "$run/probe-image-security.py" \
  "$(mktemp -d "$run/image-recheck.XXXXXXXX")" "$candidate"
```

| Evidence | SHA-256 |
| --- | --- |
| Canonical security suites | `008405f4eb9f555f5b5acb50396169de20a0aa2f49554d552719515999c18a2d` |
| Candidate image startup probe | `a78b34590ed4fbdfce211f278f051d1519b73066498e6c29ef51dbbc6c0d4edd` |

[Offline candidate](historical-graphical-cutover.md#package-the-keyboard-verified-candidate).

## Remaining security boundary

The production wiring gap identified by R-101 is closed. The v0.1 probe
adds a trusted TLS handshake to the container interface and live authentication
on the isolated bridge. TLS-material ownership on the selected target,
the live listener and pre-bind OIDC metadata/JWKS access remain open.

In particular, the current `OidcPreBindValidator` performs HTTPS URI and issuer-host consistency checks; its source describes the metadata check as simulated and it does not fetch metadata/JWKS during this startup hook. Real trusted metadata/JWKS acquisition is separately validated in OIDC request admission, not as a pre-bind network fetch. Keep these broader TLS/OIDC and deployment gaps under R-40/R-44; this evidence does not close them. A later R-110 follow-up validated owner-only runtime behavior on the homelab host against an isolated data copy; active deployment and credentialed clone/push remain unverified. All unrelated roadmap blockers remain open.
