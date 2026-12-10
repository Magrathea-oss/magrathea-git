@repository @repository-files
Feature: Honor committed Git archive attributes

  @REQ-WEB-216 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Export the exact captured tree using its committed archive attributes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And two Git commits have different archive exclusions, substitutions and nested overrides
    Then ZIP and TAR.GZ exports agree with native Git at the captured commit and directory
    And an explicitly selected directory below an excluded ancestor exports no entries
    And the source archive substitutes the captured commit in the marked file
    And the development browser saves the attributed ZIP and TAR.GZ from the pinned views
    And reopening an attributed archive after repository READ is revoked discloses no source

  @REQ-WEB-249 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Export recorded submodules as empty directories at the captured Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a Git source revision records visible and excluded submodules whose targets are absent
    Then ZIP and TAR.GZ match native Git for submodule entries at the captured commit and directory
    And the pinned browser views save the exact source ZIP and TAR.GZ
    And range requests and validators describe the same archives containing the recorded submodule
    And current repository READ is required for a full download or a resumed submodule archive

  @REQ-WEB-231 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover archives that require an unavailable Git object
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the archive fixture captures a required file and an excluded file before the branch advances
    Then native Git and both download formats retain the original export rules when an excluded object is absent
    When the required blob becomes unavailable during an archive preflight
    Then ZIP and TAR.GZ offer the exact retry and download only after the required object is restored
    And an unavailable tree also reports the object failure before any archive is sent
    And an archive request after READ is withdrawn discloses no object state or attachment

  @REQ-WEB-232 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Protect a scoped archive when committed attribute inputs are unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And an archive fixture applies root, ancestor and local attributes to a captured directory
    Then the scoped archives match native Git and keep their exclusions after the branch advances
    When native Git can produce an archive with a missing applicable attributes blob
    Then ZIP and TAR.GZ withhold the incomplete export and retry the same selection after restoration
    And missing attributes outside the scoped directory and its ancestors leave the scoped archives available
