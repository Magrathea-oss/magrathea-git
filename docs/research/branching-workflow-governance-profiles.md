# Branching and development workflow profiles beyond Git Flow

**Research status:** recommendation for planning; not a requirement, feature, ADR, implementation claim, or profile contract  
**Access date:** 2026-07-13  
**Scope:** branching/ref governance that Magrathea Git could offer through immutable declarative profiles

## Executive conclusion

Magrathea should not turn every named Git workflow into a built-in profile. Most names combine a small amount of enforceable ref policy with substantial team culture, deployment practice, or hosting topology that a repository policy cannot truthfully guarantee.

Keep the existing `magrathea:classic`, `magrathea:protected-main-via-pr`, and `magrathea:git-flow` families. The smallest credible ordered expansion is:

1. **`magrathea:trunk-based`**, but only after the public DSL can distinguish one permanent trunk from short-lived integration branches, govern server-mediated integration, and define release tags. It must not be a cosmetic alias of `protected-main-via-pr` and must not claim to enforce feature flags, continuous integration, or daily human behavior.
2. **`magrathea:release-branch`**, after the DSL can govern release-branch creation, upstream-first fixes, cherry-pick provenance, release tags, and retirement. Use a vendor-neutral name rather than “Release Flow.”
3. **`magrathea:environment-promotion` only as a documented template initially**. Consider promotion to built-in status only after Magrathea has trusted deployment/environment facts and explicit promotion semantics.

GitHub Flow is mostly a documented usage pattern over `protected-main-via-pr` or the future trunk profile. OneFlow overlaps heavily with Git Flow. Forking is primarily repository topology and contribution authorization, not an intra-repository branch lifecycle. The Git project's maintainer workflow is credible but specialized and too complex for a general catalog. These should remain documented templates or examples.

## Evidence and interpretation boundaries

### Current Magrathea engine baseline

**Dated evidence snapshot:** repository commit `f519dbfec0ce3cc299a9ccbb561407eaa1f3ff37` (`f519dbf`), committed 2026-07-13 and inspected immediately before this research-only cleanup. Later implementation must not be inferred from this snapshot.

Repository evidence inspected at that snapshot:

- `repository-governance-domain/.../CompiledPolicy.java` supports ordered rules with `allow` or `deny` and an **exact branch**, optionally combined with an **exact path**.
- `StrictPolicyYamlValidator.java` admits only `effect`, `matcher.branch`, and optional `matcher.path` in the ordinary rule vocabulary. It also admits a bounded generic compiled bootstrap declaration: operation `initialize`, canonical exact full refs, and required atomicity.
- The three bundled `1.0.0` YAML files remain explicitly bounded exact-branch baselines:
  - `classic`: allow exact `main`, with generic atomic initialization of exact `refs/heads/main`;
  - `protected-main-via-pr`: deny exact `main`, with the same generic atomic initialization of exact `refs/heads/main`;
  - `git-flow`: allow exact `main` and `develop`, with no compiled bootstrap declaration in this snapshot.
- Classic and protected-main bootstrap are implemented-and-validated through the same family-neutral compiled path: expected-unborn exact refs are initialized to the real seed object with an expected-zero atomic JGit update, then the resulting complete snapshot and ordinary policy are verified before durable provenance and writable activation. This is bounded initialization evidence, not general workflow-transition or mutation-effect support.
- The ordinary rule compiler fails closed when no rule matches and gives deny precedence. These compiled rules and the bounded bootstrap operation are not, by themselves, complete workflow implementations.
- Broad ref classes or prefixes, general typed lifecycle transitions and effects, pull-request approvals/check gates, tags, and ordinary raw/server-mediated mutation enforcement remain absent at this snapshot. Git Flow bootstrap also remains absent.

Accordingly, “expressible now” below means a static decision over an exact `(branch, optional path)` fact, plus the bounded one-time generic initialization of declared exact refs described above. It does **not** mean end-to-end receive-pack, broad lifecycle, effect, or pull-request enforcement is complete.

### Evaluation vocabulary

