# Resume capsule — 0022-canonical-explanation-value-text

- **Commit/tree:** `ac3682c9bd5493e0bf4c8b00f51aa66253b74518` / `92b4200a005aa0531e9e64b28a6e5b58744bd2fa`
- **Requirement/slice:** `REQ-GOV-039` / `REQ-GOV-039-canonical-explanation-value-text`
- **Owning agent:** `spec-driven`
- **Current behavior:** `CanonicalExplanationValue.text(CanonicalExplanationText)` accepts non-null validated text, captures its exact canonical quoted JSON UTF-8 bytes, exposes defensive copies, and rejects null with stable nested `InvalidTextValue`.
- **Final files:**
  - `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationValue.java` — SHA-256 `925ecfcc2d31ebe2465c5de0e4139a140cbf44d49c6cb4851c016b8da6aff197`, 807 bytes.
  - `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationValueSpec.java` — SHA-256 `51478bc168d05d8b36d32ba5c482ab4c7ec94bc9bcf6032df09c9489931b7165`, 1494 bytes.
- **Last verified:** focused 1/1; subject 1/1; domain 22/22; Maven module 22 tests and `BUILD SUCCESS`; no pending generation stubs.
- **Last failure:** generated-skeleton compilation RED for absent `text(CanonicalExplanationText)`, `canonicalJsonBytes()`, and `InvalidTextValue`.
- **Generation provenance:** sequence 103 `describe` created only the specification; sequence 151 `run --generate` first created production and reported the exact matching skeleton path.
- **Unresolved:** independent dataset-curator review; object and array value behavior; canonical aggregate/JCS construction; schema, ordering, duplicate, hash, overflow, sidecar, application/infrastructure, persistence/audit, and Story acceptance behavior.
- **Allowed files:** the two CanonicalExplanationValue paths and `docs/dataset/**` for dataset-writer.
- **JavaSpec fingerprint:** launcher `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Patch constraint:** seal `patchSha256` is null and no worktree patch exists; the exact bounded patch comes only from sealed no-index results 235 and 241.
- **Next permitted action:** parent delegates read-only dataset-curator review of exact raw, seal, bounded-patch, candidate, and validation hashes in the unified governance-domain partition family. Preserve both new source files and all prior dataset episodes unchanged.
