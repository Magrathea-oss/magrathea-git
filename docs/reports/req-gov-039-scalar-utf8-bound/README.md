# REQ-GOV-039 canonical scalar UTF-8 bounds evidence

## Scope

This report records pure-domain slices for `REQ-GOV-039`: canonical text and ordinal bounds, ordinal and revision ordering, exact full-ref admission, positive revision admission, and the exact two-value reason-source catalog with `PLATFORM`-before-`PROFILE` ordering; effect `canonicalRef` coherence for supplied `REF_REQUIRED`/`REF_FORBIDDEN` modes; and exact admission of the six closed sidecar metadata-kind codes. These slices do not complete or promote the requirement. The authoritative Gherkin scenario in `src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature` requires every canonical scalar to respect the registered `gov-limits-v1` `SCALAR_UTF8_BYTES` bound while preserving exact Unicode text. The requirement remains tagged `@not-implemented`; complete explanation construction, fact projection, schema validation, hashing roles, replacement, sidecar, runtime delivery, and Story acceptance remain absent.

- **Subjects:** `CanonicalExplanationText`, `CanonicalExplanationOrdinal`, `CanonicalExplanationRef`, `CanonicalExplanationRevision`, `CanonicalExplanationReasonSource`, `CanonicalExplanationEffectRef`, and `CanonicalExplanationSidecarMetadataKind` in `repository-governance-domain`.
- **Classification:** immutable value objects. Text identity is the exact preserved Java string, with well-formed UTF-16 and the registered 16,384 unescaped UTF-8-byte invariant. Ordinal identity is its exact canonical ASCII decimal string with the same scalar byte maximum. A full ref is an exact preserved Git ref accepted by the existing ref validator; a revision is a positive canonical ASCII decimal value, bounded and ordered through the ordinal value rules. `CanonicalExplanationReasonSource` is a closed two-code value object whose exact identity is `PLATFORM` or `PROFILE` and whose natural order is explicitly `PLATFORM` first. `CanonicalExplanationEffectRef` has the exact `(canonicalRef, refRequirement)` identity; its mode is exactly `REF_REQUIRED` or `REF_FORBIDDEN`. `CanonicalExplanationSidecarMetadataKind` is identified by one exact code among `WALL_CLOCK`, `CORRELATION_ID`, `TRACE_ID`, `HOST`, `PROCESS`, and `TRANSPORT`; the requirement defines no kind ordering.
- **Behavior:** admit exact-boundary ASCII/multibyte text, ordinals, full refs, positive revisions, exact reason-source codes, effect refs coherent with their supplied mode, and only the six exact sidecar metadata-kind codes; reject malformed, unknown, or over-limit values with stable subject errors; preserve exact Unicode without normalization; and keep the text scalar bound independent from quoted JSON expansion. Ordinals and revisions compare by digit count then ASCII digits without fixed-width parsing; reason sources compare `PLATFORM` before `PROFILE`; metadata-kind values are not ordered.
- **Decision boundary:** text preserves code units without Unicode normalization; ordinal grammar remains canonical unsigned decimal and comparison does not parse a fixed-width integer. Ordinal comparison does not establish aggregate collection order. The reason-source order is separate from each source's derived catalog ordinal and does not validate reason IDs or tuples. Effect-ref validation enforces only the supplied mode; mapping effect kinds to modes and constructing effect aggregates remain absent. The metadata-kind value defines no ordering and does not construct or validate a sidecar entry or envelope. None of these subjects implements complete-payload size or release behavior.

## RED/GREEN evidence

The meaningful RED was produced after adding only `it_enforces_the_registered_unescaped_utf_8_scalar_bound` to the existing JavaSpec:

```text
cd repository-governance-domain &&
JAVASPEC_REPO=/home/paperboy/workspace/projects/developer-tools/javaspec \
  ../bin/javaspec run --compile --profile java21 --release 21 --resolve-pom pom.xml \
  --class CanonicalExplanationText \
  --example it_enforces_the_registered_unescaped_utf_8_scalar_bound --formatter pretty
```