- **Current exact engine:** exact branch/path plus allow/deny, and bounded generic `initialize` bootstrap over declared exact full refs with required atomicity.
- **Future predicates:** facts such as ref class/prefix, operation type, source and target topology, ancestry, pull-request state, approvals/checks, source repository, deployment state, branch age, and release support state.
- **Future transitions:** general typed create/start/integrate/promote/finish/abandon/retire operations with expected object IDs; the bounded current initialization operation does not provide these lifecycle transitions.
- **Future effects:** general bounded atomic ref updates, tag creation, source deletion, back-merge or verified cherry-pick, and audit/reconciliation facts. The validated exact-ref bootstrap update is not a general effects facility. Arbitrary scripts and deployments should not become YAML effects.

## Comparative summary

| Style | Permanent refs and normal flow | Release/hotfix model | Fit / complexity | Current exact engine | Future needs | Catalog recommendation |
|---|---|---|---|---|---|---|
| GitHub Flow | One default branch; separate short-lived branch per change; pull request; merge; delete branch | Current GitHub guide does not prescribe a separate release/hotfix branch; fixes use the same branch/PR path | Broad fit for frequent integration; low branching complexity | Can name/protect `main`, but cannot require the PR path or branch deletion | operation/invocation, PR gates, topology, topic classification, deletion | Documented template over `protected-main-via-pr` or future trunk profile |
| GitLab Flow with environment branches | Feature branches into `main`; historical variant promotes downstream through environment branches | Production hotfix enters by MR, then is propagated to the other environment lines; exact historical guidance is nuanced | Staged/manual promotion; medium-to-high complexity | Can name environment branches, but cannot enforce ordered promotion | allowed source/target pairs, ancestry, MR gates, trusted environment facts, promotion transitions | Documented template initially |
| Trunk-based development | One trunk; direct integration for very small teams or very short-lived PR branches; no long-lived development branches | Release from trunk/tag, or late release branch; fix on trunk first and cherry-pick outward | High-frequency integration; low branch count but high CI/engineering discipline | Can name trunk only; cannot constrain branch lifetime or integration cadence | branch classes, lifecycle duration/freshness if accepted, PR/direct modes, tags, release transitions | **First new built-in**, only with materially distinct enforceable semantics |
| Release branching / Release Flow | One development trunk plus temporary or supported release branches | Cut release branch; normal fixes land in trunk first, then verified cherry-pick to supported release; tags/deployment from release | Products with trains, staged rollout, or maintained versions; medium complexity | Can name one release branch only; no pattern, cut, support, or cherry-pick semantics | release class, cut point, support state, upstream-first/cherry-pick proof, tags, retirement | **Second new built-in**, vendor-neutral `release-branch` |
| OneFlow | One eternal mainline plus temporary feature/release/hotfix branches | Release and hotfix branches are tagged and merged to mainline; special handling when a release is active | Sequential releases needing Git-Flow-like ceremony with fewer permanent branches; medium-to-high | Only mainline can be named statically | classes, origins, finish topology, tags, active-release interaction, deletion | Documented template; too much overlap with Git Flow |
| Forking / integration-manager | Canonical repository plus contributor-owned forks and topic branches; maintainers integrate proposed work | Orthogonal: canonical repository chooses its own release model | Open source, untrusted contributors, limited canonical write access; medium operational complexity | Target branch can be protected; fork relation cannot be represented | repository lineage, source-repository trust, cross-repository PR authorization and object reachability | Platform contribution template/control, not a built-in branch profile |
| Git maintainer “graduation” workflow | `maint`, `master`, `next`, `seen`, topic branches; topics graduate upward; `seen` may be rebuilt | Tags from release lines; multiple maintenance lines can remain supported | Large distributed projects with expert maintainers; very high complexity | Exact permanent names can be listed only | ancestry/superset rules, graduation transitions, throw-away integration rewinds, maintenance lineage, tags | Specialized documented template only |

## Detailed evaluations

### 1. GitHub Flow

**Primary description.** GitHub's current guide calls GitHub Flow a lightweight branch-based workflow: create a branch, commit and push, open a pull request, address review, merge after approval, then delete the branch. The guide says repositories *may* require approvals and checks through protection settings; it does not make one exact approval count or check set universal.

