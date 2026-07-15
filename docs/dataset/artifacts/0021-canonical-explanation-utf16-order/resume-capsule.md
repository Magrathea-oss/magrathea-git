# Resume capsule — 0021-canonical-explanation-utf16-order

- **Commit/tree:** `4971e72357a13a3c9643567be408f252ad04e0e5` / `5f0cc559b025056be63b3a8e02939eef545beab0`
- **Requirement/slice:** `REQ-GOV-039` / `REQ-GOV-039-canonical-explanation-utf16-order`
- **Owning agent:** `spec-driven`
- **Current behavior:** `CanonicalExplanationText` naturally compares preserved exact values by unsigned lexicographic UTF-16 code-unit order: equality returns zero, shorter equal prefixes come first, and BMP/surrogate units compare numerically without locale or normalization.
- **Final files:**
  - `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationText.java` — SHA-256 `d27abd63dcdd10fc28f0705a1e417b7cac3de03674d4b12c0eec585b21f6a82d`, 2443 bytes.
  - `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationTextSpec.java` — SHA-256 `22d1481dc1662faf650c9e19d2b223af17bc1661e47efa8b41631f405cc40b99`, 3792 bytes.
- **Last verified:** focused 1/1; subject 3/3; domain 21/21; affected Maven reactor passed.
- **Last failure:** meaningful compilation RED for missing `Comparable<CanonicalExplanationText>` and `compareTo(CanonicalExplanationText)` after the one specification example.
- **Recovered incident:** provider WebSocket interruption after subject GREEN; no source edit followed it, and broad verification completed successfully.
- **Unresolved:** independent dataset-curator review; collection/property ordering integration; aggregate schema/JCS; field constraints; hash role integration; overflow/replacement; sidecar; application/infrastructure; persistence/audit; Story acceptance.
- **Allowed files:** the two CanonicalExplanationText paths and `docs/dataset/**` for dataset-writer.
- **JavaSpec fingerprint:** launcher `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Preservation constraint:** episodes 0019/0020 and all unrelated dirty files remain untouched; the harness patch is provenance-only and not the bounded continuation delta.
- **Next permitted action:** parent delegates read-only dataset-curator review of the exact raw, seal, bounded-patch, candidate, and validation hashes in the unified governance-domain partition family.
