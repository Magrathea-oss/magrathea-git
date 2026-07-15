# Evidence summary — 0020-canonical-explanation-json-utf8

- **Target:** one `spec-driven` existing-subject pure-domain JavaSpec continuation for REQ-GOV-039 canonical JSON string UTF-8 bytes.
- **Capture:** sealed `RAW_EVENT_STREAM`, 179 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Continuation boundary:** both authorized files already existed as untracked episode-0019 continuation inputs. Their sealed pre-edit hashes were `36a5d0ba...13f9` and `3fb0d685...cba9`. No `describe` or `run --generate` was repeated.
- **Baseline:** the launcher-default Java 8 attempt stopped on record/profile incompatibility; the corrected authoritative Java 21 subject baseline passed 1/1 before editing.
- **RED:** after exactly one new JavaSpec example, compilation failed because `canonicalJsonBytes()` was absent; exit 1.
- **GREEN:** focused 1/1, complete subject 2/2, complete domain 20/20, and affected Maven reactor 20 tests passed.
- **Behavior:** quoted JSON string bytes escape quotation mark and reverse solidus; use `\\b`, `\\t`, `\\n`, `\\f`, and `\\r`; encode every other U+0000..U+001F control as lowercase `\\u00xx`; preserve U+2028/U+2029, supplementary characters, and non-normalized Unicode as UTF-8; emit no extra whitespace; and return fresh defensive arrays.
- **Scope:** exact sealed edits and pre/post hashes bind only `CanonicalExplanationText.java` and `CanonicalExplanationTextSpec.java`. All pre-existing documentation, dataset episode 0019, manifest, and other dirty paths remained present.
- **Git:** commit `4971e72357a13a3c9643567be408f252ad04e0e5`; committed tree `5f0cc559b025056be63b3a8e02939eef545beab0` unchanged.
- **Patch disclosure:** harness `sealed-worktree.patch` SHA-256 `2a4e4f...febf` is authentic but snapshots unrelated tracked dirty state and excludes the authorized files because they were untracked both before and after. It is retained as immutable evidence, not represented as the behavior delta. `bounded-behavior.patch` is independently reconstructed from sealed pre-reads, exact edits, post content, and hashes; reverse dry-run succeeds against the final files.
- **Privacy:** the derived candidate neutralizes private Maven roots and excludes wiki, host metadata, harness trailers, raw trace paths, rewards, and RL state.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent dataset-curator approval of the exact hashes is required.
