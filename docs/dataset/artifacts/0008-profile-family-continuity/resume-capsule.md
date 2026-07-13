# Resume capsule — 0008-profile-family-continuity

- Current commit: `8ec63f9e5ba0ab9aaa52ef5c2f17944cde1bc402`
- Current HEAD tree: `65b86e611fa9d37c18b518ce9e4b91d3773dac3a`
- Current allowed-path candidate tree: `9ca6311ea57dfc9c234e06643cefabd7832dcbe5`
- Requirement/scenario: `REQ-GOV-006` / `Reject an in-place switch to another profile family in R1`
- Owning agent: `spec-driven`
- Current behavior: a `ProfileFamilyContinuity` value authorizes a candidate from the repository lifetime family, denies another family with stable R1 remediation, and rejects blank/null family state.
- Production hash: `a8346e800014dfadadc8b1feada8d950ab4af03c6835ddacb27a06c20f56e8d8` (1,392 bytes)
- Specification hash: `c1d607dacd4e328e9eb66536f845cf1a654202cf56ed865c6ef16bd027bb1291` (2,376 bytes)
- Last verified result: final focused JavaSpec 1/1, domain 8/8, module 8/8, full reactor `BUILD SUCCESS`, zero pending; dataset-writer replayed focused 1/1 with the sealed JAR.
- Last failure/stop: no terminal failure. Corrected raw incidents include constructor-evidence ambiguity and unsupported repeated subject construction; both preceded final specification integrity and GREEN.
- JavaSpec fingerprint: `1.0.0-RC4-dev-e62cb32`, JAR SHA-256 `61ac841b8d2e6d83b0db84e084a81a44b640440541d03224bb3e63c618cc42d6`.
- Allowed product files: `ProfileFamilyContinuity.java`, `ProfileFamilyContinuitySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; Story/application authorization, active-binding persistence, unchanged-binding proof, and full `REQ-GOV-006` acceptance remain outside this pure-domain slice.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes; product integration returns to the workflow owner.
