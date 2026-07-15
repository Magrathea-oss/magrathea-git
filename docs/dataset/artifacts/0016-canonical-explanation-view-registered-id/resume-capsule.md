# Resume capsule — 0016-canonical-explanation-view-registered-id

- **Commit/tree:** `9fb8b304941d5f00c720ed7702b093dbb6fd69dd` / `f014050f6f73b468760dff25b63870327716a535`.
- **Requirement/slice:** `REQ-GOV-039`, `REQ-GOV-039-SPEC-001`.
- **Behavior:** `CanonicalExplanationView` accepts exactly `audit-v1`; null, empty, blank, and other IDs throw stable public `InvalidViewId` with `Canonical explanation view ID must be audit-v1.`
- **Hashes:** production `6b20474c73cb69def14255c3538ba52734e7da3b7594af33cea64895f5bfb3c1`; specification `a25f2aaf68fddf43c9683ba26cbc34a025c6682a328f979b70aa20179d94057b`.
- **Last verified:** focused 1/1, domain/module 16/16, Maven BUILD SUCCESS, zero pending.
- **Last failure:** generated-skeleton expectation RED, 1 failed / 0 pending.
- **Executable:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Unresolved:** independent curator review; JSON shape, ordering/canonicalization, hashing, overflow/sidecar, orchestration, persistence/audit, and acceptance integration.
- **Next:** parent delegates read-only dataset-curator review of exact hashes and the unified governance-domain partition family. Preserve unrelated dirty work.