**Lifecycle and review.** The default branch is the persistent integration line. Each unrelated change gets a separate branch. A pull request is the collaboration and review object; draft pull requests support early feedback. The merged topic branch is deleted.

**Release and hotfix.** The current guide does not define release branches or a special hotfix path. A fix naturally follows the same branch/PR lifecycle. Older accounts sometimes attach pre-merge production deployment to “GitHub Flow”; that is **not stated by the current guide inspected here**, so encoding it as profile semantics would be uncertain and version-sensitive.

**Suitability and complexity.** Good for teams that integrate frequently and do not need multiple durable release lines. Branching complexity is low. Operational quality still depends on CI, review discipline, and deployment practice.

**Magrathea fit.** An exact deny on `main` resembles the raw-push half of `protected-main-via-pr`, but the current engine cannot express “deny raw receive-pack, allow a current server-mediated PR merge,” approvals, checks, merge topology, short-lived topic branches, or deletion. Future predicates/transitions can express those mechanics. A clock-based maximum branch age would be policy-sensitive and should not be presented as the essence of GitHub Flow.

**Overlap.** Very high overlap with `protected-main-via-pr`; without additional topic-branch lifecycle semantics it would be an alias. `classic` can document a permissive variant, but does not represent required PR integration.

**Branding.** “GitHub” is a third-party brand. Nominative discussion with a source link is low risk, but a first-party Magrathea profile named `github-flow` could imply sponsorship or compatibility. Do not use GitHub logos or trade dress. Prefer a neutral documented mapping such as “short-lived branches via pull request.”

**Disposition:** documented template, not a separate built-in.

### 2. GitLab Flow and environment branches

**Source-version warning.** GitLab's current GitLab Flow material has evolved into a broader DevSecOps workflow centered on issues, merge requests, pipelines, review environments, security, delivery, and monitoring. The detailed **production/environment branch** model is documented in GitLab's versioned v16.0 source, while the current topic URL now redirects/moves. Treat environment-branch semantics as a historical, still-useful variant rather than a guaranteed current universal definition of “GitLab Flow.”

**Lifecycle and review.** The historical model combines feature branches and merge requests with `main`. Optional environment lines represent deployed stages. In the three-stage example, code moves downstream through `staging`, `pre-prod`, and `production` by merge request, so each promoted commit has passed earlier environments.

**Release and hotfix.** In the environment variant, a hotfix can be developed on a feature branch and merged to `production`, then propagated to the other lines so it is not lost. The same source separately describes versioned release branches and an upstream-first policy: fix `main` first, then cherry-pick to the release branch. These are alternatives/configurations, not one mandatory graph.

**Suitability and complexity.** Environment branches fit organizations whose Git refs deliberately record staged deployment state, particularly with manual promotion or audit needs. Complexity rises with every environment, concurrent promotion, rollback, and out-of-band deployment. A branch can become stale or falsely claim what is deployed unless deployment reconciliation is authoritative.

**Magrathea fit.** Exact allow/deny rules can name a fixed set of environment branches but cannot require `staging -> pre-prod -> production`, prove ancestry, bind an MR to exact tips, or prove that an environment actually runs a commit. Future ref transitions can govern ordered promotion. Deployment itself must remain an external trusted fact/check and orchestrated integration, not an arbitrary policy effect. Rollback semantics need explicit design; “commits only flow downstream” does not by itself define operational rollback.

**Overlap.** The feature-to-`main` portion overlaps `protected-main-via-pr`; a permissive branch set overlaps `classic`. Ordered environment promotion is materially distinct from both.

**Branding.** GitLab publishes trademark guidelines and “GitLab” is a third-party brand. Use a vendor-neutral family such as `environment-promotion`; cite GitLab Flow only as inspiration. Avoid GitLab logos and claims of GitLab compatibility.

**Disposition:** documented template now; possible later built-in after deployment facts and rollback semantics exist.

### 3. Trunk-based development

