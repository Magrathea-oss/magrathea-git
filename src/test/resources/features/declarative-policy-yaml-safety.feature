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

  @REQ-GOV-027 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Enforce the immutable gov-limits-v1 policy-engine bounds
    Given "gov-limits-v1" and its semantic hash are part of the complete compiler or evaluation input and audit evidence
    And its hard cardinality, size, and work maxima are:
      | bounded input or work                         | hard maximum                              |
      | UTF-8 YAML                                    | 256 KiB                                   |
      | parsed nodes                                  | 8,192                                     |
      | nesting depth                                 | 32                                        |
      | any scalar                                    | 16 KiB                                    |
      | matchers                                      | 1,024                                     |
      | typed lifecycle and transition declarations  | 64 total                                  |
      | required checks                               | 32 per declaration                        |
      | distinct check references                    | 256 per profile                           |
      | receive-pack commands                        | 256                                       |
      | refs scanned per snapshot                    | 10,000                                    |
      | active lifecycle records scanned per snapshot | 256                                      |
      | graph work                                    | 100,000 unique commits or 200,000 parent edges |
      | deterministically accounted request allocation | 32 MiB                                  |
      | diagnostics                                   | 64, each at most 1 KiB                    |
      | encoded diagnostics or explanation           | 16 KiB total                              |
    And its operational deadlines are 2 seconds for parse plus compile, 250 milliseconds for pure evaluation, and 5 seconds for bounded Git, ref, and graph fact acquisition
    And the engine encounters <bounded condition>
    When the public engine attempts publication or a repository decision
    Then <required result>
    And the result identifies one stable bound ID, the configured limit, and the observed counter where safe
    And it exposes no elapsed timing, partial match, partial compilation, partial conformance, or partial allow
    And no repository ref changes
    And operators may lower external admission or concurrency limits, but changing a semantic limit requires a new named limit-set version

    Examples:
      | bounded condition                                                        | required result                                                        |
      | deterministic excess of a YAML, node, depth, or scalar maximum           | publication is REJECTED and mutation is DENIED_RESOURCE_BOUND          |
      | deterministic excess of a matcher, declaration, or check maximum         | publication is REJECTED and mutation is DENIED_RESOURCE_BOUND          |
      | deterministic excess of a command, ref, or lifecycle-record maximum      | publication is REJECTED and mutation is DENIED_RESOURCE_BOUND          |
      | deterministic excess of a commit or parent-edge graph-work maximum       | publication is REJECTED and mutation is DENIED_RESOURCE_BOUND          |
      | deterministic excess of accounted allocation or bounded output size      | publication is REJECTED and mutation is DENIED_RESOURCE_BOUND          |
      | scheduler saturation, deadline expiry, cancellation before complete facts, or inability to reserve an allowed allocation | the operational result is RETRYABLE_RESOURCE_UNAVAILABLE rather than a canonical policy allow or deny |
