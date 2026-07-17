# Evidence summary — ExternalSubjectKey exact sequence identity

- Episode: `0033-external-subject-key-exact-sequence-identity`
- Trace: `482d5ae1-a827-4a9c-b0b6-7a1d16d806d4`
- Capture: `RAW_EVENT_STREAM`, 347 sealed events
- Requirement slice: `REQ-AUTH-004-SPEC-001`
- Subject: `works.magrathea.git.identity.access.domain.ExternalSubjectKey`

## Provenance

Before baseline, JavaSpec selected `1.0.0-RC4-dev-3790931` from the exact Maven JAR whose SHA-256 is `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`. The initial commit/tree were `844ca8a7f82e777d0e19c2a2b44a9019043065fb` / `0c96007e916af74073eddccf890e130b777e7976`.

The subject and specification were both absent. `javaspec describe` created the initial specification and explicitly reported that no production class was generated. The first specification edit replaced that generated placeholder with one exact pair-identity example. Missing-production RED and the subsequent generation dry-run both explicitly wrote no production file.

The first production creator was tool call `call_YfIATUWuGe1uX5oZ7GeXKahW|fc_0280a6ae74be006b016a5972d46fd881919a148250c1da9dd9`, which reported:

`Generated record skeleton: src/main/java/works/magrathea/git/identity/access/domain/ExternalSubjectKey.java`

The generation report records both writes as applied, zero pending generation work, and no pending stubs. Compilation then exposed a JavaSpec DSL collision between inherited `subject()` and the record component name. One specification-only correction used `configured.subject()` directly without changing production shape or behavior.

## RED / GREEN

- Corrected pre-authoring Java 21 baseline: 5/5 passed.
- RED: selected JavaSpec found missing `ExternalSubjectKey`, exited 1, and wrote no production file.
- Generated run: exact record skeleton created; compilation then failed only on the DSL collision.
- Focused GREEN: 1/1 passed.
- Complete subject GREEN: 1/1 passed.
- Full domain JavaSpec GREEN: 6/6 passed.
- `./mvnw -q -pl identity-access-domain verify -Dstyle.color=never`: exited 0.
- Final generation report: `NO_CHANGES`, zero pending work/stubs.

## Scope

Exactly two pure-domain files were created:

- Production SHA-256 `eeeeec6873361656be77c38a0db4d98fe1a5234f1fabc241328b6e89fb10f296`
- Specification SHA-256 `a03677025ca7c4463e236d48a4ae1c98c8c9ffb5ac89a0c1237ef95135b83605`

The one example proves equality only for the same decoded issuer and subject strings, and distinction for issuer case, subject case, and composed `Å` versus decomposed `A\u030A`. No URI normalization, Unicode normalization, validation, bounds, activity state, persistence, JWT/HTTPS, application, adapter, or Story behavior was added.

The seal-bound tracked patch contains only pre-existing Story work because the two behavior files were untracked. `bounded-behavior.patch` is the exact reversible two-file delta. Independent curator review remains required; no self-promotion, reward, RL sidecar, preference artifact, or evaluation case was emitted.
