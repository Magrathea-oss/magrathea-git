@repository @repository-files @governance
Feature: Apply the verified Governance profile to development web file commits

  @REQ-WEB-214 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Publish exact file changes under the current branch and path rules
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the governed repository grants direct push under a verified file policy
    Then the editor offers only the admitted exact branch and path destinations
    When the operator edits a governed file on an existing branch and on a newly named branch
    Then native Git proves the governed parent and ref effects after restart
    And exact path denies and withdrawn Catalog grants prevent retained file commands
    And creation, deletion and binary writes use the same path-aware authority
    And a reserved, changed or unavailable profile prevents retained governed file writes

  @REQ-WEB-228 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Move a tracked file under one verified branch and path policy
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the governed repository grants direct push under a file move policy
    Then the captured source offers a governed move through the admitted branch choices
    When the operator tries a destination the selected branch policy does not permit
    Then the draft remains and Git and file audit evidence are unchanged after denied moves
    When the operator moves the file to a permitted destination on that existing branch and on a new branch
    Then native Git and audit evidence confirm one guarded commit on each admitted branch
    And revoked access or a reserved or replaced profile prevents another captured move

  @REQ-WEB-269 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Copy readable Git content under the destination branch and path policy
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the governed repository grants direct push under a copy destination policy
    Then the protected source offers only copy destinations with a verified write candidate
    When the operator chooses a copy path that the selected branch policy denies
    Then denied copies preserve the draft, Git objects, refs and file audit evidence
    When the operator copies the protected source to an allowed path on an existing and a new branch
    Then native Git and private audit evidence confirm both copies and the unchanged source
    And revoked access or a reserved or replaced profile rejects another captured copy

  @REQ-WEB-271 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Upload several files under one verified destination policy
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the governed repository grants direct push under a mixed upload policy
    Then the captured directory offers multiple-file upload through the verified branch choices
    When the operator sends a batch containing a denied path to the selected branch
    Then the upload draft remains and no Git objects, refs or audit evidence change
    When the operator uploads the same files to an admitted existing branch and an admitted new branch
    Then native Git and the audit confirm one commit per branch with every path under the same binding
    And stale tips, revoked grants and a reserved, missing or replaced profile refuse retained upload batches
