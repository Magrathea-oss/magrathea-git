@architecture @ddd
Feature: Preserve domain ownership and application boundaries
  Domain rules belong to their owning bounded context.
  Transport adapters delegate application behavior and cannot select a second catalog authority.

  @REQ-ARCH-001 @non-functional-requirement @implemented-and-validated
  Scenario: Repository browsing has one application boundary across HTTP and runtime composition
    Given the compiled repository browsing adapter and LOCAL open runtime composition
    Then the browsing adapter depends on Git application contracts without Namespace Catalog or storage dependencies
    And runtime composition exposes no route-based browsing or route-based read authorization bean

  @REQ-ARCH-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Stable repository reads reauthorize each subscription and contain boundary failures
    Given a bounded "<operation>" read using controlled catalog and Git application ports
    When the same read publisher is subscribed before and after revoking current read permission
    Then only the authorized subscription reaches hosted Git with the requested repository identity
    And a concealed context or a revocation after context resolution prevents every hosted read
    And mismatched context and snapshot identities are rejected without publishing content
    And catalog authorization and storage failures propagate without fallback reads

    Examples:
      | operation       |
      | tree            |
      | file            |
      | file-download   |
      | file-raw        |
      | source-archive  |
      | source-archive-tar-gz |
      | history         |
      | default-history |
      | commit-lookup   |
      | refs            |
      | ref-search      |
      | ref-continuation |
      | branch-inventory |
      | tag-inventory    |
      | tree-at-commit  |
      | history-at-commit |
      | commit-detail     |
      | commit-whitespace |
      | commit-file-page  |
      | commit-file-filter |
      | commit-copy-mode |
      | commit-diff-context |
      | containing-branches |
      | containing-tags     |
      | merge-combined-diff |
      | commit-patch      |
      | commit-mailbox-patch |
      | compare           |
      | compare-context   |
      | file-history      |
      | blame             |
      | commit-search     |
      | commit-pattern-search |
      | commit-object-search  |
      | commit-authors    |
      | file-search       |
      | scoped-file-search |
      | file-search-page   |
      | code-search       |
      | branch-feed       |
      | language-source   |
      | language-source-selection |
      | push-activity      |
      | statistics        |

  @REQ-ARCH-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Reject a hosted result for a different commit than the selected snapshot
    Given a bounded "<operation>" read using controlled catalog and Git application ports
    Then an unexpected hosted commit identity or read selection fails without publishing content

    Examples:
      | operation         |
      | file              |
      | file-download     |
      | file-raw          |
      | source-archive    |
      | source-archive-tar-gz |
      | tree-at-commit    |
      | history-at-commit |
      | commit-detail     |
      | commit-whitespace |
      | commit-file-page  |
      | commit-file-filter |
      | commit-copy-mode |
      | commit-diff-context |
      | containing-branches |
      | containing-tags     |
      | merge-combined-diff |
      | commit-patch      |
      | commit-mailbox-patch |
      | compare           |
      | compare-context   |
      | file-history      |
      | blame             |
      | commit-search     |
      | commit-pattern-search |
      | commit-object-search  |
      | commit-authors    |
      | file-search       |
      | scoped-file-search |
      | file-search-page   |
      | code-search       |

  @REQ-ARCH-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Code Review owns current authorization and stable identity for pull request reads
    Given the compiled pull request HTTP adapter
    Then its only product dependencies are Code Review application contracts and web presentation
    And the "<operation>" read repeats catalog and operation-specific authorization on every subscription
    And a foreign context, mismatched result or failed dependency never supplies review content

    Examples:
      | operation       |
      | list            |
      | closed-list     |
      | merged-list     |
      | title-search    |
      | merged-search   |
      | branch-list     |
      | commit-list     |
      | detail          |
      | conversation    |
      | review-activity |

  @REQ-ARCH-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: The Git read application publishes only the requested directory and bounded immediate entries
    Given a bounded "<operation>" read using controlled catalog and Git application ports
    Then a different tree path, escaped child, duplicate child or inconsistent window is rejected after one authorized read

    Examples:
      | operation      |
      | tree           |
      | tree-at-commit |
