# Magrathea Git executable requirements backlog

These shared feature files are the single Gherkin source for all future Cucumber runners and validation modes. Runner-specific copies must not be created.

Every scenario is tagged with a stable `@REQ-*` identifier, a requirement classification, and `@not-implemented`. The tags describe the current evidence accurately: no application implementation or executable glue exists yet. Status must be changed only after relevant implementation and validation evidence exists; protocol-only checks must use `@protocol-smoke` and cannot upgrade a requirement status.

## Product terms still needing decisions

The scenarios deliberately avoid choosing semantics that Chapter 1 and the domain research leave unresolved:

- named role vocabulary (`owner`, `maintainer`, `developer`, `reporter`) and the mapping from roles to action permissions;
- local permission overrides, denial precedence, visibility, membership removal, and inherited-membership presentation;
- group/repository slug collisions, namespace moves, and redirects;
- web login and administrator bootstrap;
- whether default-branch direct updates are forbidden universally or by configurable policy, and who may bypass protection;
- pull request draft/reopen behavior, review and approval rules, same-repository versus fork sources, and merge strategy selection;
- measurable responsive, accessibility, browser, localization, performance, contention, backup, recovery, and availability targets;
- the precise acceptance criteria for “GitHub-familiar” beyond the navigation stories in this backlog.

These terms must be refined with the product owner rather than inferred by step definitions.

## Deferred Git Flow governance

Git Flow governance is disabled, deferred, needs review, and not implemented. It has no executable production scenarios in this backlog because branch classification, lifecycle, pull-request, tagging, multi-ref update, override, and raw receive-pack semantics have not been agreed. The protected-default-branch scenarios describe only baseline protected-ref behavior and must not be interpreted as Git Flow support.
