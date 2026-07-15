# Resume capsule — 0017-canonical-explanation-ordinal-unsigned-decimal

- **Commit/tree:** `9fb8b304941d5f00c720ed7702b093dbb6fd69dd` / `f014050f6f73b468760dff25b63870327716a535`.
- **Requirement/slice:** `REQ-GOV-039`, `REQ-GOV-039-SPEC-002`.
- **Behavior:** `CanonicalExplanationOrdinal` preserves exactly `0` or a positive ASCII decimal string without a sign or leading zero; invalid representations throw stable public `InvalidOrdinal` with `Canonical explanation ordinal must be 0 or a positive ASCII decimal string without a sign or leading zero.`
- **Hashes:** production `b8e7a961fa24f42822474131758a51d9bd214dca44aa279e5b2b2dc59f4b23b8`; specification `c3ce41df8810c9d65aed1b7e7546b1809ee83842133798890f9990fca3a69563`.
- **Last verified:** focused 1/1, complete domain/module 17/17, Maven BUILD SUCCESS with 17 tests.
- **Last failure:** generated-skeleton compilation RED; missing string constructor, `value()` accessor, and `InvalidOrdinal`.
- **Executable:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Unresolved:** independent curator review; numeric ordering, JSON, explanation aggregates, canonicalization, hashing, overflow/sidecars, orchestration, persistence/audit, documentation, and acceptance integration.
- **Next:** parent delegates read-only `dataset-curator` review of exact hashes and the unified governance-domain partition family. Preserve unrelated dirty work.
