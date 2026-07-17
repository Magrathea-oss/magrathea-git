# Resume capsule — ExternalSubjectKey exact sequence identity

- Commit/tree: `844ca8a7f82e777d0e19c2a2b44a9019043065fb` / `0c96007e916af74073eddccf890e130b777e7976`
- Requirement/slice: `REQ-AUTH-004` / `REQ-AUTH-004-SPEC-001`
- Owner: `spec-driven`
- Current behavior: immutable `ExternalSubjectKey(issuer, subject)` uses exact Java string-sequence pair identity. Same pair is equal; issuer-case, subject-case, and composed/decomposed Unicode variants are distinct. No URI or Unicode normalization occurs.
- Production hash: `eeeeec6873361656be77c38a0db4d98fe1a5234f1fabc241328b6e89fb10f296`
- Specification hash: `a03677025ca7c4463e236d48a4ae1c98c8c9ffb5ac89a0c1237ef95135b83605`
- Last verified result: focused and complete-subject JavaSpec 1/1, full domain JavaSpec 6/6, module Maven verification PASS, zero pending generation work/stubs.
- Last failure: generated production was correct, but compilation exposed inherited JavaSpec `subject()` shadowing the generated record-component matcher; a specification-only direct accessor assertion corrected it.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed files: the two `ExternalSubjectKey` production/specification paths and `docs/dataset/**` for dataset-writer.
- Unresolved: independent dataset-curator review; remaining REQ-AUTH-004 validation, binding state, persistence, token/HTTPS, application, adapter, and acceptance behavior.
- Next permitted action: parent delegates read-only independent review of exact episode-0033 raw/candidate artifacts, source/seal hashes, describe/generate boundary, corrected DSL incident, bounded patch, and repository partition family. Do not rewrite immutable evidence or product history.
