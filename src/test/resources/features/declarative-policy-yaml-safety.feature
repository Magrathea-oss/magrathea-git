@UC-DECLARATIVE-POLICY-ENGINE
Business Need: Compile untrusted policy YAML safely and deterministically
  Policy authoring must not introduce executable code, ambiguous parsing, unbounded work, or environment-dependent decisions.
  Rejection is an operational and security outcome, not a reason to weaken an active repository policy.

  @REQ-GOV-025 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Reject unsafe or ambiguous YAML before publication
    Given an authorized author submits a profile containing <unsafe construct>
    When the public policy engine parses and validates the YAML
    Then the candidate is rejected with a stable sanitized diagnostic
    And no immutable profile version or active binding is created from it

    Examples:
      | unsafe construct                         |
      | a duplicate mapping key                  |
      | an unknown field                         |
      | an anchor, alias, or merge key            |
      | a custom tag                             |
      | multiple YAML documents                  |
      | a script, expression, or executable hook |
      | filesystem or network access             |
      | an unsupported unbounded matcher         |

  @REQ-GOV-026 @non-functional-requirement @implemented-and-validated
  Scenario: Equivalent policy semantics compile to the same decision snapshot
    Given two accepted YAML documents differ only in semantically irrelevant ordering and supported shorthand
    When the same public engine normalizes, compiles, and hashes both documents with the same schema and compiler version
    Then both produce the same canonical semantic hash
    And the same complete input facts produce the same decision, diagnostics, and effect plan
    And source map order, wall clock, environment, filesystem, and network do not change the result

  @REQ-GOV-027 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Exceeding a configured policy-engine bound fails closed
    Given a profile or evaluation exceeds the configured <resource bound>
    When the public engine attempts to compile or evaluate it
    Then the operation fails with a bounded deterministic diagnostic
    And no incomplete scan or partial compilation is treated as conformant
    And an affected repository mutation is denied or reported retryable without changing refs

    Examples:
      | resource bound                 |
      | YAML byte, node, or depth limit |
      | matcher or transition count     |
      | refs or commands scanned        |
      | graph-walk work                 |
      | compile or evaluation time      |
      | memory or diagnostic size       |