**Primary description.** The Trunk Based Development reference defines collaboration on one trunk while resisting other long-lived development branches. It permits direct trunk commits for very small teams or pull requests from short-lived branches, and says team members integrate at least daily. It treats feature flags and branch-by-abstraction as companion techniques for incomplete or large changes.

**Lifecycle and review.** One permanent trunk is authoritative. Short-lived topic branches may exist for pre-integration build and review; they are not parallel development lines. Review can occur through a PR, pairing, or another team practice, so “PR required” is a profile choice rather than a universal definition.

**Release and hotfix.** High-throughput teams may release from trunk and fix forward. Other teams cut a release branch just in time. The release-branch guidance says fixes should normally be made and tested on trunk, then cherry-picked to the release branch; release branches are later tagged and deleted rather than merged back.

**Suitability and complexity.** Strong fit for teams with fast, reliable CI and a codebase capable of incremental integration. Ref topology is simple, but engineering discipline is demanding. It is a poor fit if policy is expected to substitute for test quality, feature isolation, or release readiness.

**Magrathea fit.** The current engine can name trunk but cannot identify arbitrary topic refs, prevent persistent parallel development lines, require frequent integration, or govern release tags. A credible future built-in should encode only observable repository semantics: one permanent trunk, bounded classes of ephemeral integration refs, declared PR/direct integration policy, no `develop` line, and release-from-trunk/tag behavior. Branch age may require application lifecycle records and a supplied evaluation instant; it should be a warning/quarantine/remediation rule, not an unsafe deletion effect. Feature flags and daily behavior are documentation, not Git policy.

**Overlap.** If defined merely as “protect `main` and use PRs,” it duplicates `protected-main-via-pr`. It becomes distinct only when it rejects long-lived development/release topology and defines trunk-centered release semantics. It is intentionally unlike Git Flow's permanent `develop` and planned feature/release/hotfix graph.

**Branding.** “Trunk-based development” is used descriptively across the industry; naming risk appears low, but this is **not a legal clearance conclusion**. Attribute the detailed interpretation to the cited practitioner reference and avoid copying its visual assets.

**Disposition:** first new built-in after suitable public primitives exist.

### 4. Release branching and Microsoft's “Release Flow” account

**Primary description.** Microsoft's 2018 Azure DevOps team account describes a trunk-based model with one development `master`, a release branch cut at each sprint, and production fixes merged to trunk first and then cherry-picked into the current production release branch. The article calls this “Release Flow.” It is a primary account of that team's practice at that time, not a timeless standard; current team details are **uncertain**.

The independent trunk-based release guidance describes a closely related generic pattern: cut only when needed and late, keep ordinary development on trunk, fix trunk first, cherry-pick outward, release/tag from the support branch, and retire it when no longer deployed.

**Lifecycle and review.** Ordinary changes use PR/review into trunk. A release line is created from an exact chosen trunk commit and becomes the stabilization/deployment line. Multiple supported release branches are possible in the generic form; the Microsoft account focused on the currently deployed sprint branch.

**Release and hotfix.** Release tags and deployment derive from the selected release line. Production fixes should normally be reviewed on trunk first, then applied to the supported release by a traceable cherry-pick. An exception may be needed where the fix no longer applies to trunk; that exception needs explicit review and reconciliation rather than an implicit bypass.

**Suitability and complexity.** Good for release trains, staged/ring deployments, on-premises products, and supported versions where trunk cannot be deployed immediately. More complex than release-from-trunk, but substantially simpler than Git Flow because there is no permanent `develop` and no mandatory feature/release/hotfix family.

**Magrathea fit.** Current exact rules cannot match `release/*`, establish the cut point, represent which lines are supported, prove patch equivalence/cherry-pick provenance, constrain direct release fixes, create immutable tags, or retire branches. Future support needs restricted ref-class matchers; typed cut, patch, tag, and retire transitions; source/target ancestry; exact old IDs; PR/check gates; and auditable exception handling. Deployment should be a trusted external gate/fact, not YAML code.