The single discovered example failed because over-limit multibyte text was admitted (`constructionFailure` reported that no invalid-text error occurred); exit code was 1. For a durable machine receipt, the RED was reproduced using pre-change source copied from `HEAD` into the ignored `target/javaspec/scalar-red-fixture` tree, with the authored spec unchanged. The reproduction command selected `--source-dir target/javaspec/scalar-red-fixture/src/main/java --spec-dir target/javaspec/scalar-red-fixture/src/test/java --class CanonicalExplanationText --example it_enforces_the_registered_unescaped_utf_8_scalar_bound --fail-if-no-specs` and wrote [`red-javaspec-run.json`](red-javaspec-run.json) (SHA-256 `596b4ee675cc99797473c8e3206c984919da798c7366517086d85c702dda093d`). Its generation report is [`red-generation-report.json`](red-generation-report.json) (SHA-256 `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265`): `FAILED` because the example failed, with no proposed/applied writes or pending stubs. The production behavior was then changed to count UTF-8 bytes without first allocating an encoded copy, and the scalar error message was updated to describe the bound.

GREEN evidence:

- Focused `CanonicalExplanationText` and `CanonicalExplanationIdentifier` JavaSpec run: 5 examples passed, 0 failed/broken/skipped/pending. Exact command: `cd repository-governance-domain && JAVASPEC_REPO=/home/paperboy/workspace/projects/developer-tools/javaspec ../bin/javaspec run --compile --profile java21 --release 21 --resolve-pom pom.xml --class CanonicalExplanationText --class CanonicalExplanationIdentifier --formatter pretty`.
- Full repository-governance domain JavaSpec run: 114 examples passed, 0 failed/broken/skipped/pending. It used `--constructor-policy preserve` so JavaSpec did not alter the unrelated `CanonicalExplanationHash` constructors. Exact command: `cd repository-governance-domain && JAVASPEC_REPO=/home/paperboy/workspace/projects/developer-tools/javaspec ../bin/javaspec run --compile --profile java21 --release 21 --resolve-pom pom.xml --constructor-policy preserve --fail-if-no-specs --formatter pretty --report target/javaspec/full-domain-preserve.json --generation-report target/javaspec/full-domain-preserve-generation.json`.
- The matching machine reports are [`domain-javaspec-run.json`](domain-javaspec-run.json) and [`generation-report.json`](generation-report.json). The run report SHA-256 is `ba61c2893c5e8e7d7473ab8d522d2ccb0bac04fcff53cc8b49f19535fe7f30f3`; generation outcome is `NO_CHANGES`, with 0 proposed writes and 0 pending stubs, SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea`.
- JavaSpec launcher: `1.0.0-RC4-dev-f99233c`; JAR SHA-256 `3b19c60827779a0bbf534ee71918997e24f285d87a62da58213eaf2ef266d489`.
- Normal module verification `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test`: 114 tests, 0 failures/errors/skips.

## Broader verification after the text scalar-bound change

- `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test`: 114 tests, 0 failures/errors/skips.
- `./mvnw -o -B --no-transfer-progress verify`: 26 reactor projects succeeded; 18,630 tests, 0 failures/errors, 18,445 skipped; `BUILD SUCCESS` (3m10s).
- `cd graphical-web-frontend && npm test && npm run build && npm run build:visual-preview`: 28 test files/260 tests passed; production build, icon build verification, visual-preview build and isolated-preview checks passed.
- `cd frontend && pnpm test && pnpm run lint && pnpm run format:check && pnpm run build`: 4 test files/19 tests passed; lint, formatting, TypeScript and production build passed.
- `git diff --check`: passed. `asciidoctor` rendered all 17 `docs/arc42/*.adoc` documents successfully to `/tmp/magrathea-arc42-scalar-bound-final-20261024`.

These validations do not complete `REQ-GOV-039`, prove REST/SSH or deployed runtime behavior, or resolve the external blockers in the overall roadmap.

## Ordinal scalar-bound continuation

The feature's scalar-category rule also applies to `CanonicalExplanationOrdinal`. Its accepted grammar is ASCII-only, so Java string length equals unescaped UTF-8 byte length for every valid ordinal. The baseline focused JavaSpec was 1/1 and the normal domain module suite was 114/114.

The new `it_enforces_the_registered_scalar_utf_8_byte_bound` example first produced meaningful RED: the 16,384-digit valid ordinal was accepted, but the 16,385-digit ordinal was also admitted; JavaSpec reported 1 `FAILED`, 0 broken/skipped/pending, exit 1. Durable receipts: [`ordinal-red-javaspec-run.json`](ordinal-red-javaspec-run.json), SHA-256 `b00cddb56daff6cc23d0ce70ae115ee1fd3eb43d035ec38c9ade2e1a20ac4f7d`; [`ordinal-red-generation-report.json`](ordinal-red-generation-report.json), SHA-256 `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265` (no actions/writes or pending stubs; `FAILED` because the example failed).

GREEN evidence:

- Focused scalar-bound example: 1/1 passed; complete `CanonicalExplanationOrdinal` subject: 2/2 passed. The machine receipts are [`ordinal-green-javaspec-run.json`](ordinal-green-javaspec-run.json), SHA-256 `0b6905c2b6181abe8dd8e46c544c1e39b06878f7d479cd3ec2907d5209a34c48`, and [`ordinal-subject-javaspec-run.json`](ordinal-subject-javaspec-run.json), SHA-256 `ddf77d4eb712959827232ae2669208bcd435cbbfffb88716d214f87f2b623161`. The generation report is [`ordinal-generation-report.json`](ordinal-generation-report.json), SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea`, outcome `NO_CHANGES` with no writes or pending stubs.
- Full repository-governance domain JavaSpec: 115/115 passed; report [`ordinal-full-domain-javaspec-run.json`](ordinal-full-domain-javaspec-run.json), SHA-256 `416a1c59b4f5745d18ba844bb8d774e241d5f49b07e9ea4d6ede607109a61edf`; generation report outcome `NO_CHANGES`, no writes/pending stubs.
- `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test`: 115 tests, 0 failures/errors/skips.
- Post-change `./mvnw -o -B --no-transfer-progress verify`: 26 projects, 18,630 tests, 0 failures/errors, 18,445 skipped; `BUILD SUCCESS` (3m1s).

## Ordinal natural-order continuation

A separate JavaSpec example requires canonical ordinals to compare in numeric order by digit count and then ASCII digits, including values too wide for fixed-width integer parsing. Its meaningful RED receipt, [`ordinal-order-red-javaspec-run.json`](ordinal-order-red-javaspec-run.json), records one failed example: the expected ordered values instead produced `ClassCastException` because the record was not naturally comparable (SHA-256 `ac489d3927f8a354020879cd3833b25d2a572a0ffe537eb328d805adae120a5b`). The paired generation report is `ordinal-order-red-generation-report.json` (SHA-256 `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265`): `FAILED` only because the example failed, with no proposed/applied writes or pending stubs.

After implementing `Comparable<CanonicalExplanationOrdinal>` with digit-count then ASCII lexical comparison, the focused example passed 1/1. Its GREEN receipt is [`ordinal-order-green-javaspec-run.json`](ordinal-order-green-javaspec-run.json), SHA-256 `ecaec9ebf72ca5adcb7404ddd98bffa662bb4e3e2831a159d25c7214e1b4a125`; [`ordinal-order-generation-report.json`](ordinal-order-generation-report.json), SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea`, reports `NO_CHANGES`, zero writes, and zero pending stubs. The complete ordinal subject passes 3/3 in [`ordinal-order-subject-javaspec-run.json`](ordinal-order-subject-javaspec-run.json), SHA-256 `c60d4087b563c5d5e74bcf73e8bb166c1ee4c040e068824c00c72a2b4018a5bb`. Final full-domain JavaSpec passes 116/116 in [`ordinal-final-full-domain-javaspec-run.json`](ordinal-final-full-domain-javaspec-run.json), SHA-256 `0d7620d706a2afd1dc894c30f3a418531b357583905124612abadfea385f63cf`; its generation report `ordinal-final-full-domain-generation-report.json` reports `NO_CHANGES`, zero writes, and zero pending stubs. The module test command `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test` passes 116 tests with zero failures/errors. The required acceptance-reactor command `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` also passes across the selected 26 projects: 18,630 tests, zero failures/errors, 18,445 skipped. After this ordering change, `./mvnw -o -B --no-transfer-progress verify` likewise passes all 26 reactor projects with the same totals (`BUILD SUCCESS`, 3 minutes).

This adds only scalar comparison; it does not define aggregate ordering, complete canonical explanation construction, runtime delivery, or a Story-status promotion. Gherkin remains unchanged and `REQ-GOV-039` remains `@not-implemented`.

## Canonical full-ref continuation

`CanonicalExplanationRef` is an immutable value object for nonempty exact full Git refs. It first enforces the `CanonicalExplanationText` well-formed-UTF-16 and 16,384-unescaped-UTF-8-byte scalar bound, then delegates grammar validation to `CompiledPolicyValidators.requireExactRef`. It preserves the supplied text without Unicode normalization and rejects invalid input with stable `InvalidRef`. The meaningful RED receipt, [`canonical-ref-red-javaspec-run.json`](canonical-ref-red-javaspec-run.json), records one failed example because an invalid ref was admitted (SHA-256 `ebd17db0fdddc14f4db974642a9a1d7d734b7e2c1e795da2fcab34d21cbb7ed4`). Its paired [`canonical-ref-red-generation-report.json`](canonical-ref-red-generation-report.json) is `FAILED` with zero writes or pending stubs (SHA-256 `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265`). GREEN passes the focused invalid-ref example 1/1 (receipt SHA-256 `09bf52dba676d16dc451627334f2edb9e46e29cfc121c83e659417652af0fc93`) and the complete ref subject 3/3 (receipt SHA-256 `c6956d2ab166e1811a30ce5e694af998df667521dc76adcabe70ce2ca05e9e7d`); the paired [`canonical-ref-green-generation-report.json`](canonical-ref-green-generation-report.json) records `NO_CHANGES` (SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea). The type does not model the empty `canonicalRef` sentinel or enforce effect-kind-specific empty/ref coherence.

## Positive canonical revision continuation

`CanonicalExplanationRevision` is an immutable value object for positive canonical unsigned ASCII decimal revisions. It composes `CanonicalExplanationOrdinal` validation, the 16,384-digit scalar bound, and digit-count/ASCII ordering without fixed-width integer parsing, while excluding `0`; invalid input produces stable `InvalidRevision`. Its meaningful RED receipt, [`canonical-revision-red-javaspec-run.json`](canonical-revision-red-javaspec-run.json), records one failed example because invalid revisions were admitted (SHA-256 `53013fc1f29c953d258b1d181a1ab68a89afb93987efb9a63d5ab82d8a6a3484`). The paired [`canonical-revision-red-generation-report.json`](canonical-revision-red-generation-report.json) records the generated spec support and record skeleton (2 applied writes), then `FAILED` on the example with no pending stubs (SHA-256 `50c7e7b068823a6100082eeba656236953b195e2df229c85994c40afebfc0139`). The focused positive-revision example passes 1/1 (receipt SHA-256 `0e4c986f3f14cbe62ddcd4f87702197b1341ddfd51fc8967bbff607a0817621d`) and the full revision subject passes 3/3 (receipt SHA-256 `37aac48cd0050d0a562afb27ffa7d1684fbe410dcd0fcdff005ce7c7b34cad71`); its paired [`canonical-revision-green-generation-report.json`](canonical-revision-green-generation-report.json) records `NO_CHANGES` (SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea). These subjects assign no revision authority or persistence role and do not complete explanation assembly.

## Closed reason-source catalog continuation

`CanonicalExplanationReasonSource` is an immutable value object restricted to the exact ASCII codes `PLATFORM` and `PROFILE`. It naturally orders `PLATFORM` first, independently of the zero-based catalog ordinal derived within each source namespace. It does not define reason IDs/catalog entries, validate a reason tuple, or participate in an explanation aggregate.

The generated record skeleton produced meaningful admission RED: the exact-code example failed 1/1 because an invalid source was admitted. After implementing the stable `InvalidReasonSource`, admission GREEN passed 1/1. A separate natural-order example then produced meaningful RED (the valid values failed with `ClassCastException` because the value was not comparable); after implementing explicit source order, it passed 1/1. The complete subject passes 2/2, the repository-governance domain JavaSpec passes 124/124, and `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test` passes 124 tests with zero failures/errors/skips. Both `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` and `./mvnw -o -B --no-transfer-progress verify` pass across all 26 reactor projects; each reports 18,630 tests, zero failures/errors, and 18,445 skipped. `asciidoctor -D /tmp/magrathea-arc42-reason-source-final-20261024 docs/arc42/*.adoc` renders all 17 ARC42 documents, and `git diff --check` passes.

Focused JavaSpec commands used `--profile java21 --release 21 --resolve-pom pom.xml --class CanonicalExplanationReasonSource --fail-if-no-specs --formatter pretty`, selecting respectively `it_admits_only_exact_registered_reason_source_codes` and `it_orders_platform_before_profile_independent_of_input_order`; the final subject and domain commands are captured by the linked machine reports. The planned generation report proposed only the spec-support and production record skeleton. Admission RED applied those two generated writes; subsequent GREEN generation reports are `NO_CHANGES` with zero writes and pending stubs. The durable admission/order RED/GREEN, subject, and final-domain reports are [`canonical-reason-source-generation-plan.json`](canonical-reason-source-generation-plan.json), the `canonical-reason-source-{red,admission-green,order-red,order-green,final-subject}-{javaspec-run,generation}.json` reports, and [`final-full-domain-after-reason-source-javaspec-run.json`](final-full-domain-after-reason-source-javaspec-run.json) with its generation report. Their SHA-256 evidence is:

| Receipt | Outcome | SHA-256 |
|---|---|---|
| `canonical-reason-source-generation-plan.json` | `PLANNED`, 2 proposed actions | `b3f380b0bff8ddef37b9e8a4c058c404b930dbec979efc7168540de2594961bf` |
| `canonical-reason-source-red-javaspec-run.json` | admission RED, 1 failed | `374291933c23d9c87865e15becfd0c311f1232ed2f761625d7561f99136ac6e9` |
| `canonical-reason-source-red-generation.json` | `FAILED`, 2 generated writes, 0 pending stubs | `f44e20241875a3ea1a00a59c1cf4392268482b0829cc6c053f62b5ea6ecf9a0c` |
| `canonical-reason-source-admission-green-javaspec-run.json` | admission GREEN, 1 passed | `5ff15f04696de3c39e3d1ee91cd1355c962efdc06856edd0778309250a16e737` |
| `canonical-reason-source-order-red-javaspec-run.json` | ordering RED, 1 failed | `c47bdffa17f379afe519249f9db5e29eff46e818aab33728c49bacc96ee953df` |
| `canonical-reason-source-order-red-generation.json` | `FAILED`, no writes/stubs | `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265` |
| `canonical-reason-source-order-green-javaspec-run.json` | ordering GREEN, 1 passed | `2d7eda6d2c495452136a1bc5a1cc23e72011ab8a827415cd15cd6df75aee0c9c` |
| `canonical-reason-source-final-subject-javaspec-run.json` | subject, 2 passed | `a87c43a6989ed37bc527a16556da28ff52b4416654377ea0ac1f458e8fea3bdc` |
| `final-full-domain-after-reason-source-javaspec-run.json` | domain, 124 passed | `b96eb19abde147a9c68187bee3625bb3af36d153938400168c06623d2b111616` |
| `canonical-reason-source-admission-green-generation.json`, `canonical-reason-source-order-green-generation.json`, `canonical-reason-source-final-subject-generation.json`, `final-full-domain-after-reason-source-generation-report.json` | `NO_CHANGES`, 0 writes/stubs | `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea` |


The Gherkin scenario is unchanged and `REQ-GOV-039` remains `@not-implemented`. This slice does not provide the full reason catalog, reason aggregation, payload/runtime delivery, persistence/audit, or Story acceptance.

## Effect-ref coherence continuation

`CanonicalExplanationEffectRef` is an immutable value object whose identity is the exact `(canonicalRef, refRequirement)` pair. It admits only the exact mode codes `REF_REQUIRED` and `REF_FORBIDDEN`; forbidden refs must be the empty string, while required refs must be nonempty and pass `CanonicalExplanationRef`'s full Git-ref grammar and scalar bound. Nulls, unknown/case-variant modes, required-empty, and forbidden-nonempty combinations fail with stable `InvalidEffectRef`; invalid full refs retain the delegated stable `InvalidRef`.

The generated record skeleton produced meaningful mode-coherence RED: the first example failed because a required empty ref was admitted. The mode GREEN passed 1/1. A separate full-ref example then produced meaningful RED because `main` was accepted for `REF_REQUIRED`; after delegating validation to `CanonicalExplanationRef`, it passed 1/1. The complete subject passes 2/2, the full repository-governance domain JavaSpec passes 126/126, and `./mvnw -o -B --no-transfer-progress -pl repository-governance-domain test` passes 126 tests with zero failures/errors/skips. Both `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` and `./mvnw -o -B --no-transfer-progress verify` pass across all 26 reactor projects; each reports 18,630 tests, zero failures/errors, and 18,445 skipped (2m57s and 2m58s respectively). Effect-kind-to-mode registration and the complete effect aggregate remain absent.

The generation plan proposed only the spec support and production record skeleton; the first RED applied both with zero pending stubs. Subsequent GREEN reports are `NO_CHANGES`, with zero writes/stubs. The mode/full-ref RED/GREEN, subject, and full-domain receipts are [`canonical-effect-ref-generation-plan.json`](canonical-effect-ref-generation-plan.json), the `canonical-effect-ref-{red,mode-green,full-ref-red,full-ref-green,final-subject}-{javaspec-run,generation}.json` reports, and [`final-full-domain-after-effect-ref-javaspec-run.json`](final-full-domain-after-effect-ref-javaspec-run.json) with its generation report. Their SHA-256 evidence is:

| Receipt | Outcome | SHA-256 |
|---|---|---|
| `canonical-effect-ref-generation-plan.json` | `PLANNED`, 2 proposed actions | `59a98838d5b87a8e397ada9fdcd65282613f8dced2fb1e0d30850a8b6b41b561` |
| `canonical-effect-ref-red-javaspec-run.json` | mode RED, 1 failed | `c144c777b17c8a8f926a129a22507ac6e28554f1071122157389aeceef24fb12` |
| `canonical-effect-ref-red-generation.json` | `FAILED`, 2 generated writes, 0 pending stubs | `8a4e2c55f682ec56979c8248ecfc0014917ad859f74ed9a8f32b1752ba19fcb6` |
| `canonical-effect-ref-mode-green-javaspec-run.json` | mode GREEN, 1 passed | `feacdcbced00b34345be11c6593e962b24e4759677e5bade9f69ae0c80f637bd` |
| `canonical-effect-ref-full-ref-red-javaspec-run.json` | required-ref RED, 1 failed | `257a50ddbb1fe78c005a3a6b07218b7d2d322b43cb8c52165088f5b0bab3d3dd` |
| `canonical-effect-ref-full-ref-red-generation.json` | `FAILED`, no writes/stubs | `5222bc82e15246b78c54b245e24f836d91dac160c9339e3d02d416eacfc5c265` |
| `canonical-effect-ref-full-ref-green-javaspec-run.json` | required-ref GREEN, 1 passed | `33311190d321302f0d8788f2bfaf30c202a87849c390860481f7259f4d594873` |
| `canonical-effect-ref-final-subject-javaspec-run.json` | subject, 2 passed | `ec916fe6376b47b891bdf6b4993d36b5e51d0cb6bc9877b95dabf40a97ceca36` |
| `final-full-domain-after-effect-ref-javaspec-run.json` | domain, 126 passed | `67d500a8e737a3107b42f2092ac9b9d426023842038e8283619666c43f7d9796` |
| `canonical-effect-ref-mode-green-generation.json`, `canonical-effect-ref-full-ref-green-generation.json`, `canonical-effect-ref-final-subject-generation.json`, `final-full-domain-after-effect-ref-generation-report.json` | `NO_CHANGES`, 0 writes/stubs | `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea` |

The combined repository-governance domain JavaSpec passes 122/122 in [`final-full-domain-after-ref-revision-javaspec-run.json`](final-full-domain-after-ref-revision-javaspec-run.json) (SHA-256 `07e4fb286b07ff7b7d7efee46539cb12d3517f2bc1ed03ae69af7d97b91cb764`); its generation report [`final-full-domain-after-ref-revision-generation-report.json`](final-full-domain-after-ref-revision-generation-report.json) records `NO_CHANGES` with zero writes/pending stubs (SHA-256 `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea). The normal module suite passes 122 tests with zero failures, errors, or skips. Both `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` (26 projects, 18,630 tests, 0 failures/errors, 18,445 skipped; 2m52s) and `./mvnw -o -B --no-transfer-progress verify` (26 projects, same test totals; 3m02s) pass after the code and documentation changes. Asciidoctor renders all 17 ARC42 documents, and `git diff --check` passes.

The first module run after the production change exposed an old `CanonicalExplanationIdentifierSpec` fixture that attempted to construct an over-limit `CanonicalExplanationText` before testing the identifier. That construction is now correctly rejected by the shared scalar invariant; the redundant fixture was removed, while empty and null identifier cases remain tested. The corrected focused and module suites pass.

## Closed sidecar metadata-kind catalog continuation

`CanonicalExplanationSidecarMetadataKind` is an immutable value object admitting the exact ASCII catalog values `WALL_CLOCK`, `CORRELATION_ID`, `TRACE_ID`, `HOST`, `PROCESS`, and `TRANSPORT`. It preserves the selected code and rejects null, unknown, case-variant, whitespace, alias, and non-ASCII values through `InvalidSidecarMetadataKind`. The requirement provides no ordering for these codes; this value adds no sidecar entry, envelope, `viewHash` association, size cap, or delivery behavior.

The module baseline passed 126/126 before this subject. The generated record skeleton produced meaningful admission RED: the focused example failed because an invalid code was accepted. The applied-generation RED has two writes (spec support and record skeleton) and zero pending stubs. After implementing closed-catalog validation, the focused example passes 1/1. The final repository-governance domain JavaSpec and normal module suite pass 127/127. The acceptance-reactor command `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` and full `./mvnw -o -B --no-transfer-progress verify` both pass across 26 projects; each reports 18,630 tests, zero failures/errors, and 18,445 skipped (2m53s and 3m00s respectively). The Gherkin feature is unchanged and `REQ-GOV-039` remains `@not-implemented`.

| Receipt | Outcome | SHA-256 |
|---|---|---|
| `sidecar-metadata-kind-generation-plan.json` | `PLANNED`, 2 proposed actions | `cb178c142456e9b850b331d95a41caf27e01f5ec9157b95687181ae773fab055` |
| `sidecar-metadata-kind-red-javaspec-run.json` | meaningful RED, 1 failed | `e5a0fb88a599dcd73d4723d12fa2f94e7150a8aad887190ec033c5d39cb42cc4` |
| `sidecar-metadata-kind-red-generation.json` | `FAILED`, 2 generated writes, 0 pending stubs | `bd6d2db81d382e7b9a9e5e892e2bdc1d251d7522b9e76a3d85716ae59e03655a` |
| `sidecar-metadata-kind-green-javaspec-run.json` | GREEN, 1 passed | `273348cedd358f35245ad75e20f9e068f3797dd788fd3098c130709a46dad2f5` |
| `sidecar-metadata-kind-green-generation.json` | `NO_CHANGES`, 0 writes/stubs | `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea` |
| `sidecar-metadata-kind-final-domain-javaspec-run.json` | domain, 127 passed | `34ab26280008fd5e551dfe8f03c4c94dc91c70d797bc8649dd80123140894bcb` |
| `sidecar-metadata-kind-final-domain-generation-report.json` | `NO_CHANGES`, 0 writes/stubs | `5c10dd2c75de5fcb8fef210118cdac1916c5d11988a80560ffbbf7e5c1d45fea` |

## Changed paths

- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationText.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationOrdinal.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationRef.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationRevision.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationReasonSource.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationEffectRef.java`
- `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationSidecarMetadataKind.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationTextSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationOrdinalSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationRefSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationRevisionSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationReasonSourceSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationEffectRefSpec.java`
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationSidecarMetadataKindSpec.java`
- `canonical-reason-source-*.json`, `canonical-effect-ref-*.json`, `sidecar-metadata-kind-*.json`, and final-domain machine receipts
- `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationIdentifierSpec.java`
- `ordinal-order-red-javaspec-run.json`, `ordinal-order-red-generation-report.json`, `ordinal-order-green-javaspec-run.json`, `ordinal-order-generation-report.json`, `ordinal-order-subject-javaspec-run.json`, `ordinal-final-full-domain-javaspec-run.json`, and `ordinal-final-full-domain-generation-report.json`.
- New RED/GREEN, subject, and final-domain receipts: `canonical-ref-{red,green,subject}-javaspec-run.json`, `canonical-revision-{red,green,subject}-javaspec-run.json`, their generation reports, and `final-full-domain-after-ref-revision-{javaspec-run,generation-report}.json`.
- ARC42 status/behavior synchronization in `docs/arc42/04-solution-strategy.adoc`, `08-crosscutting-concepts.adoc`, `11-risks-and-technical-debt.adoc`, `12-glossary.adoc`, and `appendix-implementation-status-and-evidence.adoc`; README status synchronization.

No Gherkin status, C4 element, ADR, storage boundary, or runtime behavior changed. The remaining `REQ-GOV-039` work is not validated by these domain examples.
