# Evidence summary — 0018-canonical-explanation-hash-sha256

- **Target:** one `spec-driven` pure-domain JavaSpec new-subject slice, `REQ-GOV-039-SPEC-003`.
- **Capture:** sealed `RAW_EVENT_STREAM`, 263 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Boundary:** both paths were absent. `describe` generated the initial specification and no production. The first spec edit preceded production. Dry-run wrote nothing. Call `call_CsBogs0NYv9OL4ImGtI1sRJC|fc_03b518ed3f5e7683016a57798f38ec81919035f9421d1de998` first created production and explicitly reported `Generated class skeleton: src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationHash.java`.
- **RED:** the generated skeleton could not compile because stable `InvalidCanonicalBytes` was missing; command exit 1.
- **GREEN:** focused 1/1, complete domain/module 18/18, Maven reactor BUILD SUCCESS with 18 tests, zero failures/errors/skips.
- **Behavior:** non-null caller-supplied canonical bytes are hashed directly to exactly `sha256:` plus 64 lowercase hexadecimal SHA-256 characters; equal bytes yield equal values, changed bytes differ, and null throws stable public `InvalidCanonicalBytes`.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationHash.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationHashSpec.java` were added. Existing documentation, Gherkin, Cucumber, dataset, acceptance, `CanonicalExplanationView`, and `CanonicalExplanationOrdinal` work was preserved.
- **Git:** commit `9fb8b304941d5f00c720ed7702b093dbb6fd69dd`; committed tree `f014050f6f73b468760dff25b63870327716a535` unchanged.
- **Reports:** focused/full JavaSpec and generation reports were emitted, read, and bound by final SHA-256 values.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent curator approval required.