**Overlap.** Ordinary trunk integration overlaps `protected-main-via-pr`. Permissive support branches overlap `classic` only superficially. The cut/support/upstream-first lifecycle is materially distinct from both and from Git Flow's `develop` plus back-merges.

**Branding.** “Release Flow” is used in a Microsoft publication and its trademark status was not established in this research. Avoid a branded family ID and avoid implying Microsoft endorsement. `magrathea:release-branch` is descriptive and clearer.

**Disposition:** second new built-in after lifecycle/cherry-pick/tag primitives exist.

### 5. OneFlow

**Primary description.** Adam Ruka's 2017 OneFlow article presents it as a simpler alternative to Git Flow. Its principal form keeps one eternal branch, uses temporary feature/release/hotfix branches, tags releases, merges completed release/hotfix work into the eternal line, and deletes support branches. A hotfix is integrated into an active release branch when necessary so the next release retains the fix. The article also presents a two-permanent-branch variation.

**Lifecycle and review.** Feature integration may use rebase/fast-forward, no-fast-forward merge, or rebase plus merge; the article treats that choice as orthogonal. It does not inherently mandate modern hosted pull-request approvals or checks, so Magrathea would need to make those explicit profile choices.

**Release and hotfix.** Release branches start from a chosen mainline commit, are prepared and tagged, merged into mainline, then deleted. Hotfix branches start from the latest release tag and finish similarly, with active-release interaction.

**Suitability and complexity.** Suitable where each release builds on the previous one and Git-Flow-like release ceremony is wanted with fewer permanent branches. The author says it is a poor fit for incompatible simultaneous versions and likely too heavy for highly automated continuous delivery. Those are the author's claims, not independently validated guarantees.

**Magrathea fit.** Almost none of the lifecycle is expressible with exact branch rules. Future classes, origin/topology predicates, typed finish operations, tags, merge strategy, active-release state, and atomic deletion are required.

**Overlap.** High overlap with `git-flow`; its key product distinction is one permanent mainline rather than permanent production plus development lines. A built-in would add substantial catalog and support burden for a relatively narrow alternative. The two-branch variation approaches Git Flow even more closely.

**Branding.** “OneFlow” was selected as a coined name by the article's author/readers. Trademark status is **uncertain**. If documented, attribute the model and use a descriptive template title rather than a first-party family named `oneflow` unless legal review clears it.

**Disposition:** documented advanced template, not a built-in.

### 6. Forking / integration-manager workflow

**Primary description.** Pro Git describes an integration-manager workflow in which each contributor has write access to their own public repository, pushes work there, and asks the canonical project's maintainer to integrate it. Hub platforms commonly implement this with forks and pull/merge requests.

**Lifecycle and review.** Topic branches live in contributor forks; maintainers control the canonical target. Review and acceptance occur at the cross-repository contribution boundary. The canonical repository can independently use trunk-based, protected-main, release-branch, or another internal policy.

**Release and hotfix.** Forking does not define either. Releases belong to the canonical repository's selected profile.

**Suitability and complexity.** Strong fit for public/open-source projects, untrusted or occasional contributors, and organizations that do not grant canonical push rights. Complexity lies in fork lineage, visibility, object reachability, CI secret isolation, contributor identity, and stale/upstream synchronization—not branch naming.

**Magrathea fit.** Exact policy can protect the canonical target branch but cannot identify a trusted fork or authorize a cross-repository source. Future support belongs primarily in repository/catalog, IAM, code-review, and Git object-transfer capabilities: stable fork lineage, source repository identity, current visibility/read rights, safe CI context, exact source/target IDs, and server-mediated integration. A profile may reference those facts, but it cannot create trustworthy fork relationships itself.

**Overlap.** The canonical target can use `protected-main-via-pr`; `classic` can support maintainer-managed direct integration. Forking is an orthogonal contribution topology, not a replacement for either.

**Branding.** “Forking workflow” and “integration-manager workflow” are descriptive. Git/GitHub/GitLab names in examples remain third-party marks. Attribution to Pro Git is appropriate.

**Disposition:** documented contribution template plus platform controls, not a built-in branch profile.

### 7. Git project's maintainer/graduation workflow

