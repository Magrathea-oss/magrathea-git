@authentication @web @development
Feature: Explicit single-operator web access for development
  The open posture resolves browser requests to the existing local administrator.
  Catalog authority still comes from current grants and SSH still requires a registered key.

  @REQ-WEB-303 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse every repository in a group larger than one catalog page
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And one group contains 96 immediate repositories and a separate group has one repository
    Then the group advertises an exact continuation that returns every remaining repository once
    And the continuation is rejected for a different group and when its syntax is invalid
    And the no-login browser follows the continuation and restores both pages through history and reload
    And the reader can open the last repository from the second page

  @REQ-WEB-288 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Start the no-login browser and local Git SSH with one development command
    Given a fresh development data directory and a client OpenSSH public key
    When the operator starts the packaged development launcher with that public key
    Then the launcher initializes one key binding and advertises loopback Git SSH without provisioning a repository
    When a no-login browser creates a repository and Git pushes through the advertised SSH address
    And the operator restarts the same development launcher
    Then the same browser link and strict native clone recover the commit and the original host key
    And an invalid SSH key makes the launcher stop before the web or Git listener starts
    And the launcher without a key option still opens the no-login web without starting Git SSH

  @REQ-WEB-287 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Enroll the local administrator's SSH key before creating a repository in the browser
    Given an initialized stopped development installation has an OpenSSH key for enrollment
    When the operator enrolls that key twice through the stopped-service command
    Then both receipts identify the original local administrator and the Git catalog remains empty
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes a commit through the browser-created repository's advertised SSH address
    Then the browser and a fresh native clone reopen that same commit after restart
    And current repository READ is still required and enrollment is refused while the service runs
    And stopped-service enrollment refuses a revoked key and a key bound to another principal

  @REQ-WEB-281 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse an offline-provisioned Git repository from an online-created namespace
    Given the stopped development installation provisions a Git repository for the local administrator
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then both repositories are listed at their original stable identities
    And stopped-service provisioning refuses the name owned by the online repository
    And same-name sibling requests leave the namespace reservations and grants intact
    When native Git pushes a commit through the offline repository's advertised SSH address
    Then the anonymous browser and a fresh native Git clone read that exact commit after restart

  @REQ-WEB-286 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open an offline-provisioned repository once its exact namespace exists
    Given the stopped development installation provisions a Git repository for the local administrator
    When native Git publishes a commit before the offline repository has a web namespace
    And a clean browser opens the packaged application without a bearer through its shell entry paths
    Then the missing web namespace conceals the pinned repository without changing the catalog or Git ref
    And inconsistent offline provisioning evidence still produces a sanitized catalog error
    When the browser creates a parent route with a different case
    Then the pinned repository stays unavailable
    When the browser creates the exact missing group and the development service restarts
    Then the same pinned URL opens the original repository and Git commit without login

  @REQ-WEB-166 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry unconfirmed repository creation from its nested group after a restart
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates two subgroup levels and loses the repository creation response body
    Then the nested repository form keeps its name and offers an exact retry
    When the installation restarts and the operator retries the same repository creation
    Then the second submission returns the original durable result and opens the repository from its nested group

  @REQ-WEB-298 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Preserve the creation key when a successful response names a different stable parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates two subgroup levels and receives a creation receipt for the wrong parent
    Then the nested repository form keeps its name and offers an exact retry
    And the same creation key cannot be replayed against the other stable group
    When the installation restarts and the operator retries the same repository creation
    Then the second submission returns the original durable result and opens the repository from its nested group

  @REQ-WEB-299 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Restore an unconfirmed creation after reloading its development tab
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates two subgroup levels and loses the repository creation response body
    Then the nested repository form keeps its name and offers an exact retry
    And the pending name stays scoped to its original group
    When the development service restarts and the operator reloads the nested group
    Then the reloaded tab restores the unconfirmed name without sending another creation
    When the operator submits the restored repository creation
    Then the second submission returns the original durable result and opens the repository from its nested group
    And confirmation clears the recovered attempt from the tab

  @REQ-WEB-141 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a repository opening failure under current catalog authorization
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then a repository detail failure from the catalog shows its logged reference and retries the same Code destination
    And the same recovery restores a direct repository section without changing browser history
    And revoking READ before retry conceals the repository identity and clears its failed request actions

  @REQ-WEB-146 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover repository namespace context at the failed group
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the default commit contains a README and the previous commit has only a project document
    When the browser opens captured Code and the owning group read fails unexpectedly
    Then the namespace failure shows a logged reference and preserves the authorized Code listing
    When the reader retries the owning group
    Then the breadcrumb is restored at the same repository destination
    And a higher ancestor failure retries from that group and keeps the confirmed child breadcrumb
    And a late namespace retry leaves a newer repository destination intact
    And an ancestor that becomes unavailable before retry stays concealed without stale recovery actions

  @REQ-WEB-033 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Push the first commit using the empty repository page and browse its actual content
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the empty repository default branch is "<branch>"
    Then Code offers the server-advertised SSH URL and copies the exact clone command
    And the repository header identifies the actual unborn branch without inventing a commit
    And native Git protocol v2 lists no refs and clones the unborn branch advertised by the server
    And the empty repository offers commands for the actual unborn default branch
    And Code and setup commands remain usable with keyboard and at a narrow viewport
    When the operator executes the displayed "<workflow>" instructions with "<local-origin>" using a registered SSH key
    Then reloading shows the pushed README, exact file content, and commit history
    And history rejects shorthand and revision expressions instead of resolving them
    And a fresh clone through the displayed SSH URL contains that exact commit
    And repository read revocation hides the clone affordance and rejects SSH reads

    Examples:
      | branch       | workflow | local-origin     |
      | main         | new      | no origin        |
      | main         | existing | no origin        |
      | work's-start | new      | no origin        |
      | work's-start | existing | a tracked origin |

  @REQ-WEB-034 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Do not confuse unavailable SSH or Git data with an empty repository
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the repository onboarding encounters "<condition>"
    Then onboarding reports "<outcome>" without invented clone or empty-state facts

    Examples:
      | condition                         | outcome                      |
      | disabled SSH listener             | SSH clone unavailable        |
      | unavailable Git storage           | Repository state unavailable |
      | unborn HEAD with an existing ref  | no empty repository setup    |

  @REQ-WEB-150 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Verify the SSH server before the first clone
    Given the operator has the local startup log of an open development installation with a stale copy of its host public key
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the startup log identifies the actual loaded host key at the advertised SSH endpoint
    And at 320 and 390 CSS pixels wide Code opens by pointer from its initial visible position and the toolbar label fits
    And opening Code by keyboard shows the startup fingerprint instructions on desktop and mobile
    And a strict native Git client clones with the verified host key

  @REQ-AUTH-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Manage a real installation from the packaged browser without a login
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the created groups grant repository creation to the existing administrator
    And reloading the browser retains access without credentials or browser storage
    And restarting the runtime preserves the same catalog and anonymous access
    And the browser-created repository is reachable by a registered SSH key in the same process
    And removing the current group creation grant hides the creation link and denies another anonymous repository creation
    And open web access exposes no credential exchange and refuses foreign-origin mutations

  @REQ-SEC-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Refuse accidental or mixed open web configuration before listening
    Given an initialized development installation with open configuration "<configuration>"
    When the development HTTP runtime attempts to start
    Then the invalid open configuration leaves the HTTP port unbound

    Examples:
      | configuration             |
      | missing enablement        |
      | missing acknowledgement   |
      | simultaneous local bearer |
      | simultaneous oidc         |
      | incomplete administrator  |
      | non-loopback cleartext    |
