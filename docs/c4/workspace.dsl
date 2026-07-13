workspace "Magrathea Git" "Phase 2 LATE architecture model: implementation-informed for the REQ-NS-001 Namespace Catalog slice; implemented-and-validated REQ-GOV-001..004, REQ-GOV-008/009 declared repository bootstrap, REQ-GOV-018, REQ-GOV-025, and bounded exact-rule REQ-GOV-026 slices; and an independently built browser frontend scaffold. Overall Gherkin evidence is 10 of 61 scenarios implemented-and-validated, with 51 absent. REQ-GOV-010..013, REQ-GOV-021, and every web Gherkin behavior remain absent." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software, works with repositories and nested groups, and collaborates through pull requests."
    administrator = person "Administrator" "Operates the self-hosted server and administers principals, SSH keys, memberships, groups, and repositories."
    gitClient = softwareSystem "Git Client" "External Git command-line client or compatible developer tool that speaks the Git smart protocol over SSH." "External"

    magrathea = softwareSystem "Magrathea Git" "PARTIAL: REQ-NS-001 and implemented-and-validated governance slices cover exact repository binding, bundled/public immutable profiles, deterministic rebuild, strict rejection, bounded exact rules, and REQ-GOV-008/009 declared bootstrap. Generic bounded public YAML bootstrap fields (operation, exact refs, atomicity) participate in the canonical snapshot, semantic hash, persistence, and rebuild. Both classic and protected-main profiles declare INITIALIZE of refs/heads/main with REQUIRED atomicity through the same engine, without profile-family hardcoding. For protected main, the same immutable CompiledPolicy permits its one-time expected-zero bootstrap at the exact seed while its ordinary rule still returns DENY for later main mutation. Exact binding/hash, pending state, resulting refs, provenance, and idempotency checks precede verified-only writability; same-key replay is safe and a different later initialization is rejected. Overall Gherkin evidence is 10/61 implemented-and-validated and 51 absent. A separately built React/TypeScript frontend has an implemented-and-validated shell and Policy-route component scaffold, but no connected path. REQ-GOV-010..013, REQ-GOV-021, every web behavior, Git-over-SSH, raw mutation integration, full pull-request merge, REQ-GOV-027 bounds, broader Git Flow/protected-main semantics, and all other capabilities remain planned or absent." "Partial" {
      identityAccess = container "Identity and Access" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns principals, SSH public keys, memberships, grants, roles, and current authorization decisions. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. The fixed SSH username 'git' is transport routing data; the accepted public key identifies the principal." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      namespaceCatalog = container "Namespace Catalog" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001, REQ-GOV-001, AND REQ-GOV-008/009: owns stable catalog identity, canonical path, immutable lifetime governance family, and repository write state. Creation atomically stores the catalog row and GOVERNANCE_BOOTSTRAP_PENDING before private Governance Git binding revision one. Declared bootstrap later changes only a verified pending repository to GOVERNANCE_WRITABLE in the same SQLite transaction that records successful provenance; failures leave it non-writable." "Java 21; Reactor; Xerial SQLite JDBC" "Partial,Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "IMPLEMENTED FOR REQ-NS-001 AND REUSED BY REQ-GOV-001: implements hierarchy/repository commands and group repository queries, creates stable repository identities and canonical paths, and provides the governed pending creation/query path without duplicating canonical-path policy." "Java 21; Reactor Mono/Flux" "Implemented Slice"
        governedRepositoryCreation = component "Governed Repository Creation Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-001: authorizes creation through a port, resolves the exact installed family/version/semantic hash, delegates canonical catalog creation, persists immutable lifetime family with GOVERNANCE_BOOTSTRAP_PENDING before requesting authoritative binding revision one, and never marks the repository writable. The SQLite/Governance Git saga is intentionally non-atomic; partial failure remains pending and non-writable." "Java 21; Reactor Mono" "Implemented Slice"
        repositoryGovernanceQuery = component "Repository Governance Query" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-001: joins canonical-path SQLite metadata with authoritative private Governance Git binding and exposes immutable lifetime family, exact version, semantic hash, binding revision, pending write state, and writable=false while rejecting family conflict." "Java 21; Reactor Mono" "Implemented Slice"
        governanceAuthorityPorts = component "Installed Profile and Binding Authority Ports" "IMPLEMENTED PORTS FOR REQ-GOV-001: resolve an exact installed profile and create/resolve an exact immutable repository binding without exposing Governance Git mechanics. Production authorization and inbound adapters remain absent." "Java interfaces; Reactor Mono" "Implemented Slice"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: defines hierarchy/repository writes plus atomic same-SQLite creation of the catalog row and governed pending metadata." "Java interface; Reactor Mono" "Implemented Slice"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: defines repository listing and canonical-path lookup of governed lifetime/write-state metadata." "Java interface; Reactor Flux/Mono" "Implemented Slice"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "IMPLEMENTED FOR REQ-NS-001 AND REQ-GOV-001: implements command/query ports against one real SQLite database. Governed creation commits catalog and governance metadata in one local transaction; a CHECK constraint permits only GOVERNANCE_BOOTSTRAP_PENDING and a trigger protects lifetime-family immutability. Every blocking JDBC unit runs on a dedicated namespace-catalog bounded-elastic Scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler" "Implemented Slice"
      }

      gitRepository = container "Git Repository Service" "PARTIAL FOR REQ-GOV-008/009: a profile-family-neutral narrow local hosted-repository adapter opens a real bare repository, creates a deterministic real seed commit object, and applies the declared exact refs with JGit expected-zero commands in one atomic batch. It rejects a non-empty unexpected repository, verifies the complete refs/heads snapshot, and isolates JGit/filesystem work on a dedicated bounded-elastic scheduler. Upload-pack, receive-pack, general provisioning, queries, diffs, and ordinary mutation paths remain planned." "Java 21; Reactor; JGit 7.3.0.202506031305-r" "Partial,Bounded Context" {
        hostedRepositoryBootstrapPort = component "Hosted Repository Bootstrap Port" "IMPLEMENTED FOR REQ-GOV-008/009: profile-family-neutral task boundary for exact compare-and-set initialization from a typed declaration and exact seed commit." "Java interface; Reactor Mono" "Implemented Slice"
        localBareHostedRepositoryBootstrapAdapter = component "Local Bare Hosted Repository Bootstrap Adapter" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-008/009: opens a real local bare repository, creates a real deterministic seed commit, applies expected-zero ReceiveCommands with BatchRefUpdate atomic=true, rejects unexpected pre-existing refs, and verifies the complete refs/heads result. Blocking work runs on a dedicated hosted-repository-git bounded-elastic scheduler." "JGit 7.3.0.202506031305-r; filesystem; Reactor bounded-elastic Scheduler" "Implemented Slice"
      }

      repositoryGovernance = container "Repository Governance" "PARTIAL: REQ-GOV-001..004, REQ-GOV-008/009, REQ-GOV-018, REQ-GOV-025, and bounded REQ-GOV-026 are implemented-and-validated. The public strict YAML schema accepts a generic bounded bootstrap declaration containing operation, exact refs, and atomicity. CompiledPolicy canonicalizes it into the snapshot/hash, validates a complete expected-unborn-to-seed topology, and fails closed on missing, extra, conflicting, wrong-operation, or non-atomic facts. Canonical compiled fields persist to private Governance Git and rebuild identically. Classic and protected-main YAML both declare INITIALIZE refs/heads/main with REQUIRED atomicity; the latter's same immutable compiled policy permits this typed bootstrap while its ordinary exact main rule remains DENY. The family-neutral use case pins exact binding/profile/hash, requires durable pending state before Git execution, verifies the complete result, persists exact SQLite idempotency/provenance, and activates only after verification. Same-key replay is safe; mismatched replay and a different later initialization are rejected. REQ-GOV-010..013, REQ-GOV-027 bounds, broad matcher languages, raw mutation integration, and full pull-request merge remain absent." "Java 21; Reactor; SnakeYAML Engine 3.0.1; JGit 7.3.0.202506031305-r; Xerial SQLite JDBC" "Partial,Bounded Context,Accepted Direction" {
        initialProfileCatalog = component "Initial Profile Catalog" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003: ViewInitialProfileCatalogUseCase returns an immutable catalog in the fixed order magrathea:git-flow 1.0.0, magrathea:protected-main-via-pr 1.0.0, and magrathea:classic 1.0.0. Every entry is selected=false and exposes identity and semantic hash from its compiled snapshot. This does not bind a profile to a repository." "Java 21 records; Reactor Flux/Mono" "Implemented Slice"
        bundledPolicyProfileLoader = component "Classpath Bundled Policy Profile Loader" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003: loads three real bundled English YAML 1.0.0 resources sequentially in catalog order on a dedicated governance-bundled-policy bounded-elastic scheduler. Each artifact must pass the existing public PolicyYamlValidator/StrictPolicyYamlValidator normalization and CompiledPolicy/SemanticPolicyHash path, match its descriptor identity, and share the fixed schema/compiler identities. These are exact-branch/path baseline profiles only, not broader Git Flow or protected-main lifecycle/enforcement." "Java 21; Reactor bounded-elastic Scheduler; classpath YAML resources" "Implemented Slice"
        profileSelection = component "Profile Selection" "IMPLEMENTED AND JAVASPEC-VALIDATED PURE-DOMAIN VALUE ONLY: immutable Java 21 record preserving the exact profile family, version, and semantic hash supplied at repository creation. This does not implement repository creation or accepted publication." "Java 21 record" "Partial Pure Domain Support"
        semanticPolicyHash = component "Semantic Policy Hash" "IMPLEMENTED AND VALIDATED FOR REQ-GOV-008/009/026: computes deterministic SHA-256 from lexical-key-ordered normalized fields with length-delimited UTF-8 framing. CompiledPolicy supplies canonical exact rules, optional canonical bootstrap operation/atomicity/exact refs, and fixed schema/compiler identities." "Java 21; JDK SHA-256, UTF-8, big-endian framing" "Implemented Slice"
        publicPolicyAuthoringService = component "Public Policy Authoring Service" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR THE REQ-GOV-025 REJECTION PATH ONLY: validates a candidate before sequencing profile publication and binding. A rejected candidate returns the validator's stable sanitized diagnostic and makes zero calls to both side-effect ports. It is separate from the REQ-GOV-004 explicit-version publication use case." "Java 21; Reactor Mono" "Implemented Slice"
        publishProfileVersionUseCase = component "Publish Profile Version Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-004 AND REQ-GOV-026: validates the strict candidate, requires YAML identity to match the command's explicit family and new version, uses the domain-compiled snapshot semantic hash, persists canonical compiled fields, and delegates one immutable CAS-backed publication." "Java 21; Reactor Mono" "Implemented Slice"
        strictPolicyYamlValidator = component "Strict Policy YAML Validator" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-002/003/004/008/009/025/026: the public SnakeYAML Engine entry point uses strict settings and a closed vocabulary, accepts exact matcher shorthand/mappings and a bounded bootstrap mapping with operation, exact refs, and atomicity, and compiles all semantics through CompiledPolicy. Unsafe, malformed, incomplete, and unsupported candidates fail closed. Blocking parsing runs on a dedicated governance-yaml bounded-elastic scheduler." "SnakeYAML Engine 3.0.1; dedicated Reactor bounded-elastic Scheduler" "Implemented Slice"
        profileVersionPublicationPort = component "Rejection-Safety Publication Port" "IMPLEMENTED INTERFACE FOR REQ-GOV-025: publication is sequenced only after validation and receives zero calls on the validated rejection path. This boundary is distinct from the implemented REQ-GOV-004 immutable persistence ports." "Java interface; Reactor Mono" "Implemented Slice"
        activeProfileBindingPort = component "Rejection-Safety Binding Port" "IMPLEMENTED INTERFACE FOR REQ-GOV-025: binding follows successful validation/publication and receives zero calls on the validated rejection path. This boundary is distinct from the implemented initial-binding persistence ports." "Java interface; Reactor Mono" "Implemented Slice"
        rebuildGovernanceProjectionsUseCase = component "Rebuild Governance Projections Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-018 AND REQ-GOV-026: loads the complete authoritative profile and binding revision set after restart, orders it deterministically, verifies supported governance-authority-v1 and normalized-policy-v1 markers, reconstructs CompiledPolicy from canonical persisted fields and recomputes its semantic hash, requires unique profile identities, contiguous binding revisions, and exact profile/hash bindings, and only then requests complete disposable projection replacement." "Java 21; Reactor Mono" "Implemented Slice"
        governanceProjectionRebuildPorts = component "Governance Projection Rebuild Ports" "IMPLEMENTED FOR REQ-GOV-018: LoadGovernanceAuthorityForProjectionRebuildPort separates complete private-authority enumeration from orchestration; ReplaceDisposableGovernanceProjectionsPort and ResolveDisposableGovernanceProjectionPort separate atomic replacement and acceptance-visible projected reads from filesystem mechanics." "Java interfaces; Reactor Mono" "Implemented Slice"
        policyCompilerEvaluator = component "Bounded Exact Policy Compiler and Evaluator" "IMPLEMENTED AND VALIDATED FOR REQ-GOV-008/009/026: CompiledPolicy canonicalizes exact rules and the optional typed bootstrap declaration into one semantic snapshot/hash. Bootstrap conformance requires the declared operation, exactly the declared refs, unborn expected objects, one exact seed result, and required atomic execution; missing, extra, conflicting, wrong-operation, and non-atomic candidates fail closed. Typed bootstrap and ordinary mutation evaluation remain distinct semantics of the same immutable policy: protected main initializes once from expected zero while its ordinary exact rule remains DENY. Ordinary exact rules retain deny precedence and fail-closed no-match behavior." "Pure Java 21 domain component" "Implemented Slice"
        initializeGovernedRepositoryUseCase = component "Initialize Governed Repository Use Case" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-008/009 WITHOUT PROFILE-FAMILY HARDCODING: authorizes, resolves and pins the exact active binding/profile/hash, decodes persisted compiled fields, requires durable bootstrap-pending state, delegates the compiled declaration's one typed initialization, checks exact resulting snapshot conformance, and requests activation only after verification. Same-key exact-request retries replay safely; mismatched replay and different-key later initialization are rejected. Failures record FAILED_CLOSED or preserve non-writability." "Java 21; Reactor Mono" "Implemented Slice"
        bootstrapProvenancePort = component "Bootstrap Provenance and Activation Port" "IMPLEMENTED FOR REQ-GOV-008/009: durable lookup by repository/idempotency key, pending-state guard, verified provenance plus activation in one transaction, and failure evidence without writability." "Java interface; Reactor Mono" "Implemented Slice"
        sqliteBootstrapProvenanceStore = component "SQLite Bootstrap Provenance Store" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-008/009: requires durable GOVERNANCE_BOOTSTRAP_PENDING before a new attempt and stores repository, actor, binding identity, seed, resulting refs, idempotency key, and outcome. A successful transaction records VERIFIED_WRITABLE and changes pending metadata to GOVERNANCE_WRITABLE; exact same-key replay returns the durable result, while a different later key cannot pass the pending guard; failed outcomes preserve non-writability. Blocking JDBC runs on a dedicated bounded-elastic scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler" "Implemented Slice"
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

      metadataStore = container "SQLite Metadata Database" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001, REQ-GOV-001, AND REQ-GOV-008/009: one real SQLite database stores catalog rows, immutable lifetime governance family, pending/writable state, and durable bootstrap provenance/idempotency. Governed creation starts pending. Only a transaction that stores VERIFIED_WRITABLE provenance may activate GOVERNANCE_WRITABLE; FAILED_CLOSED evidence leaves pending state unchanged. It remains separate from hosted Git and private Governance Git, so no cross-store atomicity is claimed. Production durability/WAL, identities, permissions, pull requests, and audit remain planned or absent." "SQLite via synchronous Xerial JDBC; production durability and WAL planned" "Database,Partial"

      governanceGitStore = container "Private Governance Git Store" "IMPLEMENTED FOR REQ-GOV-001 INITIAL BINDING, REQ-GOV-004 PUBLICATION, REQ-GOV-018 REBUILD, AND REQ-GOV-026 CANONICAL COMPILED-FIELD PERSISTENCE SLICES: one application-owned local bare Git repository is authoritative for immutable profile source/manifests/hashes, canonical exact-rule fields, compatibility metadata, and initial repository binding revisions. JGit commits preserve history and ref updates use expected-old-object compare-and-set. After restart, complete authoritative profile and binding records are enumerated, compiled policies are reconstructed, and records are verified before deterministic disposable projections are replaced. It is internal infrastructure, not HostedRepository: it has no Namespace Catalog identity, tenant listing, clone URL, SSH/HTTP route, pull request, webhook, import/mirror flow, or ordinary Git Repository Service reachability." "Private local bare Git repository; JGit 7.3.0.202506031305-r; filesystem" "Database,Partial,Implemented Slice"

      bareRepositoryStore = container "Hosted Bare-Repository Storage" "PARTIAL FOR REQ-GOV-008/009: acceptance evidence uses a real local bare repository containing a real deterministic seed commit and the verified refs/heads/main result. The narrow adapter derives a safe local directory name from repository identity. Production durable attachment, general provisioning/layout, authorization, backup/restore, and all ordinary Git service paths remain planned." "Local filesystem; JGit bare repository" "Database,Partial,Implemented Slice"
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

    magrathea.namespaceCatalog -> magrathea.gitRepository "PLANNED broader ownership path for hosted bare-repository provisioning and general Git operations; the implemented REQ-GOV-008/009 slices are invoked by Repository Governance through a narrow port" "In-process application ports"
    magrathea.namespaceCatalog -> magrathea.repositoryGovernance "During REQ-GOV-001 creation resolves the exact installed profile and creates binding revision one; REQ-GOV-008/009 later verify declared hosted initialization before activating SQLite writability" "In-process application ports"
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
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Publishes one explicit immutable family/version/source/hash with canonical compiled rules and optional bootstrap declaration after validation" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.identityAccess "Requests bootstrap authorization through an implemented port; the production adapter is absent" "Synchronous authorization port"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves and pins the exact repository binding revision, family, version, and semantic hash" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves the exact immutable profile and reconstructs its complete compiled snapshot" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires ordinary-rule allowance and verifies the complete expected-unborn-to-seed bootstrap snapshot" "In-process Java call"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Requests typed initialization with exact refs, required atomicity, and exact seed commit" "Reactor Mono"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Implements exact expected-zero atomic initialization and complete ref snapshot evidence"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.bareRepositoryStore "Creates the real seed commit, atomically creates declared refs, and reads the complete refs/heads snapshot" "JGit/filesystem on dedicated hosted-repository-git Scheduler"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.bootstrapProvenancePort "Looks up durable idempotency, records failed-closed evidence, or records verified provenance and activates" "Reactor Mono"
    magrathea.repositoryGovernance.sqliteBootstrapProvenanceStore -> magrathea.repositoryGovernance.bootstrapProvenancePort "Implements durable idempotency, provenance, failure recording, and transactional activation"
    magrathea.repositoryGovernance.sqliteBootstrapProvenanceStore -> magrathea.metadataStore "Stores bootstrap evidence and changes pending to writable only in the verified-success transaction" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Implements immutable profile publish and resolve ports without exposing Git mechanics"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Implements initial binding create and current binding resolve ports with immutable revisions"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Loads the complete authority and replaces projections only after all records verify" "Reactor Mono"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Reconstructs rules and optional bootstrap operation/exact refs/atomicity, then recomputes the complete semantic hash" "In-process Java call"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements complete authoritative profile and binding enumeration after restart"
    magrathea.repositoryGovernance.policyProjections -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements atomic deterministic filesystem replacement and projected profile/binding reads"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.governanceGitStore "Reads and writes authoritative source, manifest, hash, and binding revision records using expected-old-object CAS" "JGit/filesystem access on dedicated governance-git Scheduler"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "PLANNED INTEGRATION: resolves immutable profiles for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "PLANNED INTEGRATION: resolves exact active binding revisions for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "PLANNED INTEGRATION: the bounded evaluator may consume verified projected profile and binding views; projection consumption and cache-miss behavior are not implemented"
    magrathea.repositoryGovernance -> magrathea.metadataStore "Records planned durable intent/outbox and security/policy-decision audit separately from implemented bootstrap provenance and authoritative profile/binding history" "Synchronous JDBC on a dedicated bounded database scheduler planned"

    deploymentEnvironment "Production - Planned Single Node" {
      deploymentNode "Single Application Host" "PLANNED MVP: one operator-managed node. High availability, geo-replication, and externalized bounded contexts are deferred." "Server operating system TBD" "Planned" {
        deploymentNode "Magrathea Git Application Process" "DESIGN TARGET WITH PARTIAL IMPLEMENTATION EVIDENCE: one executable Spring Boot process is planned to co-deploy the seven backend contexts. REQ-GOV-008/009 acceptance composes real local bare hosted Git, private Governance Git, disposable projections, and SQLite. Separate dedicated bounded-elastic schedulers isolate hosted JGit, governance JGit, YAML, projections, catalog JDBC, and provenance JDBC. Exact-bound classic or protected-main bootstrap becomes writable only after the pending guard, atomic expected-zero ref creation, complete result verification, and transactional provenance activation; protected main remains ordinarily denied by the same compiled policy. Production inbound/authorization adapters, raw mutation integration, REQ-GOV-010..013, and full pull-request merge remain absent. Validated slices are not a production deployment; co-deployment is an optimization, not a merger of ownership." "Java 21 JVM; Spring Boot 4 target; Reactor dedicated bounded-elastic schedulers" "Planned,Partial" {
          containerInstance magrathea.identityAccess
          containerInstance magrathea.namespaceCatalog
          containerInstance magrathea.gitRepository
          containerInstance magrathea.repositoryGovernance
          containerInstance magrathea.sshTransport
          containerInstance magrathea.codeReview
          containerInstance magrathea.webExperience
        }

        deploymentNode "Durable Metadata Volume" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-GOV-001/008/009: acceptance evidence uses one real SQLite database for catalog identity, canonical path, immutable lifetime family, pending/writable state, and durable bootstrap provenance/idempotency. Verified provenance and activation share one SQLite transaction; Git stores remain separate. Production attachment, WAL, backup/restore, checkpointing, and capacity require verification." "Local durable filesystem/volume; SQLite database, WAL, and SHM files" "Planned,Partial" {
          containerInstance magrathea.metadataStore
        }

        deploymentNode "Private Governance Volume" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-GOV-001, REQ-GOV-004, REQ-GOV-018, AND REQ-GOV-026 PERSISTENCE: local acceptance evidence uses a private filesystem path containing the application-owned bare Governance Git repository, including canonical compiled exact-rule fields. The store remains non-hosted and non-cataloged. Production durability, service identity, restrictive ownership/mode/umask, canonical-path and symlink defenses, integrity checks, complete-store backup/restore, and multi-process fencing remain planned." "Private filesystem/volume; bare Git repository" "Planned,Partial,Accepted Direction" {
          containerInstance magrathea.governanceGitStore
        }

        deploymentNode "Durable Hosted Repository Volume" "PARTIAL FOR REQ-GOV-008/009: local acceptance evidence uses a real bare JGit repository with a real seed commit and expected-zero atomically created refs/heads/main. Production durable attachment, tenant layout, backup/restore, capacity, fencing, and filesystem hardening require operational decisions." "Durable filesystem/volume; JGit bare repositories" "Planned,Partial" {
          containerInstance magrathea.bareRepositoryStore
        }
      }
    }
  }

  views {
    systemContext magrathea "SystemContext" {
      title "C1 System Context: Magrathea Git"
      description "Phase 2 LATE context. REQ-NS-001 is implementation-informed; governance has implemented-and-validated REQ-GOV-001..004, REQ-GOV-008/009 declared repository bootstrap, REQ-GOV-018, REQ-GOV-025, and bounded REQ-GOV-026. Overall Gherkin evidence is 10/61 implemented-and-validated and 51 absent. A generic public bootstrap declaration is canonical hash/persistence/rebuild semantics. Without profile-family hardcoding, classic and protected main both atomically initialize refs/heads/main in real local bare hosted Git from expected zero to an exact real seed. Exact binding/hash, pending state, complete result, provenance, and idempotency are verified before activation. The protected profile's same immutable CompiledPolicy permits this one-time bootstrap while ordinary main mutation remains DENY. Same-key replay is safe and a different later initialization is rejected. REQ-GOV-010..013, full pull-request merge, REQ-GOV-027, broad matcher/lifecycle semantics, REQ-GOV-021, and every web behavior remain absent. External HTTPS and Git-over-SSH interactions remain planned. Internal containers are intentionally hidden."
      include collaborator
      include administrator
      include gitClient
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Partial Backend Slices and Frontend Scaffold"
      description "IMPLEMENTATION-INFORMED for REQ-NS-001 and implemented-and-validated for governance REQ-GOV-001..004/008/009/018/025/026 bounded slices. REQ-GOV-008/009 span Repository Governance orchestration and compiled semantics, a profile-family-neutral Git Repository Service JGit adapter, real hosted bare-repository storage, and SQLite provenance/write state. An exact-bound pending classic or protected-main repository becomes writable only after its compiled declaration installs a real seed through expected-zero atomic ref creation and verifies the exact result and provenance. The protected profile separately returns ordinary DENY for main mutation. Overall Gherkin evidence is 10/61 implemented-and-validated and 51 absent. REQ-GOV-010..013, raw mutation integration, full pull-request merge, broad Git service/matcher/lifecycle behavior, REQ-GOV-027, REQ-GOV-021, and every web behavior remain absent."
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
      description "IMPLEMENTED AND VALIDATED for REQ-NS-001 and REQ-GOV-001, with REQ-GOV-008/009 write-state integration. Governed creation stores canonical identity, immutable lifetime family, and GOVERNANCE_BOOTSTRAP_PENDING before binding revision one. The later bootstrap provenance adapter requires pending state and changes this metadata to GOVERNANCE_WRITABLE only in the same SQLite transaction as VERIFIED_WRITABLE provenance. Git stores remain separate; every bootstrap failure remains pending. Production inbound/authorization adapters and REQ-GOV-010..013 remain absent."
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

    component magrathea.gitRepository "GitRepositoryComponents" {
      title "C3 Git Repository Service: Exact Declared Bootstrap Adapter"
      description "IMPLEMENTED AND VALIDATED ONLY FOR THE NARROW REQ-GOV-008/009 HOSTED-REPOSITORY SLICE. A profile-family-neutral adapter gives a real local bare repository a deterministic real seed commit and one expected-zero atomic BatchRefUpdate for the compiled declaration's exact refs. It rejects unexpected pre-existing refs and verifies the complete refs/heads snapshot. General provisioning, upload-pack, receive-pack, authorization, and ordinary mutation paths remain absent."
      include magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase
      include magrathea.gitRepository.hostedRepositoryBootstrapPort
      include magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "RepositoryGovernanceComponents" {
      title "C3 Repository Governance: Exact Binding, Catalog, Publication, Compilation, and Rebuild"
      description "IMPLEMENTED AND VALIDATED for REQ-GOV-001..004/008/009/018/025 and bounded REQ-GOV-026. REQ-GOV-008/009 cover public typed bootstrap compilation, canonical snapshot/hash/persistence/rebuild, complete fail-closed topology conformance, exact binding/profile/hash pinning, durable pending/idempotency/provenance/result checks, and verified-only activation. Classic and protected-main artifacts both declare INITIALIZE refs/heads/main with REQUIRED atomicity through the same family-neutral path. Protected main's same immutable CompiledPolicy permits its one-time exact-seed bootstrap but returns DENY for ordinary main mutation. Same-key replay is safe and a different later initialization is rejected. REQ-GOV-008 and REQ-GOV-009 each pass a focused Cucumber scenario/8 steps; aggregate acceptance passes 17 scenarios/103 steps. REQ-GOV-010..013, REQ-GOV-027, broad matchers/lifecycle semantics, raw mutation integration, and full pull-request merge remain absent."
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
      include magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase
      include magrathea.repositoryGovernance.bootstrapProvenancePort
      include magrathea.repositoryGovernance.sqliteBootstrapProvenanceStore
      include magrathea.gitRepository.hostedRepositoryBootstrapPort
      include magrathea.repositoryGovernance.workflowProfileRepositoryPort
      include magrathea.repositoryGovernance.workflowBindingRepositoryPort
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.repositoryGovernance.policyProjections
      include magrathea.governanceGitStore
      include magrathea.metadataStore
      autoLayout lr
    }

    dynamic magrathea "RepositoryPolicyBootstrap" {
      title "Runtime: Verified Declared Repository Bootstrap"
      description "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-008/009 after REQ-GOV-001 pending creation. The family-neutral request pins actor, repository, exact binding/profile/hash, exact real seed commit, and idempotency key. Classic and protected-main compiled declarations are INITIALIZE refs/heads/main with REQUIRED atomicity. Durable pending state gates a new real expected-zero atomic JGit update; exact complete result and provenance are verified before one SQLite activation transaction. For protected main, typed bootstrap permission and ordinary main DENY coexist in the same immutable CompiledPolicy. Exact same-key replay returns the durable result; a mismatched replay or different later key is rejected. REQ-GOV-010..013, raw mutation integration, and full pull-request merge remain absent."
      magrathea.webExperience -> magrathea.repositoryGovernance "1. PLANNED INBOUND: adapt an exact bootstrap request; the backend use case is implemented"
      magrathea.repositoryGovernance -> magrathea.identityAccess "2. Authorize the actor for this repository; production adapter remains absent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "3. Resolve and pin the exact binding/profile/hash and reconstruct canonical typed bootstrap semantics"
      magrathea.repositoryGovernance -> magrathea.metadataStore "4. Replay an exact durable same-key result or require GOVERNANCE_BOOTSTRAP_PENDING for a new attempt"
      magrathea.repositoryGovernance -> magrathea.gitRepository "5. Request the compiled INITIALIZE declaration's exact refs, REQUIRED atomicity, and exact seed without family-specific branching"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "6. Apply expected-zero ReceiveCommands atomically and return the complete refs/heads snapshot"
      magrathea.repositoryGovernance -> magrathea.metadataStore "7. After exact result conformance, atomically record provenance/idempotency and change pending to writable; different later initialization and failures remain non-writable"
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
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. PLANNED: read refs, objects, and packs from the bare repository"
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
      magrathea.gitRepository -> magrathea.bareRepositoryStore "12. PLANNED: if accepted, atomically apply hosted ref updates only while expected old IDs still match"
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
      magrathea.gitRepository -> magrathea.bareRepositoryStore "8. PLANNED: re-read objects and atomically update the hosted target ref only if expected IDs still match"
      magrathea.codeReview -> magrathea.metadataStore "9. Record merged lifecycle state, durable intent completion, and immutable merge audit data" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      autoLayout lr
    }

    deployment magrathea "Production - Planned Single Node" "SingleNodeDeployment" {
      title "Deployment: Planned Single-Node MVP"
      description "The seven backend contexts are planned to be co-deployed in one Java 21/Spring Boot 4 process. REQ-GOV-008/009 acceptance uses real separate SQLite, private Governance Git, hosted bare Git, and disposable projection stores. Classic and protected-main canonical typed bootstrap survives hash/persistence/rebuild without family hardcoding; after a durable pending guard, a real seed reaches refs/heads/main through expected-zero atomic JGit update, exact result verification, and transactional SQLite provenance/activation. The protected policy still denies ordinary main mutation. Cross-store atomicity is not claimed and every failure remains non-writable. REQ-GOV-010..013, raw mutation integration, full pull-request merge, production inbound/authorization adapters, volume hardening, broader lifecycle enforcement, and frontend deployment/integration are absent. This remains a design target, not as-built infrastructure."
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
