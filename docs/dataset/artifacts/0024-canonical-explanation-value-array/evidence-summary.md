# Episode 0024 evidence summary

- Trace: `6a53476f-187d-46ba-a36d-cf207ae20d70`, sealed complete with exit code 0 and 167 events.
- Capture: `RAW_EVENT_STREAM`; agent `spec-driven`; prompt `bdd-java-spec-driven-v9`; workflow `bdd-java`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, fingerprinted before baseline.
- Existing-subject boundary: clean commit `13f5f91daafa9662127a97bf628f5acc0e3295de`, tree `16e04484d47c3b47cd91677a1cf470145f764185`; both complete preimages and hashes precede the first specification edit. Describe/generation is not applicable.
- RED: the one focused example fails compilation because `array(List<CanonicalExplanationValue>)` and `InvalidArrayValue` are absent.
- GREEN: focused 1/1, subject 3/3, Java 21 domain 24/24, Maven module 24 tests with BUILD SUCCESS, and machine report 1/1.
- Scope: exactly the production and JavaSpec files changed, with 85 insertions and no deletions.
- Behavior: empty/ordered arrays, exact caller order, recursive compact safe JSON, defensive input/output boundaries, and stable null rejection.
- Excluded: sorting, duplicate rules, parsing/raw bytes, aggregate schema/order builders, IDs/dependencies, hash roles, bounds, sidecars, and application behavior.
- Training status: `CURATED_SFT_CANDIDATE`; independent read-only curator approval is required.
