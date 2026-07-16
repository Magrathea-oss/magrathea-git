# Episode 0026 evidence summary

- **Requirement slice:** `REQ-GOV-039-CANONICAL-EXPLANATION-IDENTIFIER`
- **Training target:** one pure-domain JavaSpec behavior for a generic opaque canonical explanation identifier.
- **Capture:** `RAW_EVENT_STREAM`, sealed trace `9b0f6891-8401-41a6-803b-66f5b24e7b50`, 311 events, complete, exit 0.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-3790931`; selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- **Initial boundary:** clean commit `65185cba45552d4415a7e98fd07e29fd932ef60a`, tree `977d279b211e19a6636e188e710b27961a8db1b7`; both behavior paths absent.
- **Generation boundary:** `javaspec describe` created only the initial specification. Production remained absent through the semantic specification edit and dry-run RED. `javaspec run --generate` first created the record and printed `Generated record skeleton: src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationIdentifier.java`.
- **RED:** no-write dry run reported pending record generation; applied generation then failed compilation because `canonicalValue()` and `InvalidIdentifier` were absent.
- **GREEN:** focused example 1/1; full subject 1/1; all Java 21 domain examples 26/26; affected Maven reactor `BUILD SUCCESS` with 26 tests.
- **Exact boundary:** generated skeleton SHA-256 `cb479b9a8c58a09259cf10ec195b6e5432ac7fbf6bcedeb000c8f9b262a38bd1`; final production `20f9f38565bdaa82a8d57a3b7c873462197570e0ecc8137436abd9110fd683e8`; final specification `4e38d7b2f6323823fa5e834c6dc81c0452356047da0a8e75eeb4bbdd91305b15`.
- **Patch disclosure:** both final paths are untracked, so `seal.patchSha256` is null and no `worktree.patch` exists. No patch was invented. Absent preimages, exact generation/edit actions, complete postimages, hashes, and temporary in-memory replacement replay reconstruct both final files byte-for-byte.
- **Scope:** exact nonempty well-formed text through 16,384 unescaped UTF-8 bytes, preservation without transformation, stable null/empty/one-over rejection, and safe canonical text value. Stronger grammars, catalogs, aggregates, refs, codecs, sorting, duplicate rules, payloads, runtime, persistence, and Story behavior remain excluded.
- **Curation:** raw accepted and derived candidate mechanically validated; independent `dataset-curator` review remains mandatory. No reward, RL sidecar, preference artifact, evaluation case, or final curation approval was emitted.
