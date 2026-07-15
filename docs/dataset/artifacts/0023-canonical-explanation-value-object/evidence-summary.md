# Evidence summary — 0023-canonical-explanation-value-object

- **Target:** one `spec-driven` existing-subject pure-domain JavaSpec continuation for REQ-GOV-039 canonical JSON object construction.
- **Capture:** sealed `RAW_EVENT_STREAM`, 248 events, complete zero-rooted chain, exit 0; events SHA-256 `92545af26abcc0c574f78ee878efeec10d11e10c3251427b614f4510e27414c4`.
- **Executable provenance:** failed root fingerprint precedes corrected pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact JAR, and SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Continuation boundary:** complete sealed pre-edit reads/hashes bind both already-untracked episode-0022 files; describe and generation were correctly omitted.
- **RED/GREEN:** subject baseline 1/1; one specification edit; missing `Member`, `object`, and `InvalidObjectValue` compilation RED; one production edit; focused 1/1, subject 2/2, Java 21 domain 23/23, Maven verify, and diagnostics GREEN. The default Java 8 domain attempt is retained before correction.
- **Behavior:** empty/unordered finite objects, stable null/duplicate rejection, defensive input/output, unsigned UTF-16 name ordering, and recursively canonical whitespace-free safe-value JSON.
- **Scope:** final production/spec hashes are `b4f59f01439240095162b3cdb5b0d196043a786e7e9403b697402ca9d3861ebb` and `f46b4e9e010d302193e71a41b2605393983bff75d64c332c57c23b4b1d7b907d`; commit/tree and porcelain are unchanged.
- **Patch disclosure:** sealed worktree patch `12f347bb82d786bf89572b71ec556e9b54f9876ee92e3c5c0c2e267762e4ddbb` is unrelated tracked-state provenance and excludes the source delta. The bounded patch is reconstructed from sealed preimages, edits, postimages, and hashes.
- **Privacy/curation:** neutral derived paths, no harness trailer or RL state; `CURATED_SFT_CANDIDATE` only pending independent review.
