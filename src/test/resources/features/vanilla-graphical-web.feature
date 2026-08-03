@UC-VANILLA-GRAPHICAL-WEB
Feature: Deliver the first local-first vanilla graphical web release
  A single-node, single-administrator installation serves one original Magrathea Git
  single-page application from the same browser origin as its HAL/RFC 9457 API.
  These scenarios cover the graphical capabilities of that release: LOCAL browser
  sign-in and authenticated discovery, root and nested group management, durable
  online vanilla repository creation, graphical repository browsing, and the
  non-functional familiar GitHub-like presentation with an original identity.
  They reuse the established LOCAL bearer, HAL, vanilla SSH, and group capability
  language from the security, REST, nested-group, and SSH features without
  duplicating their negative matrices.

  @REQ-WEB-004 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Sign in through LOCAL bearer and discover only authenticated capabilities
    Given the packaged installation runs in "LOCAL" mode with exactly one immutable local-administrator UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And the production bundle serves the Magrathea Git single-page application and its HAL/RFC 9457 API from the same browser origin "https://git.example.test"
    And no browser credential, refresh token, or server-side session exists for the single-page application
    When an anonymous browser opens the API discovery entry at "/api"
    Then the response has media type "application/hal+json"
    And it advertises only the required HAL "self" link and one LOCAL credential-exchange affordance
    And it discloses no group, repository, administration, or other authenticated capability link
    And the credential-exchange target is discoverable without constructing or already knowing its path
    When the browser performs the credential exchange and retains the returned bearer token only in JavaScript process memory
    And a protected authenticated request to "/api" carries that bearer token
    Then the server validates the bearer and resolves the immutable local-administrator UUID before current authorization
    And the authenticated discovery advertises current-principal and root-groups navigation links
    And it advertises only capabilities the current principal may presently attempt
    When a protected request to "/api" carries no bearer token
    Then that request is denied with a generic 401 and a standards-compliant "WWW-Authenticate" challenge
    And no token is written to any browser store, cookie, URL, service-worker cache, or refresh-token channel
    When the browser page is reloaded or closed
    Then the memory-only bearer is lost and the same-origin single-page application requires sign-in again before any protected request

  @REQ-WEB-005 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Create and list root groups under an administrator-only namespace
    Given the authenticated local-administrator UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" is the sole administrator
    And the installation root scope is the namespace for root groups
    When the administrator creates root group "engineering" with the admitted root slug "engineering"
    Then the response returns one stable immutable UUID "GroupId" that is the root-group aggregate identity
    And the root group has canonical route data derived from its immutable slug and the installation root scope
    And the root slug "engineering" satisfies the admitted grammar "[A-Za-z0-9][A-Za-z0-9._-]{0,63}"
    When the administrator attempts to create root group "engineering" again under the root scope
    Then the attempt is rejected with a 409 "namespace-name-conflict" problem and no duplicate identity or route is created
    When an anonymous or non-administrator principal attempts to create a root group
    Then the attempt is denied without creating a group, a reservation, or any route data
    When the authenticated administrator lists root groups
    Then the bounded root-group page lists only the admitted root groups with their stable identities and canonical routes
    And a request for an absent or an unreadable root group returns an indistinguishable generic 404

  @REQ-WEB-006 @functional-requirement @not-implemented
  Scenario: Create nested subgroups and navigate one level at a time under parent GroupId authorization
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the authenticated administrator currently holds subgroup-creation authorization for that stable parent GroupId
    When the administrator creates subgroup "platform" under "engineering"
    Then subgroup "platform" receives its own stable GroupId and immutable parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the shared sibling namespace under parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6" reserves the admitted slug "platform" for the child group
    When the administrator attempts to create a repository also named "platform" under the same parent
    Then the attempt is rejected with a 409 sibling-conflict because one child group and one repository share one sibling namespace
    When the administrator creates subgroup "security" below "platform" at an arbitrary depth
    Then the new subgroup is created below the parent subgroup and the model has no business-defined fixed depth
    And every nested creation is authorized again against the stable parent GroupId at execution time
    When the administrator opens the "platform" group page
    Then the representation contains breadcrumbs from the visible root to the current group
    And it contains only the immediate child groups and immediate repositories of "platform"
    And it contains no recursive descendant tree, and deeper groups are reached by following links one level at a time

  @REQ-WEB-007 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Create an online vanilla repository through a durable idempotent protocol
    Given the authenticated local administrator holds repository-creation authorization for stable parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the request facts are the immutable principal UUID, stable parent GroupId, validated repository slug, explicit "VANILLA" repository kind, and a UUID idempotency key
    When the administrator creates repository "road-runner" in "engineering" with an "Idempotency-Key" header carrying a UUID
    Then the response returns one stable repository UUID that is the catalog identity
    And the creator is granted direct "REPOSITORY_READ" and "REPOSITORY_PUSH"
    And one compatible bare hosted repository is provisioned addressed only by the stable repository UUID
    And the canonical clone URI is "ssh://git@127.0.0.1:29418/~/engineering/road-runner.git"
    And no governance profile, Governance Git document, binding, or governance call is created or read for the "VANILLA" repository
    When the same request with the same key and the same facts is replayed
    Then it returns the exact recorded result for the same repository UUID and performs no duplicate reservation, grant, or provisioning
    When the same idempotency key is presented with different facts
    Then it is rejected with a 409 idempotency-conflict and no further effect
    When two different idempotency keys target the same sibling slug concurrently
    Then at most one reservation is acquired for the shared sibling namespace and one attempt succeeds while the other receives a 409 conflict
    And recovery retries only the exact durable plan and advances it forward-only from the "RECOVERY_REQUIRED" catalog state to verified "READY"

  @REQ-WEB-008 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Browse a vanilla repository graphically from one captured commit
    Given repository "engineering/road-runner" exists with stable repository UUID and explicit "VANILLA" repository kind
    And its default branch is "main" and its canonical clone URI is "ssh://git@127.0.0.1:29418/~/engineering/road-runner.git"
    When the administrator opens the repository overview page
    Then it presents the stable repository UUID, admitted slug, canonical route, "VANILLA" repository kind, default branch, and exact canonical clone URI
    When the administrator opens the code tree and "README.md"
    Then the tree entries and README content are all read from one captured commit and none from a later ref value
    When the administrator opens commit history
    Then the bounded all-parent history is anchored to the exact captured commit and states whether it is "COMPLETE" or "TRUNCATED" and the bound that applies
    And the history contains every reachable parent from the captured commit and omits commits that are not ancestors
    When the repository is empty
    Then the repository page returns a "200 EMPTY" representation with clone instructions and never a "404"

  @REQ-WEB-009 @non-functional-requirement @not-implemented
  Scenario: Present a familiar GitHub-like web experience with original Magrathea Git identity
    Given the production bundle serves the Magrathea Git single-page application from the API origin
    When a collaborator opens the web experience
    Then the information architecture for repositories, groups, and history follows familiar GitHub-like conventions to reduce learning cost
    And the product name, visual identity, components, assets, and copy are original Magrathea Git presentation
    And semantic icons are used for repository and group affordances
    And no GitHub, Octocat, or Invertocat name, logo, mascot, lockup, or other mark is presented as Magrathea Git branding
    And the experience neither claims nor implies affiliation with, endorsement by, or sponsorship by GitHub