**Primary description.** The `gitworkflows` manual documents Git's own maintainer model: `maint` tracks the next maintenance release, `master` the next feature release, `next` topics being tested for stability, and `seen` throw-away integration. Topics “graduate” upward; stable lines must retain appropriate supersets, and integration branches can be rewound and rebuilt at release boundaries. Release tags come from the relevant stable line, and older maintenance branches may remain.

**Lifecycle and review.** Contributors work in topic branches or send patch series. Maintainers merge topics into increasingly stable integration lines. This is a curated multi-tier integration process rather than a normal feature-branch PR flow.

**Release and hotfix.** Feature releases are tagged from the feature-release line; maintenance releases from `maint`; older maintenance lines can be retained. Fix propagation follows explicit merge-upwards rules.

**Suitability and complexity.** Credible for very large distributed projects with subsystem maintainers and expert release engineering. It is unnecessarily complex for most hosted business repositories.

**Magrathea fit.** Current rules can list exact permanent names but cannot express graduation, supersets, merge-upward topology, topic provenance, throw-away integration rewinds, signed tags, or parallel maintenance lineage. Future support would be possible only with sophisticated transitions and effects, including a carefully bounded “rebuild integration branch” operation. That capability has high safety and explanation cost.

**Overlap.** It shares protected stable refs with `protected-main-via-pr` and multiple permanent lines with Git Flow, but its stability graduation and throw-away integration semantics are materially different.

**Branding.** This is the Git project's own documented workflow. Use it as an attributed case study, not a Magrathea profile named after Git or presented as official Git compatibility.

**Disposition:** specialized documented template/case study only.

## Ordered catalog recommendation

### Keep the current three families

1. `magrathea:git-flow`
2. `magrathea:protected-main-via-pr`
3. `magrathea:classic`

This report does not recommend changing their existing accepted order. It also does not treat their present exact-rule YAML as complete semantics.

### Add no new family to the current exact-rule schema

Every candidate that is genuinely distinct requires semantics the exact branch/path engine does not have. Adding names now would create placeholders or misleading aliases:

- “GitHub Flow” would collapse to protected `main`.
- “Trunk based” would collapse to protected or allowed `main`.
- “Release branch” could list only pre-known exact names and could not govern a release lifecycle.
- “Environment flow” could list environments but could not prove promotion or deployment.

### Expansion sequence after public DSL evolution

1. **`magrathea:trunk-based`**
   - one declared permanent trunk;
   - no permanent development branch;
   - restricted ephemeral integration-ref class;
   - explicit PR-required or direct-integration policy chosen by the immutable profile version, not runtime ambiguity;
   - release tags from validated trunk commits;
   - documentation, not enforcement claims, for feature flags, CI quality, and daily integration.

2. **`magrathea:release-branch`**
   - extends trunk-centered development with restricted release/support refs;
   - typed cut from exact trunk commit;
   - upstream-first correction rule with verified outward cherry-pick and reviewed exception;
   - release tag and support/retirement state;
   - no permanent `develop` and no mandatory Git Flow back-merge ceremony.

3. **Reassess `magrathea:environment-promotion` later**
   - require trusted observed deployment facts and explicit rollback/reconciliation design first;
   - keep environment names configurable in a profile without arbitrary expressions;
   - allow only declared adjacent promotions using current exact IDs and gates;
   - never equate a moved branch with a successful deployment unless an authoritative integration proves it.

Everything else belongs in a versioned template library showing how to compose neutral public primitives. Templates must state which parts are enforced and which are human/CI/deployment guidance.

## Required public-engine capabilities before expansion

Ordered roughly by reuse and safety:

1. Restricted full-ref exact/prefix/segment matchers with ambiguity rejection.
2. Mutation kind and invocation predicates: create, fast-forward, force, delete, raw push, and server-mediated command.
3. Whole-command-set evaluation and expected-old-object-ID checks.
4. Source/target ancestry and merge/cherry-pick topology predicates with bounded graph walks.
5. Pull-request facts bound to exact source/target tips, approvals, checks, and allowed merge strategies.
6. Typed branch transitions and bounded atomic effects: create/update/delete refs and immutable annotated tags.
7. Release support state and auditable transition provenance.
8. Cross-repository source/fork facts only after stable repository lineage and authorization exist.
9. Trusted environment/deployment facts only through a separate integration boundary.

