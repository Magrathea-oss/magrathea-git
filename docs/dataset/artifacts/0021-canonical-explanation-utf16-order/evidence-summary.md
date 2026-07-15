# Evidence summary — 0021-canonical-explanation-utf16-order

- **Target:** one `spec-driven` existing-subject pure-domain JavaSpec continuation for REQ-GOV-039 natural unsigned lexicographic UTF-16 code-unit ordering.
- **Capture:** sealed `RAW_EVENT_STREAM`, 214 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** the initial root-level fingerprint command failed with exit 127; the corrected pre-baseline command captured JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Continuation boundary:** both authorized files already existed as untracked episode-0020 continuation inputs. Their sealed pre-edit hashes were `5d45ed7d...1b55` and `0e38b2f2...c787`. No `describe` or `run --generate` was repeated.
- **Baseline correction:** the launcher-default Java 8 attempt stopped on record/profile incompatibility; corrected authoritative Java 21 baselines passed subject 2/2, domain 20/20, and the affected Maven reactor before editing.
- **RED:** after exactly one new JavaSpec example, compilation rejected assignment to `Comparable<CanonicalExplanationText>` and reported `compareTo(CanonicalExplanationText)` absent; exit 1.
- **GREEN:** focused 1/1, complete subject 3/3, complete domain 21/21, and affected Maven reactor passed.
- **Behavior:** `CanonicalExplanationText` implements `Comparable<CanonicalExplanationText>` and delegates `compareTo` to the preserved Java `String`; equal sequences compare zero, shorter equal prefixes come first, and BMP/surrogate code units compare by unsigned 16-bit value without locale or normalization.
- **Scope:** exact sealed edits, copied preimages, and pre/post hashes bind only `CanonicalExplanationText.java` and `CanonicalExplanationTextSpec.java`. Episodes 0019/0020 and all unrelated documentation, dataset, manifest, and other dirty paths remained present.
- **Git:** commit `4971e72357a13a3c9643567be408f252ad04e0e5`; committed tree `5f0cc559b025056be63b3a8e02939eef545beab0` unchanged.
- **Patch disclosure:** harness `sealed-worktree.patch` SHA-256 `787ed576...6665d` is authentic but snapshots unrelated tracked dirty state and excludes the authorized files because they were untracked both before and after. It is retained as immutable evidence, not represented as the behavior delta. `bounded-behavior.patch` is reconstructed from sealed complete pre-reads, preimages, exact edits, and hashes; reverse dry-run succeeds.
- **Transport disclosure:** a provider WebSocket interruption occurred after subject 3/3 GREEN; the trace resumed without source edits and completed domain, reactor, hashes, and handoff.
- **Privacy:** the derived candidate neutralizes private Maven roots and excludes wiki activity, host metadata, transport stack paths, harness trailers, raw trace paths, rewards, and RL state.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent dataset-curator approval of the exact hashes is required.
