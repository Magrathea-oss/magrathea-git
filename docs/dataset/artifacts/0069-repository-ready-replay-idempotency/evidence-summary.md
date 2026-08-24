# Episode 0069 evidence summary

## Behavior

After a `RECOVERY_REQUIRED` Repository transitions to `READY` using an exactly matching `RepositoryReadinessVerification`, replaying `transitionToReady` on that `READY` Repository with the same verification returns the same instance. The Repository remains `READY` and preserves its admitted identity, parent, name, and kind.

## Observable discipline

- Capture mode: `RAW_EVENT_STREAM`; trace `a0274d1f-f4ef-460b-a490-067d1fae0e98`.
- Existing subject continuation: no `javaspec describe`, no `javaspec run --generate`, and no new production member.
- Pre-baseline launcher: `1.0.0-RC4-dev-195937f`, selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Baseline: test compilation passed; Repository 10/10; corrected Java 21 domain 22/22; Maven module passed.
- RED: selected 0/1 because replay returned a distinct instance (`Expected equality(true) but got false`); production hash remained unchanged.
- GREEN: selected 1/1, Repository 11/11, domain/Maven 23/23, affected reactor passed, pending 0, and focused diagnostics reported no diagnostics.
- Smallest production change: return `this` for `READY` only after the complete fail-closed verification match.
- Final worktree tree: `3c6842b4c105310bf5043b32525732facbafc2c8`.

## Retained causal failures

The immutable stream and any candidate retain three source error flags: the unprofiled Java 8 discovery invocation, the meaningful javaspec RED, and the failed read of an optional RED report that was not created. The complete RED console observation remains sealed and is copied exactly to `reports/red-distinct-instance-observation.txt`.

## Scope and curation

Only `Repository.java` and `RepositorySpec.java` changed. Persistence, application, WAL, serialization, versioning, mismatch relaxation, reward, RL, preference, and evaluation artifacts are excluded. Raw behavior status is `BEHAVIOR_VERIFIED`; final SFT approval requires a separate read-only `dataset-curator` run.
