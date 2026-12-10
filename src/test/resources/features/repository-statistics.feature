@repository @repository-analytics
Feature: Inspect repository statistics in the development web
  A reader can see how many refs and reachable default-branch commits the repository contains,
  and how many file bytes its hosted Git directory occupied during the latest measurement.

  @REQ-WEB-044 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect scoped repository statistics from the development Code overview
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the authorized repository statistics distinguish an unborn branch from an empty count of refs
    When a merge repository contains more branches and tags than the revision selector returns
    Then the statistics agree with native Git for all local branches, tags and reachable default commits
    And About opens the dated statistics for the default branch on desktop and a selected mobile revision
    When only the default history exceeds the statistics traversal budget
    Then branch and tag totals remain available and the browser discloses the uncounted history
    And the ref budget includes the last admitted branch and tag and suppresses each overflowing total independently
    And current read revocation conceals the statistics resource and its affordance

  @REQ-WEB-046 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect the dated size of the hosted Git repository in the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then About reports the dated file bytes of that repository's hosted Git directory before the first commit
    When the hosted repository gains Git objects, hard links and symbolic links
    Then reopening Statistics on mobile measures the current in-scope file bytes and excludes linked targets
    And the storage measurement includes a 32-level directory and reports a deeper subtree as unmeasured
    And exceeding the storage scan budget suppresses the byte total while keeping Git counts and the creation date
    And revoking repository read conceals the hosted storage measurement

  @REQ-WEB-142 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover Statistics in the current Code view
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the authorized repository statistics distinguish an unborn branch from an empty count of refs
    When a merge repository contains more branches and tags than the revision selector returns
    Then an unexpected Statistics failure shows its logged reference and retries only the report
    And a typed Git outage offers another Statistics read without a log reference
    And a denied Statistics retry clears its reference and hides the measurements and creation date
