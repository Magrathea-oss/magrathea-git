# REQ-REPO-011 bounded batch reconciliation evidence

This immutable technical bundle records the Story BDD RED→GREEN implementation boundary for `REQ-REPO-011` without promoting the scenario status.

## Authority boundary

- Requirement baseline: `BL-REPOSITORY-BOUNDED-BATCH-RECONCILIATION-v1`.
- Base revision: `16061989e4821c9841d20a1e80bfa991fb5780f1` / tree `bec7e26945e20a65718d4e0a5a26510de291310b`.
- Feature SHA-256: `c292333139f844f2f6fb7a4e8560a2a361ee8697948cc02427cbf254381e9987`.
- Declared Gherkin status remains `@not-implemented`; this bundle is technical implementation evidence, not promotion evidence or recovery authority.
- No dataset recording applies to Story BDD.

## Chronology

1. The 26-project `test-compile` baseline passed.
2. The pinned REQ-REPO-005/008/009/010 plus REQ-SQLITE-011/012 semantic baseline passed: 6 scenarios and 205 steps.
3. New REQ-REPO-011 runner, glue, and a real SQLite/JGit/current-authorization/configuration/lifecycle harness bound all 40 concrete steps with zero undefined steps.
4. Before production edits, the selected scenario failed meaningfully after 14 passing steps because configured maximum 2 still executed only candidate A in cycle 1: one lookup and `SINGLE_READY`.
5. The smallest GREEN added validated immutable configuration, a no-prefetch finite serial application `Flux`, whole-batch terminalization, and effective-limit wiring.
6. Two separate focused runs passed: 1 scenario and 40 steps each.
7. Focused REQ-REPO-010 passed unchanged default-one behavior: 1 scenario and 56 steps.
8. Combined recovery regression passed: 7 scenarios and 245 steps.
9. Full 26-project test compilation, affected-reactor `verify`, and full unfiltered reactor `verify` passed. Each unfiltered verification observed 173 Cucumber scenarios and 2,254 steps.

## Proven runtime boundary

- One matching ready event and one Bootstrap-owned outer subscription.
- Cycle 1: A commits and emits READY; B fails after two real current authorizations and real UUID-only JGit verification; outcome `FAILED_SAFELY`; C is not discovered.
- Cycle 2 after the full fixed delay: fresh B then C, both READY; outcome `COMPLETED`; maximum 2 prevents a third lookup.
- Cycle 3 after the next full delay: one fresh empty lookup; outcome `EMPTY`.
- Context close cancels pending cycle 4.
- Totals: five lookup subscriptions, attempts A=1/B=2/C=1, eight authorizations, four JGit verifications, three committed/emitted READY results, maximum concurrency one, zero overlap, and zero deadline outcomes.

## Files

- `fully-bound-red.log` — path-sanitized exact selected RED execution.
- `fully-bound-red-receipt.json` — hash-bound RED classification and pre-edit production hashes.
- `focused-green-run-1.log` and `focused-green-run-2.log` — independent path-sanitized PASS executions.
- `verification-receipt.json` — compact command, result, runtime, architecture, hash, and coverage-boundary receipt.
- `sanitization-report.json` — credential/private-path scan receipt.
- `manifest.json` — byte, line, and SHA-256 inventory.
- `validate-manifest.py` — deterministic bundle validator.
- `manifest-validation-1.json` and `manifest-validation-2.json` — two independent PASS invocations of the validator.

Coverage remains `PENDING_JAVA_COVERAGE_TOOL`; no `clean` or coverage command was run for this task.
