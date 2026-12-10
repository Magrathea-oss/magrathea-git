# External identity for an independent reviewer

The installation owner can assign a local principal to the exact issuer and subject of an external reviewer. A reviewer presents their own signed access token to a separately configured OIDC listener. The no-login development web still attributes every browser session to the same local operator. A second approval on the protected sample requires a repository grant and an authenticated Code Review submission. The owner can now grant read and assign the PR, then the reviewer can approve the inspected revision. [Assigned review workflow](assigned-pull-request-review.md).

## Operator commands

Use the issuer and subject supplied by the identity provider for this installation. The directory must already belong to the operating-system user and have mode `0700`. Stop a development service holding the installation lock before the command. Configure the OIDC reader's `magrathea.oidc-authentication.binding-database` to use `oidc-bindings.sqlite` in this directory. Operators using a different binding database must target the intended store when configuring the listener.

```sh
jar=bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
data_dir="$(realpath ../magrathea-review-lab)"
issuer='https://identity.example.org'
subject='reviewer-42'
java -jar "$jar" oidc-binding enable --data-dir "$data_dir" --issuer "$issuer" --subject "$subject"
java -jar "$jar" oidc-binding disable --data-dir "$data_dir" --issuer "$issuer" --subject "$subject"
```

Enable prints the assigned UUID. Repeating it or restoring a disabled pair returns the original UUID. Disable retains the assignment. A second disable also succeeds. An unknown subject receives no assignment from disable. Issuer spelling and Unicode composition are significant. On an admitted `GET /api`, OIDC discovery returns the immutable `principal` and a same-origin self link. A cryptographically valid token whose pair is disabled receives HTTP 403 on its next request.

## Ownership and consistency

Identity and Access owns the exact `ExternalSubjectKey` value and its durable association with an immutable local UUID. The SQLite table is a current-state repository. Its primary key is the issuer/subject pair. The application service supplies a candidate principal for a first assignment. The write adapter holds the installation lock, applies the transition on bounded SQLite capacity and returns the committed identity. Previously assigned UUIDs survive restarts and revocation. A legacy inactive row without an assigned UUID receives one on explicit activation. The read adapter resolves current binding state after token verification. Namespace Catalog and Code Review own resource permission and approval state. [Application service](../../identity-access-reactive-application/src/main/java/works/magrathea/git/identity/access/application/ManageExternalPrincipalBinding.java), [owner command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ExternalBindingCommand.java), [write adapter](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalBindingAdministration.java).

## Verification

The new Cucumber story reached production dispatch and initially fell through to web startup. A second failure exposed the OIDC discovery regression after a signed token passed admission. The historical admission suite also required its real cleartext test listener to bind explicitly to loopback. A separate negative case showed that Java accepted a shortened, malformed UUID on legacy reactivation. The corrected writer rolls that transaction back. [Executable stories](../../src/test/resources/features/stateless-local-and-oidc-security.feature), [reviewer acceptance steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ExternalReviewerBindingSteps.java).

The integration test uses a real HTTPS test issuer, a trust store, issuer-published signing keys and the production WebFlux listener. It checks two Unicode-distinct users, repeated enable/disable, reuse of the same valid token across revocation, restoration, historical records and installation lock exclusion. Testing with the deployment's actual identity provider remains open.

The executable also passed independent process checks. Three competing JVMs attempting to enable one pair converged on one UUID after retry. A held OS file lock, a world-readable database, a hard-linked database, a symbolic database link and a symbolic rollback journal all caused refusal. The data directory contained spaces, `#` and `?`. A separate packaged listener admitted two external reviewers with RS256 tokens issued against an isolated HTTPS metadata and JWKS server. Both UUIDs survived listener restart.

On a stopped copy of the governed sample, the authenticated reviewer's attempt to approve the observed source and target commits received HTTP 403. Reopening the regular no-login application showed the operator's original approval, both required checks successful, a clean merge assessment and one of two required approvals. The target branch retained its original commit. That identity-only check establishes the starting condition for the subsequent assigned review. [Protected sample merge](assigned-pull-request-review.md).

The focused Maven run selected the binding story and all seven examples in the existing OIDC admission outline. The full Maven reactor passed all 27 modules in 8 minutes 49 seconds. Its 217 Surefire XML reports contain 487 executed tests, including 275 acceptance cases, with zero failures or errors. The graphical frontend passed 358 tests in 37 files. The C4 workspace exported to JSON and its OIDC component view contains the installation owner, binding writer, read adapter and installation lock.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqAuth008AcceptanceTest,ReqAuth004AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome" \
  ./mvnw -o -B --no-transfer-progress verify
git diff --check
```

The independently exercised executable had SHA-256 `20b727d4285f5d641ebbffe3516c1cdcfa6b3e01c63bf06e7dd5784e37007a5e`. The following hashes identify the retained qualification logs.

| Verification | SHA-256 |
| --- | --- |
| Owner-command RED | `6864720c10461c5a400d629f87bf89c084fe04c68f095dc75776ce5db6d5ad76` |
| Legacy-identity RED and historical OIDC suite | `23c325b623e29c9e9b695259b8cc7744aaa89f4fdb63dc20e537dc4c21c3d3cb` |
| Focused Cucumber suites | `fc1b60c55b285e8c82e7577cc3d4d1ffd3102f4fed19799c3b35480fa23ae1c5` |
| Packaged command and file ownership | `fffa3c230d3a5ebfd6edc0cf60260845d3e45d0882f2b7321dffe93499a1889d` |
| Packaged OIDC restart | `f00a6cd832acbe4afab9f8a0f6e34501b2bbee94adbe27169ab61b773c3e36a1` |
| Governed sample with both postures | `6883c63a288226ac9c8318615c0314b091dc1624770345caf45aebbd5e3a5b0a` |
| Full reactor | `519278a07fb027f11441977dc43eac549d92317cc65e8d6127c7aeac8f2c4cda` |
