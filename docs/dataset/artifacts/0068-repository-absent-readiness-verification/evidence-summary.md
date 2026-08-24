# Episode 0068 evidence summary

## Behavior

A `RECOVERY_REQUIRED` Namespace Catalog `Repository` rejects `transitionToReady(null)` with `RepositoryReadinessMismatch`; the original immutable aggregate remains `RECOVERY_REQUIRED` and preserves id, parent id, name, and kind.

## Admission

- Capture: `RAW_EVENT_STREAM`
- Agent: `spec-driven`
- Trace: `442a34b0-6b04-4b17-8d5c-9573428edc31`
- Existing subject: no `javaspec describe`, no `javaspec run --generate`, no generated production member
- Exact launcher: `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`
- Initial boundary: `3fd6e05dc99a5bcc8225bf36d7faa1a08d41c82e` / `17787d48765a5be5c03a5b547a6b107de87d0f72`

## RED → GREEN

- Baseline: Repository 9/9, corrected Java 21 domain 21/21, Maven module PASS
- Preserved invocation recovery: one unqualified full-domain call failed on Java 8 record compatibility, then explicit Java 21 passed before edits
- RED: selected 0/1, expected `RepositoryReadinessMismatch`, observed `NullPointerException`; production remained `bffca9d2d678d3b7672e50c2ccd7a95e91376438f301386ac122d7ccd6a19b4b`
- GREEN: one null disjunct in the existing mismatch guard
- Final: selected 1/1, Repository 10/10, domain/Maven 22/22, full reactor exit 0
- Generation: `NO_CHANGES`, zero writes/work/stubs
- Diagnostics: focused module `No diagnostics.`; unrelated root classpath errors are retained in raw evidence

## Exact binding

- Patch: `7ce3bb67cacaf0ac309718024f7fb02c26a62eccd48c03c2d73a082d2fba49f6`
- Final tree: `02c5aa956426bb6fc55bfbb137e5b1812c295053`
- Production postimage: `45253ec5c844a17c0499cdec4d25a31684473dab382ad6192faa30a0404d6590`
- Specification postimage: `4cdb49c42db13ca51a99f36f7a5d0cd378cd2cbd68d108164b733c627e6d40d9`
- Event stream: `ff04a44ed77c4fdfe462b3c436e99c7e48f7838cb2b260566ca9fc1c11cecc7b` (377 events)
- Seal: `01c4e2d068a35514d6fd4b060be0df47e943c4fde4d08f7c6e41385804fad0ab`

## Boundary

This record is `BEHAVIOR_VERIFIED`. Any SFT view remains unapproved until a separate read-only `dataset-curator` review and later append-only persistence. READY replay, persistence, application, serialization, versioning, RL, preference, and evaluation output are excluded.
