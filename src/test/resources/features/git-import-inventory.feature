@UC-GIT-IMPORT-INVENTORY
Feature: Inventory staged Git bundles before repository import
  An operator can inspect an external Git artifact before hosting it.
  The report preserves the native bundle header and records the source transfer size.
  Native Git defines the direct refs, object identities and symbolic HEAD throughout capture and transfer.

  @REQ-GIT-IMPORT-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inventory the exact advertised refs and object IDs without changing the source
    Given a native Git bundle has two branches at one tip, an annotated tag and a notes ref
    When the operator inventories the staged bundle through the executable
    Then its byte size, SHA-1 format and ordered advertised refs agree with native Git
    And the report preserves HEAD as an object ID without guessing its symbolic branch
    And the staged bundle and native source refs remain unchanged

  @REQ-GIT-IMPORT-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Surface source format and missing prerequisites before import
    Given native Git produces a <source> bundle
    When the operator inventories the staged bundle through the executable
    Then the report shows <format> and <history> with the original advertised object IDs
    And the staged bundle and native source refs remain unchanged

    Examples:
      | source       | format | history                  |
      | incremental  | sha1   | PREREQUISITES_UNVERIFIED |
      | filtered     | sha1   | FILTERED_HEADER          |
      | SHA-256      | sha256 | STANDALONE_HEADER        |

  @REQ-GIT-IMPORT-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Refuse an installation directory, symbolic link or non-Git file as a staged bundle
    Given a native Git bundle has two branches at one tip, an annotated tag and a notes ref
    When the operator tries to inventory a directory, a symbolic link and a non-Git file
    Then each input is refused without disclosing source paths or refs
    And the staged bundle and native source refs remain unchanged

  @REQ-GIT-IMPORT-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Verify every advertised object and the complete standalone payload
    Given native Git produces a standalone <source> bundle for object verification
    When the operator verifies the staged bundle in the selected scratch directory
    Then the verification proves the native ref names, direct object IDs and exact bundle digest
    And the selected scratch directory is empty and the original source is unchanged

    Examples:
      | source        |
      | sha1          |
      | sha256        |
      | sha1 reftable |
      | HEAD-only     |

  @REQ-GIT-IMPORT-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Withhold payload verification for incomplete objects or unusable advertised refs
    Given the payload verification fixture uses a <fault> bundle
    When the operator verifies the staged bundle in the selected scratch directory
    Then the command refuses payload verification with a bounded diagnostic
    And the selected scratch directory is empty and the original source is unchanged

    Examples:
      | fault                     |
      | truncated payload         |
      | missing advertised object |
      | filtered                  |
      | incremental               |
      | invalid full ref          |
      | duplicate branch          |
      | duplicate HEAD            |
      | conflicting ref prefix    |
      | unqualified pseudoref     |

  @REQ-GIT-IMPORT-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Transfer a verified external repository to the development installation with native Git
    The same transfer runs against the direct JAR and the rootless production image.
    Given a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref
    And the packaged no-login development installation creates an empty VANILLA repository
    And the import destination uses the selected packaged runtime
    When the native client attempts a multi-ref mirror push and then publishes the source default alone
    Then only the first individually published ref exists under the destination UUID
    When the destination restarts and the operator resumes the import from the same bundle
    Then an expected-absent push cannot overwrite the existing destination ref
    And the operator command publishes the missing refs and restores the captured symbolic default through the advertised settings link
    Then a fresh native clone and the no-login browser read the exact original Git history
    And the original bundle, destination identity and private Governance Git authority are preserved

  @REQ-GIT-IMPORT-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Plan a VANILLA bundle transfer from exact native destination refs
    Given the transfer planning fixture has <state> evidence from native Git
    When the operator plans the verified bundle transfer through the packaged command
    Then the command reports <outcome> using the exact direct Git objects
    And planning preserves the bundle, destination refs and selected scratch parent

    Examples:
      | state                 | outcome                |
      | empty destination     | all missing refs       |
      | interrupted transfer  | only missing refs      |
      | completed transfer    | no pending refs        |
      | divergent tag         | a differing object     |
      | unexpected branch     | an unexpected ref      |
      | duplicate observation | a bounded refusal      |
      | peeled observation    | a bounded refusal      |
      | wrong digest          | a bounded refusal      |
      | SHA-256 source        | a bounded refusal      |
      | HEAD-only source      | a bounded refusal      |

  @REQ-GIT-IMPORT-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resume the operator transfer after a native SSH push fails
    Given a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref
    And the packaged no-login development installation creates an empty VANILLA repository
    When the operator command loses SSH access on its second native push
    Then only the first accepted ref persists and the command stops sending refs
    When the destination restarts and the operator reruns the command with the same bundle
    Then the command publishes only the remaining refs and verifies the completed native ref set
    And rerunning the complete transfer records no new pushes
    And the original bundle, destination identity and private Governance Git authority are preserved

  @REQ-GIT-IMPORT-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Refuse an automated Git import into a divergent destination
    Given a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref
    And the packaged no-login development installation creates an empty VANILLA repository
    When the destination already contains a source branch name at a different exact Git object
    Then the operator command reports the conflict and sends no native push
    And the destination refs and stored Git objects preserve their exact prior state

  @REQ-GIT-IMPORT-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Identify a native push timeout after the destination accepts the ref
    Given a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref
    And the packaged no-login development installation creates an empty VANILLA repository
    When the operator's second native push stalls after the destination accepts its ref
    Then the operator reports the native push timeout and the two accepted refs remain exact
    When the destination restarts and the operator reruns the command with the same bundle
    Then the command publishes only the remaining refs and verifies the completed native ref set
    And rerunning the complete transfer records no new pushes

  @REQ-GIT-IMPORT-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resume a manifest of sixteen VANILLA transfers after a failed native push
    The manifest operator runs on the workstation and reaches the selected packaged destination over the published endpoints.
    Given one packaged no-login installation has sixteen empty destinations and their verified Git bundles
    And the manifest destinations use the selected packaged runtime
    When the batch command loses SSH access while publishing the second repository
    Then the batch reports the failed entry and only the first repository has its exact Git refs
    And the first repository exposes the captured default branch through native SSH
    When the installation restarts and the operator reruns the same manifest
    Then the batch publishes only the fifteen remaining repositories and verifies every native ref set
    And replaying the manifest sends zero pushes and preserves all source bundles

  @REQ-GIT-IMPORT-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Check the whole transfer manifest before publishing any repository
    Given the packaged no-login installation has three empty destinations and their verified Git bundles
    When the operator runs a manifest with duplicate destinations
    Then the batch refuses the manifest without a native push
    When the final destination contains a source ref at a different exact Git object
    Then the valid batch reports the final conflict during preflight without publishing any entry
    And all destination refs and source bundles preserve their prior values

  @REQ-GIT-IMPORT-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Capture verified bundle bytes and the exact native source HEAD
    Given native Git supplies a <source> repository for source capture
    When the operator captures the source into a new bundle through the executable
    Then the capture records the exact native HEAD posture, direct refs and verified bundle digest
    And the published bundle verifies independently and the private scratch directories are cleaned

    Examples:
      | source                    |
      | same-tip symbolic         |
      | detached                  |
      | unborn with other refs    |
      | bare SHA-256              |
      | multi-worktree             |

  @REQ-GIT-IMPORT-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Withhold source capture when the selection or publication cannot be trusted
    Given the source capture fixture has a <condition> condition
    When the operator captures the source into a new bundle through the executable
    Then the capture fails without publishing or replacing an artifact
    And source capture preserves the observed Git state and cleans its private scratch directories

    Examples:
      | condition             |
      | pre-existing output   |
      | worktree subdirectory |
      | concurrent HEAD change |
      | concurrent output creation |
      | source metadata output |
      | linked worktree metadata output |

  @REQ-GIT-IMPORT-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Refuse a symbolic-default cutover with mismatched source or destination evidence
    Given a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref
    And the packaged no-login development installation creates an empty VANILLA repository
    When the operator selects <invalid> for default restoration
    Then the operator command refuses the selected default restoration before sending a native push
    And the selected repository retains its original symbolic HEAD and has no published refs

    Examples:
      | invalid                                 |
      | a different repository API              |
      | a receipt for a different bundle digest |

  @REQ-GIT-IMPORT-015 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect a transfer manifest without changing any destination
    Given a packaged no-login manifest selects an unapplied default, matching refs and an empty destination
    When the operator runs the manifest in read-only mode
    Then the receipt reports the observed ref state and work remaining for each entry in order
    And the inspection makes no native push and preserves all destination refs, symbolic defaults and source bundles
    When the final destination contains a source ref at a different exact Git object
    Then the read-only command reports the late conflict with the exact native object IDs and retains prior observations
    And the inspection makes no native push and preserves all destination refs, symbolic defaults and source bundles

  @REQ-GIT-IMPORT-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Restore the native symbolic default through the packaged LOCAL installation
    Given a packaged LOCAL installation has an empty VANILLA destination and a verified bundle captured from a different default branch
    When the operator tries the manifest without LOCAL authorization
    Then the preflight fails and no native refs or symbolic HEAD change
    When the operator chooses an API origin that is different from the manifest destination
    Then the bearer is withheld and the manifest is refused before any native push
    When the operator supplies the LOCAL bearer through stdin and runs read-only preflight for the selected origin
    Then the receipt identifies the exact pending ref and symbolic default without publishing anything
    When the operator loses the current repository PUSH grant and submits the previously advertised default selection
    Then the LOCAL API refuses the selection and removes the default affordance without changing native Git
    When the operator applies and replays the manifest with the same LOCAL authorization
    Then native Git confirms the captured symbolic HEAD and exact refs and replay sends zero pushes