Do not add arbitrary expressions, shell hooks, network calls, deployment scripts, or profile-defined database queries. Do not infer workflow compliance merely from branch names.

## Branding and attribution guidance

This is product-naming risk analysis, **not legal advice**.

- Use vendor-neutral built-in IDs and display names.
- Describe GitHub Flow, GitLab Flow, Microsoft's Release Flow account, OneFlow, and Git's maintainer workflow nominatively with direct citations and access dates.
- Do not use third-party logos, mascots, visual trade dress, certification language, or “official/compatible with” claims without permission and substantiation.
- Include an “inspired by / differs from” note for templates, because Magrathea's enforceable subset will not equal the full social or deployment workflow.
- OneFlow and Release Flow naming/trademark status remain **uncertain**; obtain legal review before branded catalog use.
- GitHub and GitLab publish brand/trademark guidance; follow the current guidance if their names appear in UI or marketing.

## Sources

All URLs were accessed or link-checked on **2026-07-13** unless noted.

1. GitHub Docs, **“GitHub flow”** (current vendor documentation): https://docs.github.com/en/get-started/using-github/github-flow
2. GitLab Docs, **“GitLab Flow”** current topic URL (current URL returned an automated-access `403` during the basic check; browser-facing location retained): https://docs.gitlab.com/topics/gitlab_flow/
3. GitLab repository, **historical v16.0 GitLab Flow source** including production/environment/release branches (primary, version-pinned): https://gitlab.com/gitlab-org/gitlab/-/blob/v16.0.0-ee/doc/topics/gitlab_flow.md
4. GitLab Blog, **“Combine GitLab Flow and GitLab Duo for a workflow powerhouse”**, updated 2024-06-18 (current vendor account showing the broader meaning): https://about.gitlab.com/blog/gitlab-flow-duo/
5. Trunk Based Development, **“Introduction”** (practitioner reference): https://trunkbaseddevelopment.com/
6. Trunk Based Development, **“Branch for release”** (practitioner reference): https://trunkbaseddevelopment.com/branch-for-release/
7. Microsoft Azure DevOps Blog, Edward Thomson, **“Release Flow: How We Do Branching on the VSTS Team”**, 2018-04-19 (primary historical team account): https://devblogs.microsoft.com/devops/release-flow-how-we-do-branching-on-the-vsts-team/
8. Adam Ruka, **“OneFlow – a Git branching model and workflow”**, 2017-04-30 (originating detailed account): https://www.endoflineblog.com/oneflow-a-git-branching-model-and-workflow
9. Pro Git, **“Distributed Workflows”** (Git project's public book; integration-manager/fork model): https://git-scm.com/book/en/v2/Distributed-Git-Distributed-Workflows
10. Git documentation, **`gitworkflows`** (primary documentation of the Git project's maintainer workflow): https://git-scm.com/docs/gitworkflows
11. Vincent Driessen, **“A successful Git branching model”**, including the 2020 reflection that Git Flow is not recommended for continuous-delivery web software (originating Git Flow account): https://nvie.com/posts/a-successful-git-branching-model/
12. GitHub Brand, **logo/brand foundation**: https://brand.github.com/foundations/logo
13. GitLab, **Trademark Guidelines**: https://handbook.gitlab.com/handbook/marketing/brand-and-product-marketing/brand/brand-activation/trademark-guidelines/

## Basic document and link-check result

- All repository-relative paths named in this report were inspected before writing.
- On 2026-07-13, automated HTTP checks returned `200` for sources 1, 3–13, including redirects to current canonical locations where applicable.
- Source 2 returned `403` to the automated client; GitLab's archived moved page and the version-pinned repository source were reachable. This is reported rather than treated as a successful current-page content check.
- Claims tied to older vendor/practitioner accounts are labeled historical or uncertain where current practice was not established.
