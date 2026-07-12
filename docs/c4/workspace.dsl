workspace "Magrathea Git" "Phase 2 LATE architecture model: implementation-informed for the REQ-NS-001 Namespace Catalog slice; the implemented-and-validated REQ-GOV-001 exact governance selection during repository creation, REQ-GOV-002/003 bundled initial governance catalog, REQ-GOV-004 immutable local Git publication, REQ-GOV-018 deterministic projection rebuild, REQ-GOV-025 unsafe-YAML rejection, and bounded exact-rule REQ-GOV-026 compiler/evaluator slices; and an independently built browser frontend scaffold. Overall Gherkin evidence is 8 of 61 scenarios implemented-and-validated, with 53 absent. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-021, and every web Gherkin behavior remain absent." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software, works with repositories and nested groups, and collaborates through pull requests."
    administrator = person "Administrator" "Operates the self-hosted server and administers principals, SSH keys, memberships, groups, and repositories."
    gitClient = softwareSystem "Git Client" "External Git command-line client or compatible developer tool that speaks the Git smart protocol over SSH." "External"

    magrathea = softwareSystem "Magrathea Git" "PARTIAL: REQ-NS-001 has an implementation-informed Namespace Catalog slice. Repository Governance has implemented-and-validated REQ-GOV-001 exact installed-profile selection during repository creation, REQ-GOV-002/003 immutable bundled initial catalog behavior, REQ-GOV-004 immutable profile publication, REQ-GOV-018 deterministic disposable projection rebuild from durable authority after restart, the REQ-GOV-025 rejection slice, and the bounded exact-rule REQ-GOV-026 public YAML-to-domain compiler/evaluator slice. REQ-GOV-001 resolves exact family/version/semantic hash, transactionally stores immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING with the canonical catalog row in real SQLite, then creates authoritative private Governance Git binding revision one. This cross-store saga is deliberately non-atomic and every partial failure remains non-writable. Overall Gherkin evidence is 8/61 implemented-and-validated and 53 absent. A separately built React/TypeScript frontend has an implemented-and-validated original application shell and Policy-route component scaffold, but no browser adapter, backend API, authentication, end-to-end path, or Maven serving integration. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-021, every web Gherkin behavior, Git-over-SSH, pull requests, REQ-GOV-027 resource bounds, broader Git Flow or protected-main lifecycle/enforcement, broad matcher languages, and all other capabilities remain planned or absent." "Partial" {
      identityAccess = container "Identity and Access" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns principals, SSH public keys, memberships, grants, roles, and current authorization decisions. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. The fixed SSH username 'git' is transport routing data; the accepted public key identifies the principal." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      namespaceCatalog = container "Namespace Catalog" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001 AND REQ-GOV-001: creates arbitrary-depth group hierarchy rows, creates repository catalog entries with stable generated identities and canonical paths, and lists repositories directly in a group. REQ-GOV-001 reuses NamespaceCatalogService's canonical-path creation path while resolving an exact installed governance family/version/semantic hash, atomically storing the catalog row plus immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING in real SQLite, and then creating private Governance Git binding revision one. The stores deliberately do not share a transaction; any failure after SQLite commit leaves an observable non-writable pending repository. Exact governance query joins SQLite lifetime/write-state metadata with authoritative binding version/hash/revision. Broader catalog lifecycle, visibility, route resolution, Git storage integration, and governance bootstrap completion remain absent." "Java 21; Reactor; Xerial SQLite JDBC" "Partial,Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "IMPLEMENTED FOR REQ-NS-001 AND REUSED BY REQ-GOV-001: implements hierarchy/repository commands and group repository queries, creates stable repository identities and canonical paths, and provides the governed pending creation/query path without duplicating canonical-path policy." "Java 21; Reactor Mono/Flux" "Implemented Slice"
        governedRepositoryCreation = component "Governed Repository Creation Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-001: authorizes creation through a port, resolves the exact installed family/version/semantic hash, delegates canonical catalog creation, persists immutable lifetime family with GOVERNANCE_BOOTSTRAP_PENDING before requesting authoritative binding revision one, and never marks the repository writable. The SQLite/Governance Git saga is intentionally non-atomic; partial failure remains pending and non-writable." "Java 21; Reactor Mono" "Implemented Slice"
        repositoryGovernanceQuery = component "Repository Governance Query" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-001: joins canonical-path SQLite metadata with authoritative private Governance Git binding and exposes immutable lifetime family, exact version, semantic hash, binding revision, pending write state, and writable=false while rejecting family conflict." "Java 21; Reactor Mono" "Implemented Slice"
        governanceAuthorityPorts = component "Installed Profile and Binding Authority Ports" "IMPLEMENTED PORTS FOR REQ-GOV-001: resolve an exact installed profile and create/resolve an exact immutable repository binding without exposing Governance Git mechanics. Production authorization and inbound adapters remain absent." "Java interfaces; Reactor Mono" "Implemented Slice"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: defines hierarchy/repository writes plus atomic same-SQLite creation of the catalog row and governed pending metadata." "Java interface; Reactor Mono" "Implemented Slice"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: defines repository listing and canonical-path lookup of governed lifetime/write-state metadata." "Java interface; Reactor Flux/Mono" "Implemented Slice"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: implements command/query ports against one real SQLite database. Governed creation commits catalog and governance metadata in one local transaction; a CHECK constraint permits only GOVERNANCE_BOOTSTRAP_PENDING and a trigger protects lifetime-family immutability. Every blocking JDBC unit runs on a dedicated namespace-catalog bounded-elastic Scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler" "Implemented Slice"
      }

      gitRepository = container "Git Repository Service" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns hosted bare-repository provisioning and Git ref/object operations, including upload-pack, receive-pack, queries, diffs, and conditional merge operations. Blocking filesystem, pack, and JGit work is isolated behind bounded execution resources rather than run on reactive event loops. It supplies exact ref/object facts and applies only Repository Governance decisions for Magrathea-mediated mutations; it does not own policy semantics." "Java 21; JGit planned (compatibility/version to verify)" "Planned,Bounded Context"

      repositoryGovernance = container "Repository Governance" "PARTIAL: REQ-GOV-001 exact installed-profile resolution and initial private Governance Git binding, REQ-GOV-002/003 bundled initial catalog, REQ-GOV-004 explicit-version immutable publication, REQ-GOV-018 rebuild-after-restart, REQ-GOV-025 strict rejection, and the bounded REQ-GOV-026 exact-rule compiler/evaluator are implemented-and-validated. The immutable initial catalog loads three real English YAML 1.0.0 classpath resources in fixed order (magrathea:git-flow, magrathea:protected-main-via-pr, magrathea:classic), with every entry initially unselected. Every artifact traverses the same public strict validation, normalization, CompiledPolicy, and SemanticPolicyHash path and therefore shares fixed schema/compiler identities. The public strict YAML engine accepts exact branch matcher scalar shorthand or branch/path mappings and compiles both through that domain engine. Publication and rebuild persist and reconstruct canonical compiled fields against one private local bare Governance Git authority before deterministic disposable projections are installed. ProfileSelection remains partial pure-domain support. The bundled artifacts are exact-branch/path baseline profiles, not broader Git Flow or protected-main lifecycle/enforcement. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-027 resource bounds, broad matcher languages, and Git mutation integration remain absent." "Java 21; Reactor; SnakeYAML Engine 3.0.1; JGit 7.3.0.202506031305-r; local disposable filesystem projections" "Partial,Bounded Context,Accepted Direction" {
        initialProfileCatalog = component "Initial Profile Catalog" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003: ViewInitialProfileCatalogUseCase returns an immutable catalog in the fixed order magrathea:git-flow 1.0.0, magrathea:protected-main-via-pr 1.0.0, and magrathea:classic 1.0.0. Every entry is selected=false and exposes identity and semantic hash from its compiled snapshot. This does not bind a profile to a repository." "Java 21 records; Reactor Flux/Mono" "Implemented Slice"
        bundledPolicyProfileLoader = component "Classpath Bundled Policy Profile Loader" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003: loads three real bundled English YAML 1.0.0 resources sequentially in catalog order on a dedicated governance-bundled-policy bounded-elastic scheduler. Each artifact must pass the existing public PolicyYamlValidator/StrictPolicyYamlValidator normalization and CompiledPolicy/SemanticPolicyHash path, match its descriptor identity, and share the fixed schema/compiler identities. These are exact-branch/path baseline profiles only, not broader Git Flow or protected-main lifecycle/enforcement." "Java 21; Reactor bounded-elastic Scheduler; classpath YAML resources" "Implemented Slice"
        profileSelection = component "Profile Selection" "IMPLEMENTED AND JAVASPEC-VALIDATED PURE-DOMAIN VALUE ONLY: immutable Java 21 record preserving the exact profile family, version, and semantic hash supplied at repository creation. This does not implement repository creation or accepted publication." "Java 21 record" "Partial Pure Domain Support"
        semanticPolicyHash = component "Semantic Policy Hash" "IMPLEMENTED AND VALIDATED FOR REQ-GOV-026: computes SHA-256 deterministically from lexical-key-ordered normalized fields with length-delimited UTF-8 framing. CompiledPolicy supplies canonical exact rules plus fixed schema and compiler identities, so supported shorthand/order/duplicate differences do not alter the semantic snapshot hash. The primitive itself remains JDK-only and does not parse YAML." "Java 21; JDK SHA-256, UTF-8, big-endian framing" "Implemented Slice"
        publicPolicyAuthoringService = component "Public Policy Authoring Service" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR THE REQ-GOV-025 REJECTION PATH ONLY: validates a candidate before sequencing profile publication and binding. A rejected candidate returns the validator's stable sanitized diagnostic and makes zero calls to both side-effect ports. It is separate from the REQ-GOV-004 explicit-version publication use case." "Java 21; Reactor Mono" "Implemented Slice"
        publishProfileVersionUseCase = component "Publish Profile Version Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-004 AND REQ-GOV-026: validates the strict candidate, requires YAML identity to match the command's explicit family and new version, uses the domain-compiled snapshot semantic hash, persists canonical compiled fields, and delegates one immutable CAS-backed publication." "Java 21; Reactor Mono" "Implemented Slice"
        strictPolicyYamlValidator = component "Strict Policy YAML Validator" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003, REQ-GOV-004, REQ-GOV-025, AND REQ-GOV-026: the public SnakeYAML Engine 3.0.1 entry point uses strict settings and a closed vocabulary, accepts exact branch matcher scalar shorthand or branch/path mapping, and compiles both forms through the same domain CompiledPolicy engine. Unsafe and malformed candidates receive stable sanitized diagnostics. Blocking parsing runs on a dedicated governance-yaml bounded-elastic scheduler. No broad matcher language, full Git Flow profile, or REQ-GOV-027 resource-bound behavior is claimed." "SnakeYAML Engine 3.0.1; dedicated Reactor bounded-elastic Scheduler" "Implemented Slice"
        profileVersionPublicationPort = component "Rejection-Safety Publication Port" "IMPLEMENTED INTERFACE FOR REQ-GOV-025: publication is sequenced only after validation and receives zero calls on the validated rejection path. This boundary is distinct from the implemented REQ-GOV-004 immutable persistence ports." "Java interface; Reactor Mono" "Implemented Slice"
        activeProfileBindingPort = component "Rejection-Safety Binding Port" "IMPLEMENTED INTERFACE FOR REQ-GOV-025: binding follows successful validation/publication and receives zero calls on the validated rejection path. This boundary is distinct from the implemented initial-binding persistence ports." "Java interface; Reactor Mono" "Implemented Slice"
        rebuildGovernanceProjectionsUseCase = component "Rebuild Governance Projections Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-018 AND REQ-GOV-026: loads the complete authoritative profile and binding revision set after restart, orders it deterministically, verifies supported governance-authority-v1 and normalized-policy-v1 markers, reconstructs CompiledPolicy from canonical persisted fields and recomputes its semantic hash, requires unique profile identities, contiguous binding revisions, and exact profile/hash bindings, and only then requests complete disposable projection replacement." "Java 21; Reactor Mono" "Implemented Slice"
        governanceProjectionRebuildPorts = component "Governance Projection Rebuild Ports" "IMPLEMENTED FOR REQ-GOV-018: LoadGovernanceAuthorityForProjectionRebuildPort separates complete private-authority enumeration from orchestration; ReplaceDisposableGovernanceProjectionsPort and ResolveDisposableGovernanceProjectionPort separate atomic replacement and acceptance-visible projected reads from filesystem mechanics." "Java interfaces; Reactor Mono" "Implemented Slice"
        policyCompilerEvaluator = component "Bounded Exact Policy Compiler and Evaluator" "IMPLEMENTED AND VALIDATED FOR REQ-GOV-026: CompiledPolicy canonicalizes unordered exact branch/optional-path allow/deny rules, eliminates exact duplicates, embeds fixed schema/compiler identities in its SemanticPolicyHash input, applies deny precedence, and returns fail-closed no-match decisions with stable diagnostics and effect plans. This deliberately bounded compiler/evaluator slice is not a broad matcher language, full Git Flow or protected-main lifecycle/enforcement implementation, REQ-GOV-027 resource-bound implementation, catalog loader, or integration with Git mutation paths." "Pure Java 21 domain component" "Implemented Slice"
        workflowProfileRepositoryPort = component "Immutable Profile Version Ports" "IMPLEMENTED FOR REQ-GOV-004: PublishImmutableProfileVersionPort and ResolvePublishedProfileVersionPort expose explicit immutable family/version/source/hash persistence without leaking Git refs, trees, commits, or object IDs." "Java interfaces; Reactor Mono" "Implemented Slice"
        workflowBindingRepositoryPort = component "Initial Binding Revision Ports" "IMPLEMENTED FOR REQ-GOV-004: CreateInitialRepositoryProfileBindingPort and ResolveCurrentRepositoryProfileBindingPort persist and resolve binding revision one, pin exact family/version/hash, and reject rebinding." "Java interfaces; Reactor Mono" "Implemented Slice"
        localGitGovernanceStoreAdapter = component "Local Bare Governance Git Store" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-004, REQ-GOV-018, AND REQ-GOV-026 PERSISTENCE: a real JGit adapter creates/opens one private local bare repository, stores immutable profile source/manifests with canonical compiled exact-rule fields and compatibility metadata plus exact hash and binding revision manifests, preserves commit history, rejects overwrite/rebinding, and updates refs with expected-old-object compare-and-set. For rebuild it deterministically enumerates authoritative profile and binding manifests and rejects path/record identity inconsistencies. All JGit/filesystem calls run on a dedicated governance-git bounded-elastic scheduler. Backup/restore, integrity tooling, multi-process locking/fencing, and later binding revisions remain absent." "JGit 7.3.0.202506031305-r; filesystem; dedicated Reactor bounded-elastic Scheduler" "Implemented Slice"
        policyProjections = component "Local Filesystem Governance Projection Store" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-018: writes deterministically ordered disposable profile snapshots, binding revision/current views, and a reproducible manifest to a staging generation, then replaces the complete projection directory with move-and-rollback handling. Reads and replacement run on a dedicated governance-projection bounded-elastic scheduler. The projections can be deleted and rebuilt from private Governance Git authority; they are not authority, and bounded policy evaluation does not yet consume them." "Local filesystem; dedicated Reactor bounded-elastic Scheduler" "Implemented Slice"
      }

      sshTransport = container "SSH Transport" "PLANNED EXTRACTABLE RUNTIME UNIT: embedded restricted SSH endpoint. Accepts public-key authentication for the fixed username 'git', permits only upload-pack and receive-pack exec requests, and delegates identity, canonical path resolution, authorization, and Git execution. Embedded SSH library and port topology remain to be selected." "Java 21 embedded SSH endpoint; library TBD" "Planned,Bounded Context"

      codeReview = container "Code Review" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns pull request identity and lifecycle, discussion/review state, observed source and target tips, mergeability, policy orchestration, and merge audit. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. Git remains authoritative for branches and commits." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      browserFrontend = container "Browser Frontend" "SCAFFOLD / COMPONENT-LEVEL IMPLEMENTED AND VALIDATED: an independently built original GitHub-familiar application shell and repository Policy route. The scaffold deliberately makes no default profile selection, preserves immutable profile identity view contracts, invalidates previews when relevant revisions change, renders honest loading/unavailable/empty states, and depends on injectable browser ports. Frozen pnpm install, formatting, lint, 19 tests, and production build pass. It contains no hardcoded production data or copied GitHub assets. No browser adapter, backend API integration, authentication, end-to-end validation, or Maven serving integration exists; REQ-GOV-021 and every web Gherkin behavior remain not implemented." "React 19.2.7; TypeScript 6.0.2; Vite 8.1.4; independently built static assets" "Partial,Scaffold Slice" {
        frontendShell = component "Application Shell and Routes" "IMPLEMENTED AND COMPONENT-TESTED SCAFFOLD: original GitHub-familiar navigation and route boundaries preserve group and repository context and expose the Policy route without claiming connected data or implemented web behavior." "React 19.2.7; React Router 7.18.1; TypeScript 6.0.2" "Scaffold Slice"
        repositoryPolicyUi = component "Repository Policy UI" "IMPLEMENTED AND COMPONENT-TESTED SCAFFOLD: renders the profile catalog, exact identity summary, preview panel, and honest loading, unavailable, and empty states. It does not implement REQ-GOV-021 or any other web Gherkin behavior." "React 19.2.7; accessible TypeScript components" "Scaffold Slice"
        repositoryPolicyState = component "Repository Policy State and Contracts" "IMPLEMENTED AND UNIT-TESTED FRONTEND CORE: immutable view contracts preserve exact family/version/semantic-hash identity, selection starts unselected, exact catalog matching is required, local preview requests bind nothing, and revision changes mark preview state stale." "TypeScript 6.0.2 immutable contracts and pure functions" "Scaffold Slice"
        repositoryPolicyPorts = component "Repository Policy Browser Ports" "IMPLEMENTED INTERFACES ONLY: injectable catalog, preview, command, and history boundaries permit browser adapters without embedding production data. No browser adapter, HTTP client, API contract, authentication, or backend integration is implemented." "TypeScript interfaces" "Partial"
      }

      webExperience = container "Web Experience BFF" "PLANNED EXTRACTABLE BACKEND PRESENTATION CONTEXT: future reactive web/API orchestration for repositories, trees, commits, diffs, nested groups, SSH-key management, pull requests, and governance. It delegates authorization to Identity and Access. It does not serve the independently built Browser Frontend through Maven today, and no API or authentication path connects them." "Spring Boot 4 reactive web orchestration, Java 21 planned" "Planned,Bounded Context"

      metadataStore = container "SQLite Metadata Database" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001 AND REQ-GOV-001: one real SQLite database stores namespace_group and catalog_repository rows plus repository_governance_metadata. Governed creation commits the repository row, immutable lifetime governance family, and GOVERNANCE_BOOTSTRAP_PENDING in one local transaction before private Governance Git binding revision one is attempted. A CHECK constraint prevents any writable state and a trigger prevents lifetime-family updates. It is authoritative for repository catalog lifetime/write-state metadata, but not profile versions, semantic hashes, or binding revisions. Durable production storage, WAL configuration, and schemas for identities, permissions, pull requests, reviews, durable intents/outbox, and security/policy-decision audit remain planned or absent. This is pragmatic command/query separation, not event sourcing, messaging, a generic bus, or separate command/query stores; Git objects and refs remain outside this database." "SQLite via synchronous Xerial JDBC; production durability and WAL planned" "Database,Partial"

      governanceGitStore = container "Private Governance Git Store" "IMPLEMENTED FOR REQ-GOV-001 INITIAL BINDING, REQ-GOV-004 PUBLICATION, REQ-GOV-018 REBUILD, AND REQ-GOV-026 CANONICAL COMPILED-FIELD PERSISTENCE SLICES: one application-owned local bare Git repository is authoritative for immutable profile source/manifests/hashes, canonical exact-rule fields, compatibility metadata, and initial repository binding revisions. JGit commits preserve history and ref updates use expected-old-object compare-and-set. After restart, complete authoritative profile and binding records are enumerated, compiled policies are reconstructed, and records are verified before deterministic disposable projections are replaced. It is internal infrastructure, not HostedRepository: it has no Namespace Catalog identity, tenant listing, clone URL, SSH/HTTP route, pull request, webhook, import/mirror flow, or ordinary Git Repository Service reachability." "Private local bare Git repository; JGit 7.3.0.202506031305-r; filesystem" "Database,Partial,Implemented Slice"

      bareRepositoryStore = container "Durable Bare-Repository Storage" "PLANNED: dedicated durable local storage root containing bare Git repositories, objects, packs, and refs for the single-node MVP. Catalog identity and authorization are not derived solely from filesystem paths." "Local durable filesystem; layout TBD" "Database,Planned"
    }

    collaborator -> magrathea.browserFrontend.frontendShell "Navigates the independently built application shell and repository Policy scaffold; no connected web behavior is claimed" "Browser interaction in component tests"
    collaborator -> magrathea.webExperience "PLANNED: submits future connected browser requests through the backend presentation context" "HTTPS"
    collaborator -> gitClient "Runs clone, fetch, and push commands"
    gitClient -> magrathea.sshTransport "Clones, fetches, and pushes using the fixed SSH username 'git'" "Git smart protocol over SSH"
    administrator -> magrathea.browserFrontend.frontendShell "Navigates the independently built administration shell scaffold; no connected administration behavior is claimed" "Browser interaction in component tests"
    administrator -> magrathea.webExperience "PLANNED: administers identities, SSH keys, memberships, groups, and repositories through future backend APIs" "HTTPS"

    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyUi "Routes repository Policy navigation while retaining repository context"
    magrathea.browserFrontend.repositoryPolicyUi -> magrathea.browserFrontend.repositoryPolicyState "Uses immutable identity, selection, preview, and honest view-state contracts"
    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyPorts "Injects the optional catalog boundary into the Policy route; absence is rendered honestly"
    magrathea.browserFrontend.repositoryPolicyPorts -> magrathea.webExperience "PLANNED ONLY: a future browser adapter would call authenticated backend APIs; no adapter, API, or authentication path exists" "Protocol not selected"

    magrathea.webExperience -> magrathea.identityAccess "Authenticates web sessions and requests authorization decisions" "In-process application port initially"
    magrathea.webExperience -> magrathea.namespaceCatalog "Uses group hierarchy, canonical repository routes, and catalog lifecycle use cases" "In-process application port initially"
    magrathea.webExperience -> magrathea.gitRepository "Queries refs, commits, trees, blobs, and diffs through bounded blocking adapters" "In-process application port initially"
    magrathea.webExperience -> magrathea.repositoryGovernance "Uses the repository Policy panel to list exact profiles, preview and explain policies, submit authorized governance commands, and inspect conformance and history" "In-process application port initially"
    magrathea.webExperience -> magrathea.codeReview "Uses pull request, discussion, review, and merge use cases" "In-process application port initially"

    magrathea.sshTransport -> magrathea.identityAccess "Maps an accepted public key to a principal and requests current repository/ref authorization" "In-process application port initially"
    magrathea.sshTransport -> magrathea.namespaceCatalog "Resolves a validated canonical namespace/repository path to stable repository identity" "In-process application port initially"
    magrathea.sshTransport -> magrathea.gitRepository "Dispatches authorized upload-pack or receive-pack sessions without invoking a shell" "Git service application port and byte streams"
    magrathea.gitRepository -> magrathea.identityAccess "Reauthorizes current permission for each proposed ref mutation at execution time, and reports the outcome for audit" "In-process application port initially"

    magrathea.namespaceCatalog -> magrathea.gitRepository "Requests idempotent hosted bare-repository provisioning and applies an accepted one-time initialization proposal using exact expected object IDs" "In-process application port initially"
    magrathea.namespaceCatalog -> magrathea.repositoryGovernance "During implemented REQ-GOV-001 repository creation, resolves the selected exact installed profile and creates authoritative binding revision one; later bootstrap evaluation/activation remain absent" "In-process application ports"
    magrathea.gitRepository -> magrathea.repositoryGovernance "Requests deterministic policy decisions for complete Magrathea-mediated ref command sets using an exact binding revision/hash and current ref/object facts" "In-process application port initially"
    magrathea.codeReview -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations at execution time" "In-process application port initially"
    magrathea.codeReview -> magrathea.namespaceCatalog "Resolves stable source and target repository identities and lifecycle state" "In-process application port initially"
    magrathea.codeReview -> magrathea.gitRepository "Reads tips and diffs and requests a conditional merge/ref update using expected object IDs" "In-process application port initially"
    magrathea.codeReview -> magrathea.repositoryGovernance "Requests an execution-time decision for an exact pull-request or lifecycle mutation using current approval, check, actor, binding, and ref facts" "In-process application port initially"
    magrathea.repositoryGovernance -> magrathea.identityAccess "Requests current authorization and platform capability facts for governance commands; policy YAML cannot invent principals or bypass authorization" "In-process application port initially"

    magrathea.identityAccess -> magrathea.metadataStore "Uses replaceable command-repository and authorization-query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.identityAccess "Requests repository-creation authorization through an implemented port; the production adapter is absent" "Reactor Mono; adapter not selected"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.governanceAuthorityPorts "Resolves the exact installed family/version/hash and requests authoritative binding revision one" "Reactor Mono"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.namespaceCatalogService "Delegates stable identity and canonical-path creation with immutable lifetime family and pending write state" "Reactor Mono"
    magrathea.namespaceCatalog.repositoryGovernanceQuery -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Finds governed catalog metadata by canonical path" "Reactor Mono"
    magrathea.namespaceCatalog.repositoryGovernanceQuery -> magrathea.namespaceCatalog.governanceAuthorityPorts "Resolves authoritative binding version, semantic hash, and revision" "Reactor Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Creates hierarchy, repository, and governed pending rows through the command port" "Reactor Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Lists repositories and resolves governed metadata through the query port" "Reactor Flux/Mono"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Implements group, repository, and transactional governed pending writes"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Implements group repository and governed canonical-path reads"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.metadataStore "Stores the catalog row plus immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING in one local SQLite transaction; queries expose pending metadata" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.namespaceCatalog.governanceAuthorityPorts "Implements REQ-GOV-001 installed-profile resolution and exact binding revision-one create/resolve boundaries" "Reactor Mono; JGit/filesystem on dedicated governance-git Scheduler"
    magrathea.codeReview -> magrathea.metadataStore "Uses replaceable pull-request command and purpose-specific query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.repositoryGovernance.initialProfileCatalog -> magrathea.repositoryGovernance.bundledPolicyProfileLoader "Loads the immutable initially unselected catalog in its fixed descriptor order" "Reactor Flux/Mono"
    magrathea.repositoryGovernance.bundledPolicyProfileLoader -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Passes every bundled YAML artifact through the existing public strict validation and normalization path" "Reactor Mono; classpath read on dedicated governance-bundled-policy Scheduler, blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates untrusted policy YAML before any publication or binding side effect" "Reactor Mono; blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Invokes only after validation passes; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.activeProfileBindingPort "Invokes only after validation and publication pass; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Strictly validates exact identity and obtains one domain-compiled canonical snapshot" "Reactor Mono; blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.strictPolicyYamlValidator -> magrathea.repositoryGovernance.policyCompilerEvaluator "Compiles exact branch scalar shorthand and branch/path mappings through the same bounded domain engine" "In-process Java call"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.semanticPolicyHash "Hashes canonical exact rules with fixed schema and compiler identities" "In-process Java call"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Publishes one explicit immutable family/version/source/hash with canonical compiled fields after validation" "Reactor Mono"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Implements immutable profile publish and resolve ports without exposing Git mechanics"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Implements initial binding create and current binding resolve ports with immutable revisions"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Loads the complete authority and replaces projections only after all records verify" "Reactor Mono"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Reconstructs each bounded exact policy and recomputes its semantic hash from canonical persisted fields" "In-process Java call"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements complete authoritative profile and binding enumeration after restart"
    magrathea.repositoryGovernance.policyProjections -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements atomic deterministic filesystem replacement and projected profile/binding reads"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.governanceGitStore "Reads and writes authoritative source, manifest, hash, and binding revision records using expected-old-object CAS" "JGit/filesystem access on dedicated governance-git Scheduler"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "PLANNED INTEGRATION: resolves immutable profiles for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "PLANNED INTEGRATION: resolves exact active binding revisions for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "PLANNED INTEGRATION: the bounded evaluator may consume verified projected profile and binding views; projection consumption and cache-miss behavior are not implemented"
    magrathea.repositoryGovernance -> magrathea.metadataStore "Records planned durable intent/outbox and security/policy-decision audit separately from authoritative profile and binding history" "Synchronous JDBC on a dedicated bounded database scheduler planned"
    magrathea.gitRepository -> magrathea.bareRepositoryStore "Provisions and accesses bare repositories, objects, packs, and refs using bounded blocking execution" "JGit/filesystem access"

    deploymentEnvironment "Production - Planned Single Node" {
      deploymentNode "Single Application Host" "PLANNED MVP: one operator-managed node. High availability, geo-replication, and externalized bounded contexts are deferred." "Server operating system TBD" "Planned" {
        deploymentNode "Magrathea Git Application Process" "DESIGN TARGET WITH PARTIAL IMPLEMENTATION EVIDENCE: one executable Spring Boot process is planned to co-deploy the seven backend contexts for the MVP. The independently built Browser Frontend is not served by Maven and has no deployment instance here. REQ-GOV-001 has real SQLite and private Governance Git acceptance evidence for a deliberately non-atomic, always-non-writable creation saga; production inbound/authorization adapters and bootstrap completion are absent. Repository Governance isolates implemented bundled classpath resource loading, strict YAML parsing and bounded exact-rule compilation, private Governance Git access, and disposable filesystem projection replacement; blocking work uses separate dedicated bounded-elastic schedulers. Validated slices are not a production deployment; no production projection volume is modeled. Co-deployment is an optimization, not a merger of context ownership." "Java 21 JVM; Spring Boot 4 target; Reactor dedicated bounded-elastic schedulers" "Planned,Partial" {
          containerInstance magrathea.identityAccess
          containerInstance magrathea.namespaceCatalog
          containerInstance magrathea.gitRepository
          containerInstance magrathea.repositoryGovernance
          containerInstance magrathea.sshTransport
          containerInstance magrathea.codeReview
          containerInstance magrathea.webExperience
        }

        deploymentNode "Durable Metadata Volume" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-GOV-001: acceptance evidence uses a real SQLite database for catalog identity, canonical path, immutable lifetime governance family, and GOVERNANCE_BOOTSTRAP_PENDING. Production durable attachment, WAL, backup, restore, checkpointing, capacity, and filesystem choices require operational verification." "Local durable filesystem/volume; SQLite database, WAL, and SHM files" "Planned" {
          containerInstance magrathea.metadataStore
        }

        deploymentNode "Private Governance Volume" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-GOV-001, REQ-GOV-004, REQ-GOV-018, AND REQ-GOV-026 PERSISTENCE: local acceptance evidence uses a private filesystem path containing the application-owned bare Governance Git repository, including canonical compiled exact-rule fields. The store remains non-hosted and non-cataloged. Production durability, service identity, restrictive ownership/mode/umask, canonical-path and symlink defenses, integrity checks, complete-store backup/restore, and multi-process fencing remain planned." "Private filesystem/volume; bare Git repository" "Planned,Partial,Accepted Direction" {
          containerInstance magrathea.governanceGitStore
        }

        deploymentNode "Durable Hosted Repository Volume" "PLANNED: locally attached durable storage dedicated to tenant-hosted bare repositories. Backup, restore, capacity, and filesystem choices require operational decisions." "Durable filesystem/volume, technology TBD" "Planned" {
          containerInstance magrathea.bareRepositoryStore
        }
      }
    }
  }

  views {
    systemContext magrathea "SystemContext" {
      title "C1 System Context: Magrathea Git"
      description "Phase 2 LATE context. REQ-NS-001 has an implementation-informed Namespace Catalog slice; Repository Governance has implemented-and-validated REQ-GOV-001 exact installed-profile selection during repository creation, REQ-GOV-002/003 bundled initial catalog, REQ-GOV-004 immutable local Git publication, REQ-GOV-018 deterministic disposable projection rebuild after restart, REQ-GOV-025 rejection, and bounded exact-rule REQ-GOV-026 compiler/evaluator slices; and an independently built frontend shell/Policy scaffold is component-level implemented and validated. Overall Gherkin evidence is 8/61 implemented-and-validated and 53 absent. REQ-GOV-001 persists immutable lifetime family plus GOVERNANCE_BOOTSTRAP_PENDING in real SQLite before private Governance Git binding revision one; its deliberately non-atomic cross-store saga remains non-writable on partial failure. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-027 resource bounds, broad matcher languages, Git mutation integration, REQ-GOV-021, and every web Gherkin behavior are absent. External HTTPS and Git-over-SSH interactions remain planned. Internal containers are intentionally hidden."
      include collaborator
      include administrator
      include gitClient
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Partial Backend Slices and Frontend Scaffold"
      description "IMPLEMENTATION-INFORMED for REQ-NS-001; implemented-and-validated REQ-GOV-001 exact profile selection and binding during repository creation, REQ-GOV-002/003 bundled initial catalog, REQ-GOV-004 immutable local Git publication, REQ-GOV-018 deterministic disposable projection rebuild, REQ-GOV-025 rejection, and bounded exact-rule REQ-GOV-026 compiler/evaluator; and the independently built Browser Frontend scaffold. REQ-GOV-001 reuses NamespaceCatalogService canonical paths, atomically stores immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING in real SQLite, then creates private Governance Git binding revision one. Exact version/hash/revision are queryable; the cross-store saga is deliberately non-atomic and every partial failure remains non-writable. Overall Gherkin evidence is 8/61 implemented-and-validated and 53 absent. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-027 bounds, broad matchers, Git mutation integration, REQ-GOV-021, and every web Gherkin remain absent; no browser adapter, backend API, authentication, E2E path, or Maven serving integration is claimed."
      include collaborator
      include administrator
      include gitClient
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.gitRepository
      include magrathea.repositoryGovernance
      include magrathea.sshTransport
      include magrathea.codeReview
      include magrathea.browserFrontend
      include magrathea.webExperience
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.namespaceCatalog "NamespaceCatalogComponents" {
      title "C3 Namespace Catalog: Canonical Creation and Exact Governance Selection"
      description "IMPLEMENTED AND VALIDATED for REQ-NS-001 and REQ-GOV-001. Focused REQ-GOV-001 Cucumber evidence passed 1 scenario/8 steps; governance regressions passed 15 scenarios and the full reactor passed. Governed creation reuses NamespaceCatalogService's stable identity/canonical-path path, resolves exact installed family/version/semantic hash, commits the catalog row plus immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING in one real SQLite transaction, and only then requests private Governance Git binding revision one. Query exposes version/hash/revision with pending and writable=false. The cross-store saga is deliberately non-atomic; a later binding failure leaves SQLite pending and never writable. Production inbound/authorization adapters, hosted Git provisioning, and governance bootstrap completion (REQ-GOV-008..011) remain absent."
      include magrathea.identityAccess
      include magrathea.namespaceCatalog.governedRepositoryCreation
      include magrathea.namespaceCatalog.repositoryGovernanceQuery
      include magrathea.namespaceCatalog.governanceAuthorityPorts
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.namespaceCatalog.namespaceCatalogCommandPort
      include magrathea.namespaceCatalog.namespaceCatalogQueryPort
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      autoLayout lr
    }

    component magrathea.browserFrontend "BrowserFrontendComponents" {
      title "C3 Browser Frontend: Shell and Repository Policy Scaffold"
      description "SCAFFOLD / COMPONENT-LEVEL IMPLEMENTED AND VALIDATED ONLY. The independently built React 19.2.7/TypeScript 6.0.2/Vite 8.1.4 frontend provides an original GitHub-familiar shell, repository Policy route/components/core contracts, deliberate no-default selection, immutable exact profile identity views, revision-based stale preview state, honest loading/unavailable/empty states, and injectable browser ports. Frozen pnpm install, formatting, lint, 19 tests, and production build pass. No hardcoded production data or copied GitHub assets exist. REQ-GOV-021 and every web Gherkin behavior remain not implemented; no browser adapter, backend API, authentication, E2E path, Maven serving integration, or production deployment is claimed."
      include collaborator
      include administrator
      include magrathea.browserFrontend.frontendShell
      include magrathea.browserFrontend.repositoryPolicyUi
      include magrathea.browserFrontend.repositoryPolicyState
      include magrathea.browserFrontend.repositoryPolicyPorts
      include magrathea.webExperience
      autoLayout lr
    }

    component magrathea.repositoryGovernance "RepositoryGovernanceComponents" {
      title "C3 Repository Governance: Exact Binding, Catalog, Publication, Compilation, and Rebuild"
      description "IMPLEMENTED AND VALIDATED for REQ-GOV-001 installed-profile resolution and private Governance Git binding revision one, REQ-GOV-002/003 bundled initial catalog, REQ-GOV-004 immutable publication, REQ-GOV-018 deterministic rebuild, REQ-GOV-025 strict rejection, and bounded REQ-GOV-026 exact-rule compiler/evaluator. For REQ-GOV-001, the existing local Git adapter resolves the exact published family/version/hash and creates/resolves the immutable initial binding used by governed repository creation/query; SQLite lifetime/write-state ownership remains in Namespace Catalog. The immutable catalog exposes three exact-branch/path baseline profiles in fixed order with selected=false. Governance bootstrap completion (REQ-GOV-008..011), REQ-GOV-027 bounds, broad matchers, and Git mutation integration remain absent."
      include magrathea.repositoryGovernance.initialProfileCatalog
      include magrathea.repositoryGovernance.bundledPolicyProfileLoader
      include magrathea.repositoryGovernance.profileSelection
      include magrathea.repositoryGovernance.semanticPolicyHash
      include magrathea.repositoryGovernance.publicPolicyAuthoringService
      include magrathea.repositoryGovernance.publishProfileVersionUseCase
      include magrathea.repositoryGovernance.strictPolicyYamlValidator
      include magrathea.repositoryGovernance.profileVersionPublicationPort
      include magrathea.repositoryGovernance.activeProfileBindingPort
      include magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase
      include magrathea.repositoryGovernance.governanceProjectionRebuildPorts
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.workflowProfileRepositoryPort
      include magrathea.repositoryGovernance.workflowBindingRepositoryPort
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.repositoryGovernance.policyProjections
      include magrathea.governanceGitStore
      include magrathea.metadataStore
      autoLayout lr
    }

    dynamic magrathea "RepositoryPolicyBootstrap" {
      title "Runtime: Exact Governance Selection and Pending Bootstrap"
      description "PARTIAL / IMPLEMENTED-AND-VALIDATED FOR REQ-GOV-001 ONLY. Backend creation authorizes through a port, resolves the exact installed family/version/semantic hash, reuses NamespaceCatalogService canonical identity/path creation, commits immutable lifetime family plus GOVERNANCE_BOOTSTRAP_PENDING in real SQLite, and then creates private Governance Git binding revision one. Exact version/hash/revision are queryable. SQLite and Governance Git deliberately do not share a transaction; every partial failure remains pending and non-writable. Inbound/production authorization adapters and bootstrap completion (REQ-GOV-008..011: hosted repository initialization, conformance, activation, and recovery) remain absent."
      magrathea.webExperience -> magrathea.identityAccess "1. PLANNED INBOUND: authenticate and adapt repository-creation authorization; the backend authorization port is validated" "In-process application port initially"
      magrathea.webExperience -> magrathea.namespaceCatalog "2. PLANNED INBOUND: submit exact family/version/semantic-hash selection to the implemented backend use case" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "3. Resolve the exact installed family, version, and semantic hash" "In-process application ports"
      magrathea.namespaceCatalog -> magrathea.metadataStore "4. Commit canonical catalog row, immutable lifetime family, and GOVERNANCE_BOOTSTRAP_PENDING in one SQLite transaction" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "5. Request immutable authoritative binding revision one after the SQLite commit" "In-process application ports"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "6. Create binding revision one in the private bare Governance Git authority" "JGit/filesystem access on dedicated governance-git Scheduler"
      magrathea.namespaceCatalog -> magrathea.metadataStore "7. Resolve pending lifetime/write-state metadata by canonical path" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "8. Join authoritative version, semantic hash, and binding revision; expose writable=false" "In-process application ports"
      autoLayout lr
    }

    dynamic magrathea "SshFetch" {
      title "Runtime: SSH Fetch / Clone"
      description "PLANNED happy path. SSH Transport validates the fixed username and strict upload-pack command without a shell; key identity, canonical repository resolution, and read authorization precede ref advertisement or object transfer."
      collaborator -> gitClient "1. Run clone or fetch"
      gitClient -> magrathea.sshTransport "2. Connect as 'git' and request git-upload-pack for a repository path" "Git smart protocol over SSH"
      magrathea.sshTransport -> magrathea.identityAccess "3. Authenticate the public key and map it to a principal" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "4. Read active key and principal data through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.sshTransport -> magrathea.namespaceCatalog "5. Parse the allowlisted command and resolve a canonical path to repository identity" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and repository catalog data through a purpose-specific query port" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize repository discovery/read for the current principal" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start the authorized upload-pack session on bounded blocking resources" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. Read refs, objects, and packs from the bare repository" "JGit/filesystem access"
      autoLayout lr
    }

    dynamic magrathea "SshPush" {
      title "Runtime: SSH Push"
      description "PLANNED representative path for the accepted declarative-governance direction; no push or governance implementation is claimed. SSH Transport validates the fixed username and strict receive-pack command without a shell. Starting receive-pack does not authorize a ref change. Git Repository Service validates quarantined objects and complete proposed commands, reauthorizes, pins the exact active binding revision/hash, and requests a deterministic Repository Governance decision using current facts. Missing, stale, corrupt, or inconsistent policy facts fail closed; accepted updates still require expected-old-ID and atomic ref checks, outcome audit, and reconciliation."
      collaborator -> gitClient "1. Run push"
      gitClient -> magrathea.sshTransport "2. Connect as 'git' and request git-receive-pack for a repository path" "Git smart protocol over SSH"
      magrathea.sshTransport -> magrathea.identityAccess "3. Authenticate the public key and map it to a principal" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "4. Read active key and principal data through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.sshTransport -> magrathea.namespaceCatalog "5. Parse the allowlisted command and resolve a canonical path to stable hosted-repository identity" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and hosted-repository catalog data through a purpose-specific query port" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize starting receive-pack for the current principal and repository" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start receive-pack processing on bounded blocking resources; ref updates remain unauthorized" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.identityAccess "9. Reauthorize current permission and load actor capability facts for the proposed mutation" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "10. Read current grants and authorization inputs through purpose-specific query ports" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.gitRepository -> magrathea.repositoryGovernance "11. Evaluate the complete validated command set against the exact active binding revision/hash and current ref/object facts" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "12. If accepted, atomically apply hosted ref updates only while expected old IDs still match" "JGit/filesystem access"
      magrathea.gitRepository -> magrathea.repositoryGovernance "13. Report the mutation outcome for policy-decision audit and reconciliation" "In-process application port initially"
      magrathea.repositoryGovernance -> magrathea.metadataStore "14. Record durable policy-decision audit and cross-store intent outcome separately from Governance Git history" "Synchronous JDBC on a dedicated bounded database scheduler planned"
      autoLayout lr
    }

    dynamic magrathea "PullRequestMerge" {
      title "Runtime: Pull Request Merge"
      description "PLANNED happy path for a safe server-mediated merge under the accepted declarative-governance direction; no implementation is claimed. Code Review reloads exact PR, approval, check, actor, binding, and tip facts. Repository Governance evaluates the same immutable compiled policy used for receive-pack, and Git Repository Service applies the resulting conditional mutation only with matching expected object IDs. SQLite, Governance Git, hosted Git storage, and audit cannot share one atomic transaction, so planned durable intent, idempotency, and reconciliation are required."
      collaborator -> magrathea.webExperience "1. Request merge from the pull request page" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview "2. Invoke the merge pull request use case for the authenticated principal" "In-process application port initially"
      magrathea.codeReview -> magrathea.metadataStore "3. Reload pull request lifecycle, exact source/target tips, approvals, checks, and durable intent state" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.codeReview -> magrathea.identityAccess "4. Reauthorize pull request merge and target-ref mutation at execution time" "In-process application port initially"
      magrathea.codeReview -> magrathea.namespaceCatalog "5. Resolve stable source and target hosted-repository identities and current lifecycle state" "In-process application port initially"
      magrathea.codeReview -> magrathea.repositoryGovernance "6. Evaluate the exact server-mediated merge proposal against the active binding revision/hash and current gate, actor, and ref facts" "In-process application port initially"
      magrathea.codeReview -> magrathea.gitRepository "7. Request only the accepted conditional merge/ref proposal using exact expected object IDs" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "8. Re-read objects and atomically update the hosted target ref only if expected IDs still match" "JGit/filesystem access"
      magrathea.codeReview -> magrathea.metadataStore "9. Record merged lifecycle state, durable intent completion, and immutable merge audit data" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      autoLayout lr
    }

    deployment magrathea "Production - Planned Single Node" "SingleNodeDeployment" {
      title "Deployment: Planned Single-Node MVP"
      description "The seven backend contexts are planned to be co-deployed in one Java 21/Spring Boot 4 process on one host. REQ-GOV-001 acceptance evidence uses a real SQLite catalog and real private bare Governance Git authority on separate stores: exact selection writes immutable lifetime family and GOVERNANCE_BOOTSTRAP_PENDING before binding revision one, and deliberately cannot claim cross-store atomicity or writability. REQ-GOV-002/003, REQ-GOV-004, REQ-GOV-018, REQ-GOV-025, and bounded REQ-GOV-026 implementation evidence remains. Governance bootstrap completion (REQ-GOV-008..011), production inbound/authorization adapters, production volume hardening, broader Git Flow/protected-main lifecycle enforcement, and frontend deployment/integration are absent. SQLite, hosted repositories, and private Governance Git retain separate volume boundaries. This remains a design target, not as-built infrastructure."
      include *
      autoLayout lr
    }

    styles {
      element "Person" {
        shape person
        background #08427b
        color #ffffff
      }
      element "Software System" {
        background #1168bd
        color #ffffff
      }
      element "Container" {
        background #438dd5
        color #ffffff
      }
      element "Database" {
        shape cylinder
        background #2f6f9f
        color #ffffff
      }
      element "Planned" {
        border dashed
      }
      element "Partial" {
        background #2f6f9f
        color #ffffff
      }
      element "Implemented Slice" {
        background #2e7d32
        color #ffffff
      }
      element "Scaffold Slice" {
        background #2e7d32
        color #ffffff
      }
      element "Partial Pure Domain Support" {
        background #7b5e00
        color #ffffff
      }
      element "External" {
        background #999999
        color #ffffff
      }
      element "Deployment Node" {
        background #e6eef5
        color #1f2933
      }
    }

    theme default
  }

  configuration {
    scope softwaresystem
  }
}
