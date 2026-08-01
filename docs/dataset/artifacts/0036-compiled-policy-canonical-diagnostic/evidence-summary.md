# Evidence summary — CompiledPolicy canonical Diagnostic

## Result

- Dataset writer status: `ACCEPTED_RAW`
- Capture mode: `RAW_EVENT_STREAM`
- Behavior status: `BEHAVIOR_VERIFIED`
- Curation status: `BEHAVIOR_VERIFIED`
- SFT candidate: not emitted
- Ready for independent curator review: no
- Validation mode: sealed raw chronology plus static hash/tree checks only; dataset-writer did not rerun JavaSpec, Maven, or implementation behavior.

The immutable trace proves one pure-domain ADR-0016 behavior: every diagnostics-bearing `CompiledPolicy` evaluation/authorization result uses canonical top-level `domain.policy.Diagnostic`, the prior top-level `domain.lifecycle.Diagnostic` is moved without an alias, and `CompiledPolicy.Diagnostic` is absent. Final evidence preserves the `GOV-POLICY-001` code/message and covers all ten result record signatures in exactly one new JavaSpec example.

## Source integrity

| Evidence | SHA-256 | Bytes |
|---|---|---:|
| `events.jsonl` | `b614b24093fc3828c13c7b9f892c7eee27d2cc63695f571e37678a0fa3650ed3` | 3,265,163 |
| `metadata.json` | `c669620e023030c0fc603c21d7fa3c25e35b57eea555788d0637debf47b3dcdc` | 2,243 |
| `seal.json` | `5b7aa4162c444a8046c1c76dadc3bc6989a4dd8013d841f595190fdef784765c` | 12,521 |
| authentic `sealed-worktree.patch` | `b3dc8d2ab45f4360742aa60f3659a50b06c78d1a443e0fd7565bbde44783f519` | 32,402 |
| complete `bounded-behavior.patch` | `5d9a3fe8eb9e70d476132ea442982e6be56dfcfa6403e3db3274144ca9752201` | 32,666 |

The 845-event hash chain terminates at `d6d9144b2fe1f3f66e574c13fa86f8cbc3b914ab81cf9848ac44dd8da2f001fb`. All 139 structured calls have matching starts, ends, and complete tool-result messages with exact tool names and arguments.

## Chronology

1. Sequence 22 records a clean worktree at commit `8ea429f92924af9ab9348e2ab6d9d25c8936df6e` and tree `eec2799f1f3e7e886af0e8fbead4b3256111ce8e`.
2. After a harmless wrong-root call, sequence 40 records the exact pre-baseline JavaSpec JAR, launcher `1.0.0-RC4-dev-3790931`, and JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
3. Before editing, the selected prior example passes 1/1, `CompiledPolicySpec` passes 32/32 with zero pending, and Maven passes 99/99.
4. Sequence 226 adds exactly one example; sequence 232 proves the specification is the only changed path.
5. Sequence 238 establishes compile RED at three direct references because canonical `policy.Diagnostic` is absent.
6. Sequences 334 and 340 retain failed-closed RefactorKit attempts with no writes.
7. Sequence 346 rewrites the same example from direct canonical typing to `List<?>` plus reflective lookup. Sequence 358 then establishes runtime RED: expected `[true, true, true]`, got `[false, false, false]`.
8. Sequences 364 and 370 retain the JDT-bound move preview and applied transaction. The move preserves the record body, deletes the lifecycle path, and creates the policy path.
9. The nested record and direct domain references are migrated. Sequence 628 restores direct `List<Diagnostic>` compile-time assignment in the final specification.
10. Sequence 652 passes the selected example 1/1. After import normalization, the complete subject passes 33/33, clean Maven passes 100/100, RefactorKit reports no diagnostics, the nested class artifact is absent, and the canonical class artifact is present.
11. Sequences 790, 796, and 802 bind thirteen stale downstream references in twelve non-domain files, exact final tree `a8658c94c36f3fd9fae446cc9d9ed22b2b46c466`, and exact 28-path scope.

## Scope and patch disclosure

The final delta contains 28 pure-domain paths: 26 modified files, deleted `domain/lifecycle/Diagnostic.java`, and created `domain/policy/Diagnostic.java`. Canonical `Decision`, canonical `MergeStrategy`, and the module POM are unchanged.

The authentic automatic seal patch omits the untracked canonical destination file. It is preserved byte-for-byte and is not repaired. The complete bounded patch is a separately derived base-tree-to-final-tree binary diff; it includes the Diagnostic rename and is bound to the captured final tree.

## Blocking training-view findings

1. **Temporary specification weakening.** After meaningful RED and before the production move, the example replaces direct canonical compile-time typing with `List<?>` and `Class.forName`. Direct typing is restored only after production migration. This causally relevant step cannot be omitted from a faithful candidate and blocks automatic SFT derivation.
2. **Project contract gate.** The installed validator currently fails four parent-owned `AGENTS.md` policies: natural reactive cardinality, persistence-pattern distinction, aggregate-root Java shape, and behavior-preserving replacement.
3. **Independent review unavailable.** No candidate exists for `dataset-curator` review; dataset-writer did not self-approve.

A clean spec-driven rerun is required before this behavior can yield a candidate. The parent also must correct the project policy gate through the proper owner. The accepted raw episode and immutable source artifacts remain useful behavior evidence and must not be rewritten.

## Remaining product work

Story-driven owns migration and verification of thirteen stale references across twelve non-domain acceptance/application files. Broader ADR-0016 decomposition remains outside this one behavior. No reward, RL sidecar, preference artifact, evaluation case, or final curation approval was emitted.
