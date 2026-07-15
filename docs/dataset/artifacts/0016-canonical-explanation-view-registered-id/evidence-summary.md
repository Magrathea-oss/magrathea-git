# Evidence summary — 0016-canonical-explanation-view-registered-id

- **Target:** one `spec-driven` pure-domain JavaSpec new-subject slice, `REQ-GOV-039-SPEC-001`.
- **Capture:** sealed `RAW_EVENT_STREAM`, 497 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Boundary:** both paths were absent. `describe` generated the initial specification and no production. The first spec edit preceded production. Dry-run wrote nothing. Call `call_7TYo5mSGTbsu6inqutZVRcD2|fc_0e94671963a991ff016a57655adad88195b69c4e6b1b5d6df3` first created production and explicitly reported `Generated record skeleton: src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationView.java`.
- **RED:** generated skeleton compiled; one expectation failed, with 1 total, 0 passed, 1 failed, 0 pending.
- **GREEN:** exact `audit-v1` acceptance plus stable typed rejection; focused 1/1, domain 16/16, Maven reactor BUILD SUCCESS, zero pending.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationView.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationViewSpec.java` were added. Unrelated Gherkin/docs/Cucumber work was preserved.
- **Git:** commit `9fb8b304941d5f00c720ed7702b093dbb6fd69dd`; committed tree `f014050f6f73b468760dff25b63870327716a535` unchanged.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent curator approval required.
