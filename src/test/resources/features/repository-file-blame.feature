@repository @file-blame
Feature: Attribute lines of a pinned text file to Git commits

  @REQ-WEB-039 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect line origins across an edited rename, merge and ignored formatting revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And two branches contribute lines to a renamed file with a pinned ignore-revisions list
    Then each blame line agrees with native Git for both configured and ordinary attribution
    And attribution distinguishes empty, binary, oversized and invalid ignore configuration states
    And the browser restores blame pages, attribution mode and the file before a selected change
    And following a blame line opens its original commit, path and selected source line
    And exact blame rejects invalid selections, foreign objects and current permission revocation

  @REQ-WEB-080 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the selected blame window after temporary storage loss
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And two branches contribute lines to a renamed file with a pinned ignore-revisions list
    Then keyboard retry restores the same blame lines and attribution mode after an outage
    And retrying blame after revocation shows no lines or attribution links

  @REQ-WEB-135 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected error in a selected blame window
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And two branches contribute lines to a renamed file with a pinned ignore-revisions list
    Then an unexpected attribution error shows its logged reference and retries the exact line window and mode
    And a denied blame retry clears the reference and attribution links

  @REQ-WEB-220 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Trace moved and copied lines to their original Git files
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a later Git commit copies lines from an unchanged file and moves a block within another file
    Then traced blame matches native Git with and without the captured ignore list
    And the browser restores traced blame after the branch moves and opens the original source line
    And invalid trace options and revoked READ cannot disclose attribution

  @REQ-WEB-250 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Ignore whitespace when attributing lines at a captured Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records a whitespace-only revision and a substantive change in a pinned text file
    Then ignoring whitespace agrees with native Git for both ignore-list choices and movement tracing
    And the mobile browser keeps the whitespace choice on the captured window through retry and branch movement
    And the ordinary mode and the original source link remain available from the selected window
    And invalid whitespace options and revoked READ disclose no blame lines

  @REQ-WEB-233 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry exact blame when Git cannot read an attribution input
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a pinned blame fixture has individually stored Git objects
    When a parent commit becomes unavailable and native Git produces partial blame
    Then the partial attribution is withheld and keyboard retry recovers the same Git line window after the branch moves
    And a missing source blob, historical object or configured ignore blob reports a safe failure only where required
    And a fresh denial conceals object availability for the captured blame

  @REQ-WEB-266 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find the integration commit that introduced a line
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And two branches contribute lines to a renamed file with a pinned ignore-revisions list
    Then first-parent blame matches native Git and attributes the side branch line to the merge
    And the browser keeps first-parent blame on the same window after the branch advances
    And invalid traversal options and revoked READ disclose no blame lines
