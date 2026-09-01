# REQ-REPO-015 focused attempt 01

- Classification: `HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED`
- Command: `./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never -Dtest=ReqRepo015AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test`
- Exit: `1`
- Executed: `1` scenario selected; the scenario stopped at source step 30.
- Exact failure: `The declared F1 preservation matrix changed`
- Failing binding: `CreatorPushPrincipalMismatchReconciliationSteps.requireF1RetainedPlan`
- Preserved sanitized log: `target/req-repo-015/req-repo-015-first-fully-bound.log`
- Sanitized log SHA-256: `9d985e71eb65ac30413a5d2430554d1113fa3b9a4dd1cffe1e222f8fee5f1cee`
- Pre-sanitization capture SHA-256: `85726855d099139b75f407509eb6ff4053cff5c60cf2ea141cd4c600547a855f` (ephemeral; private home prefix removed in the retained derivative).
- Production observation before the harness assertion: the expected typed `COMPLETION_EVIDENCE_MISMATCH`, rollback, zero READY result, and `FAILED_SAFELY` lifecycle path had occurred.
- Root cause: the harness expected the REQ-REPO-014 row label `creator direct Repository grants`; REQ-REPO-015 canonically supplies `direct Repository grants`.
- Correction boundary: one acceptance-harness string only; no production, Gherkin, POM, schema, or configuration change.
- This attempt is preserved and must not be represented as a product RED or as the first completed semantic GREEN.
