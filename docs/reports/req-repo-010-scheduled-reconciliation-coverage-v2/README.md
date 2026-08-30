# REQ-REPO-010 clean-reproducible coverage v2

This directory is the bounded authority for the final Git-only focused coverage run at commit `ee45f2070221430f08d70c4cfe543f76471fd455` and tree `7e21a5c5de4f8e0b2cc362e766c6ca8ea388f5b9`.

It supersedes the earlier coverage bundle only for the clean-reproducibility finding. The [v1 bundle](../req-repo-010-scheduled-reconciliation-coverage/) remains immutable historical gap evidence; its manifest SHA-256 is `eea75cc932e6370097804e52d6970231d06d85aefd84bf2441c3162ec61b600e`. The [technical evidence bundle](../req-repo-010-scheduled-reconciliation/) remains the RED-history authority; its manifest SHA-256 is `54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae`.

Result: the exact clean coverage command passed from committed Git evidence alone, with no target restoration between `clean` and `verify`. Both javaspec and Cucumber produced JaCoCo data, and the aggregate report covered dependent reactor modules. Focused class and method counters did not drift from v1.

This is coverage evidence with a retained separate-JVM instrumentation gap. It is not a completion, release, status-promotion, or project-wide coverage claim. REQ-REPO-010 remains source-declared `@not-implemented`.

- [Coverage summary](coverage-summary.md)
- [Machine-readable receipt](coverage-receipt.json)
- [Sanitized command log](00-clean-dual-bdd-coverage.log)
- [Sanitization receipt](sanitization-report.json)
- [Manifest](manifest.json)
- [Validator](validate-manifest.py)
