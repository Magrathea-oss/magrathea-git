@repository @catalog @development
Feature: Understand when the local catalog created a repository
  The catalog records the creation instant of a new repository under its stable identity.
  A reader can distinguish this observation from dates in Git history.

  @REQ-WEB-045 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read an immutable repository creation date in the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the authorized detail and the empty repository's About statistics display its recorded creation instant
    And a hosted Git outage leaves the catalog creation date readable
    When the same online repository creation is replayed and the installation restarts
    Then the creation instant agrees with the original catalog row on a fresh mobile page
    And revoking repository read conceals its creation date and removes it from the browser

  @REQ-SQLITE-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open an older catalog without inventing creation dates
    Given a populated development catalog from before repository creation dates
    And a conflicting local trigger makes the date migration roll back before a retry
    When two catalog adapters open the earlier schema before the installation serves its repository page
    Then the original repository and its legacy-only sibling have no recorded creation instant
    And About discloses that the original creation date is unavailable
    And a repository created after that upgrade receives a date that survives another restart
