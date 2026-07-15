# Resume capsule — 0018-canonical-explanation-hash-sha256

- **Commit/tree:** `9fb8b304941d5f00c720ed7702b093dbb6fd69dd` / `f014050f6f73b468760dff25b63870327716a535`.
- **Requirement/slice:** `REQ-GOV-039`, `REQ-GOV-039-SPEC-003`.
- **Behavior:** `CanonicalExplanationHash` hashes non-null caller-supplied canonical bytes directly and exposes exactly `sha256:` plus 64 lowercase hexadecimal SHA-256 characters; equal bytes are stable, changed bytes differ, and null throws public `InvalidCanonicalBytes` with `Canonical explanation bytes must not be null.`
- **Hashes:** production `dbd9a1bc893f1e88625bbe6ebf31f48776563701b95fb978aec462175db0c4df`; specification `11fde02daf2d4ff50d80e245eef3b1fdd1931c2219b997236922f048aff450bb`.
- **Last verified:** focused 1/1, complete domain/module 18/18, Maven BUILD SUCCESS with 18 tests.
- **Last failure:** generated-skeleton compilation RED; missing stable `InvalidCanonicalBytes`.
- **Executable:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Unresolved:** independent curator review; JSON/JCS, decoding, semantic-result/view role distinction, ordering, explanation aggregate, overflow/sidecars, orchestration, persistence/audit, documentation, and acceptance integration.
- **Next:** parent delegates read-only `dataset-curator` review of exact hashes and the unified governance-domain partition family. Preserve unrelated dirty work.
