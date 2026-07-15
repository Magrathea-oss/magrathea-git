# Resume capsule — 0020-canonical-explanation-json-utf8

- **Commit/tree:** `4971e72357a13a3c9643567be408f252ad04e0e5` / `5f0cc559b025056be63b3a8e02939eef545beab0`
- **Requirement/slice:** `REQ-GOV-039` / `REQ-GOV-039-canonical-explanation-json-utf8`
- **Owning agent:** `spec-driven`
- **Current behavior:** `CanonicalExplanationText.canonicalJsonBytes()` returns fresh quoted canonical JSON string UTF-8 bytes with exact ECMAScript control escaping, lowercase `\\u00xx`, preserved other Unicode, no normalization, and no extra whitespace.
- **Final files:**
  - `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationText.java` — SHA-256 `5d45ed7d6f73fe4a24d1ebbc4855dde2dcb15147b780e65d6ec92432a54d1b55`, 2270 bytes.
  - `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationTextSpec.java` — SHA-256 `0e38b2f202cb193bc3b558f0c8e7a35a5c012d739135a0ae1b489f94926fc787`, 2878 bytes.
- **Last verified:** focused 1/1; subject 2/2; domain 20/20; affected Maven reactor 20/20.
- **Last failure:** meaningful compilation RED for absent `canonicalJsonBytes()` after the one specification example.
- **Unresolved:** independent dataset-curator review; aggregate schema/JCS and property order; field constraints; hash role integration; overflow/replacement; sidecar; application/infrastructure; persistence/audit; Story acceptance.
- **Allowed files:** the two CanonicalExplanationText paths and `docs/dataset/**` for dataset-writer.
- **JavaSpec fingerprint:** launcher `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Preservation constraint:** episode 0019 and all unrelated dirty files remain untouched; the harness patch is provenance-only and not the bounded continuation delta.
- **Next permitted action:** parent delegates read-only dataset-curator review of the exact raw, seal, bounded-patch, candidate, and validation hashes in the unified governance-domain partition family.
