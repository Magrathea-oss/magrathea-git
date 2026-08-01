# Evidence summary — CompiledPolicy canonical Decision

- Episode: `0034-compiled-policy-canonical-decision`
- Trace: `f3afce6c-cd68-41c5-b9a2-a33ac8e8c08c`
- Capture: `RAW_EVENT_STREAM`, 1,040 sealed events
- Requirement slice: `ADR-0016-CANONICAL-GOVERNANCE-DECISION`
- Subject: `works.magrathea.git.repository.governance.domain.CompiledPolicy`

## Provenance

The trajectory started from a clean worktree at commit `09c2c3025daa593dd2cfed1a523456f4c12ef3f4` and tree `f8cc9de220a5232ac9f9c3e542b4a54c8250fa10`. The implementation contract is `bdd-java-spec-driven-v9`; trajectory metadata records capture-agent prompt `bdd-java-spec-driven-v11`. The workflow/tool-registry fingerprint is `e173ee8606117faa8c98e39f2a851f2206b1505f9e1b60cb68e039bd33ad057d`.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-3790931` and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`. A first wrong-root fingerprint call exited 127 without writes. Direct selected-class baseline compilation then exposed pre-existing generated-support classpath noise; the configured Maven/JavaSpec module baseline exited 0 before specification editing.

`CompiledPolicy` and its JavaSpec specification already existed, so this is a continuation slice. Repeating `javaspec describe` or production generation was neither required nor performed.

## RED / refactor / GREEN chronology

Exactly one JavaSpec example was added: `it_exposes_evaluation_decisions_through_one_canonical_top_level_type`. It assigns `CompiledPolicy.Evaluation.decision()` to the canonical `domain.policy.Decision`, checks `ALLOW`, and rejects any nested `CompiledPolicy` type named `Decision`.

- Initial selected RED: exit 1 because `domain.policy.Decision` did not yet exist. Only the specification differed from the clean base.
- RefactorKit initially refused the move without JDT binding evidence. After classpath preparation, it previewed and applied one 17-file `move-class` transaction with `JDT_BINDING`, moving the existing top-level `domain.lifecycle.Decision` to `domain.policy.Decision`.
- Tooling incident: the exact newly added example was temporarily removed solely to let RefactorKit establish a diagnostics-clean managed-write boundary, then restored byte-for-byte before the nested shadow was removed or any GREEN verification ran. This is preserved in the raw trace and blocks automatic SFT derivation pending planner/curator policy review.
- Stronger selected RED: exit 1 because `CompiledPolicy.Decision` could not be converted to canonical `policy.Decision`.
- GREEN edit: import the canonical enum into `CompiledPolicy`, remove only its nested `Decision`, migrate the remaining domain policy imports, and simplify the same example without changing its assertions.
- Focused JavaSpec: 1/1 passed.
- Complete `CompiledPolicySpec`: 31/31 passed.
- Complete domain JavaSpec: 98/98 passed, pending 0.
- Clean Maven module test: 22 reports, 98 tests, 0 failures, 0 errors, 0 skipped.
- Clean output contains `domain/policy/Decision.class` and no `CompiledPolicy$Decision.class`.
- Compiled `Evaluation.decision()` returns canonical `domain.policy.Decision`.
- Final RefactorKit diagnostics: no diagnostics.
- `git diff --check`: passed.

## Scope and patch provenance

The final worktree has 29 pure-domain paths: 27 modified, one deleted, and one new. No application, repository-application, infrastructure, adapter, Cucumber, Maven, or documentation path changed. The exact temporary-index tree is `758d7f57ec92d6f5013987e9637f375950fce726`.

The seal-bound `sealed-worktree.patch` is authentic and hash-bound but contains only the 28 tracked diffs; it omits the untracked canonical `Decision.java`. `bounded-behavior.patch` appends that directly captured three-line postimage. Applying the complete bounded patch to the base reconstructs the exact sealed worktree tree. This capture gap is disclosed rather than silently rewriting the seal.

The final module has one top-level production file named `Decision.java` for evaluation authorization. A pre-existing unrelated nested schema-choice enum `NextSchemaCapabilityCompleteness.Decision` remains. The current planner handoff scopes this episode to canonical evaluation/authorization decisions and no nested `CompiledPolicy.Decision`; broader vocabulary renaming remains outside this slice.

There are 33 downstream stale references in 31 non-domain files (24 `CompiledPolicy.Decision`, 9 `domain.lifecycle.Decision`). They are explicitly handed to `story-driven`; consumer compilation was not claimed.

## Dataset status

The immutable raw episode is accepted as behavior-verified evidence. No `*.messages.json` SFT candidate is emitted in this run. Candidate derivation is blocked by the temporary specification suspension and by the installed agent-contract validator failing four current `AGENTS.md` policy checks. The seal patch omission and the literal `Decision` simple-name ambiguity also require independent review. No reward, RL sidecar, preference artifact, evaluation case, or final curation approval was emitted.
