# Evidence summary — 0017-canonical-explanation-ordinal-unsigned-decimal

- **Target:** one `spec-driven` pure-domain JavaSpec new-subject slice, `REQ-GOV-039-SPEC-002`.
- **Capture:** sealed `RAW_EVENT_STREAM`, 305 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Boundary:** both paths were absent. `describe` generated the initial specification and no production. The first spec edit preceded production. Dry-run wrote nothing. Call `call_Z1NopKWNvV4r9yobO0vxarw4|fc_0a80235ebe7990a0016a576f432a9481959abbc714adbc8776` first created production and explicitly reported `Generated record skeleton: src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationOrdinal.java`.
- **RED:** the generated empty record could not compile against the specified string constructor, `value()` accessor, and `InvalidOrdinal`; command exit 1.
- **GREEN:** focused 1/1, complete domain/module 17/17, Maven reactor BUILD SUCCESS with 17 tests, zero failures/errors/skips.
- **Behavior:** exact `0` or positive ASCII decimal strings without sign/leading zero are preserved; invalid forms throw stable public `InvalidOrdinal`.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationOrdinal.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationOrdinalSpec.java` were added. Existing documentation, Gherkin, Cucumber, dataset, acceptance, and `CanonicalExplanationView` work was preserved.
- **Git:** commit `9fb8b304941d5f00c720ed7702b093dbb6fd69dd`; committed tree `f014050f6f73b468760dff25b63870327716a535` unchanged.
- **Reports:** requested JSON report files were absent; sealed console commands/results and exit states are authoritative evidence.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent curator approval required.
