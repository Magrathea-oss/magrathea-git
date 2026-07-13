workspace "Magrathea Git" "Designed architecture for a self-hosted Git collaboration system with bounded contexts for identity, namespace catalog, repository storage, governance, SSH transport, code review, and web experience." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software, works with repositories and nested groups, and collaborates through pull requests."
    administrator = person "Administrator" "Operates the self-hosted server and administers principals, SSH keys, memberships, groups, and repositories."
    gitClient = softwareSystem "Git Client" "External Git command-line client or compatible developer tool that speaks the Git smart protocol over SSH." "External"

    magrathea = softwareSystem "Magrathea Git" "A self-hosted Git collaboration system with namespace governance, repository policy, SSH transport, code review, and browser workflows. Generic bounded public YAML bootstrap fields participate in canonical snapshots, semantic hashes, persistence, and rebuild. Classic, Git Flow, and protected-main profiles use the same family-neutral engine. Exact binding, hash, storage capability, pending state, resulting refs, provenance, and idempotency checks precede repository writability." {
      identityAccess = container "Identity and Access" "Owns principals, SSH public keys, memberships, grants, roles, and current authorization decisions. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. The fixed SSH username 'git' is transport routing data; the accepted public key identifies the principal." "Java 21 bounded context; Spring Boot 4 integration" "Bounded Context"

      namespaceCatalog = container "Namespace Catalog" "Owns stable catalog identity, canonical path, immutable lifetime governance family, and repository write state. Creation atomically stores the catalog row and GOVERNANCE_BOOTSTRAP_PENDING before private Governance Git binding revision one. Declared bootstrap later changes only a verified pending repository to GOVERNANCE_WRITABLE in the same SQLite transaction that records successful provenance; failures leave it non-writable." "Java 21; Reactor; Xerial SQLite JDBC" "Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "Implements hierarchy/repository commands and group repository queries, creates stable repository identities and canonical paths, and provides the governed pending creation/query path without duplicating canonical-path policy." "Java 21; Reactor Mono/Flux"
        governedRepositoryCreation = component "Governed Repository Creation Use Case" "Authorizes creation through a port, resolves the exact installed family/version/semantic hash, delegates canonical catalog creation, persists immutable lifetime family with GOVERNANCE_BOOTSTRAP_PENDING before requesting authoritative binding revision one, and never marks the repository writable. The SQLite/Governance Git saga is intentionally non-atomic; failure after the SQLite commit remains pending and non-writable." "Java 21; Reactor Mono"
        repositoryGovernanceQuery = component "Repository Governance Query" "Joins canonical-path SQLite metadata with authoritative private Governance Git binding and exposes immutable lifetime family, exact version, semantic hash, binding revision, pending write state, and writable=false while rejecting family conflict." "Java 21; Reactor Mono"
        governanceAuthorityPorts = component "Installed Profile and Binding Authority Ports" "Resolves an exact installed profile and creates or resolves an exact immutable repository binding without exposing Governance Git mechanics." "Java interfaces; Reactor Mono"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "Defines hierarchy/repository writes plus atomic same-SQLite creation of the catalog row and governed pending metadata." "Java interface; Reactor Mono"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "Defines repository listing and canonical-path lookup of governed lifetime/write-state metadata." "Java interface; Reactor Flux/Mono"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "Implements command/query ports against one real SQLite database. Governed creation commits catalog and governance metadata in one local transaction; a CHECK constraint permits only GOVERNANCE_BOOTSTRAP_PENDING and a trigger protects lifetime-family immutability. Every blocking JDBC unit runs on a dedicated namespace-catalog bounded-elastic Scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler"
      }

      gitRepository = container "Git Repository Service" "Owns hosted Git objects and refs, repository bootstrap, upload-pack and receive-pack execution, repository queries, diffs, and conditional ref mutation. Exact bootstrap reports concrete atomic-ref transaction capability before mutation, applies declared refs with expected-zero commands in one atomic batch only when supported, rejects unexpected pre-existing refs, verifies the complete ref snapshot, and isolates blocking Git/filesystem work on a dedicated bounded-elastic scheduler." "Java 21; Reactor; JGit 7.3.0.202506031305-r" "Bounded Context" {
        hostedRepositoryBootstrapPort = component "Hosted Repository Bootstrap Port" "Profile-family-neutral task boundary that reports concrete repository atomic-ref transaction capability before mutation and performs exact compare-and-set initialization from a typed declaration and exact seed commit." "Java interface; Reactor Mono"
        localBareHostedRepositoryBootstrapAdapter = component "Local Bare Hosted Repository Bootstrap Adapter" "Creates or opens a real repository-format-v1 reftable-backed local bare repository, reports RefDatabase.performsAtomicTransactions(), rechecks that capability before mutation, creates a real deterministic seed commit, applies expected-zero ReceiveCommands with BatchRefUpdate atomic=true, rejects unexpected pre-existing refs, and verifies the complete ref result. Blocking work runs on a dedicated hosted-repository-git bounded-elastic scheduler." "JGit 7.3.0.202506031305-r; reftable; filesystem; Reactor bounded-elastic Scheduler"
      }

      repositoryGovernance = container "Repository Governance" "Owns immutable policy profiles, repository bindings, strict policy compilation, deterministic evaluation, governance authority, mutable non-enforcing profile-authoring drafts, and disposable projections. Immutable published source/version/hash and current bindings remain authoritative in private Governance Git; current customization authorization and draft lineage, edited YAML, publication intent, and DRAFT/PUBLISHED state live in SQLite. The public YAML schema accepts a bounded bootstrap declaration containing operation, exact refs, and atomicity. CompiledPolicy canonicalizes declarations into the snapshot and semantic hash and fails closed on incomplete, conflicting, or non-atomic facts. Customization publication delegates to the strict immutable publication path and never changes the current binding. The family-neutral bootstrap path pins the exact binding, profile, and hash; preflights declared atomicity against reported storage capability before ref mutation; requires durable pending state; verifies the complete result; persists idempotency and provenance; and activates writability only after verification." "Java 21; Reactor; SnakeYAML Engine 3.0.1; JGit 7.3.0.202506031305-r; Xerial SQLite JDBC" "Bounded Context,Accepted Direction" {
        initialProfileCatalog = component "Initial Profile Catalog" "ViewInitialProfileCatalogUseCase returns an immutable catalog in the fixed order magrathea:git-flow 1.0.0, magrathea:protected-main-via-pr 1.0.0, and magrathea:classic 1.0.0. Every entry is selected=false and exposes identity and semantic hash from its compiled snapshot. This does not bind a profile to a repository." "Java 21 records; Reactor Flux/Mono"
        bundledPolicyProfileLoader = component "Classpath Bundled Policy Profile Loader" "Loads three bundled English YAML 1.0.0 resources sequentially in catalog order on a dedicated governance-bundled-policy bounded-elastic scheduler. Each artifact must pass the existing public PolicyYamlValidator/StrictPolicyYamlValidator normalization and CompiledPolicy/SemanticPolicyHash path, match its descriptor identity, and share the fixed schema/compiler identities. The Git Flow artifact declares INITIALIZE for exact refs/heads/main and refs/heads/develop with REQUIRED atomicity; the bundled artifacts remain bounded baselines rather than broader lifecycle enforcement." "Java 21; Reactor bounded-elastic Scheduler; classpath YAML resources"
        profileSelection = component "Profile Selection" "Immutable Java 21 record preserving the exact profile family, version, and semantic hash supplied at repository creation." "Java 21 record"
        semanticPolicyHash = component "Semantic Policy Hash" "Computes deterministic SHA-256 from lexical-key-ordered normalized fields with length-delimited UTF-8 framing. CompiledPolicy supplies canonical exact rules, optional canonical bootstrap operation/atomicity/exact refs, and fixed schema/compiler identities." "Java 21; JDK SHA-256, UTF-8, big-endian framing"
        publicPolicyAuthoringService = component "Public Policy Authoring Service" "Validates a candidate before sequencing profile publication and binding. A rejected candidate returns the validator's stable sanitized diagnostic and makes zero calls to both side-effect ports. It is separate from the REQ-GOV-004 explicit-version publication use case." "Java 21; Reactor Mono"
        publishProfileVersionUseCase = component "Publish Profile Version Use Case" "Validates the strict candidate, requires YAML identity to match the command's explicit family and new version, uses the domain-compiled snapshot semantic hash, persists canonical compiled fields, and delegates one immutable CAS-backed publication." "Java 21; Reactor Mono"
        profileCustomizationUseCases = component "Profile Customization Use Cases" "Starts replay-safe non-enforcing drafts only after current authorization, exact current-binding resolution, and immutable source/version/hash/revision resolution. A stable draft ID preserves lineage. Publication durably prepares edited YAML and an explicit unused target identity/version, delegates the existing strict Publish Profile Version path to create a new semantic hash, marks the draft PUBLISHED, and never writes a repository binding. The same-family path therefore creates a new immutable version/hash without replacing its lineage source." "Java 21; Reactor Mono"
        sqliteProfileCustomizationStore = component "SQLite Profile Customization Store" "Implements current profile-author authorization and mutable draft persistence. Draft rows retain stable ID, repository/author, immutable lineage family/version/hash/source revision, original and edited YAML, idempotency and publication intent, DRAFT/PUBLISHED status, and an enforced non-enforcing invariant. Blocking JDBC runs on a dedicated governance-customization-sqlite bounded-elastic scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler"
        strictPolicyYamlValidator = component "Strict Policy YAML Validator" "The public SnakeYAML Engine entry point uses strict settings and a closed vocabulary, accepts exact matcher shorthand/mappings and a bounded bootstrap mapping with operation, exact refs, and atomicity, and compiles all semantics through CompiledPolicy. Unsafe, malformed, incomplete, and unsupported candidates fail closed. Blocking parsing runs on a dedicated governance-yaml bounded-elastic scheduler." "SnakeYAML Engine 3.0.1; dedicated Reactor bounded-elastic Scheduler"
        profileVersionPublicationPort = component "Rejection-Safety Publication Port" "Publication is sequenced only after validation and receives zero calls on the validated rejection path. This boundary is distinct from immutable profile persistence ports." "Java interface; Reactor Mono"
        activeProfileBindingPort = component "Rejection-Safety Binding Port" "Binding follows successful validation/publication and receives zero calls on the validated rejection path. This boundary is distinct from initial-binding persistence ports." "Java interface; Reactor Mono"
        rebuildGovernanceProjectionsUseCase = component "Rebuild Governance Projections Use Case" "Loads the complete authoritative profile and binding revision set after restart, orders it deterministically, verifies supported governance-authority-v1 and normalized-policy-v1 markers, reconstructs CompiledPolicy from canonical persisted fields and recomputes its semantic hash, requires unique profile identities, contiguous binding revisions, and exact profile/hash bindings, and only then requests complete disposable projection replacement." "Java 21; Reactor Mono"
        governanceProjectionRebuildPorts = component "Governance Projection Rebuild Ports" "LoadGovernanceAuthorityForProjectionRebuildPort separates complete private-authority enumeration from orchestration; ReplaceDisposableGovernanceProjectionsPort and ResolveDisposableGovernanceProjectionPort separate atomic replacement and query-visible projected reads from filesystem mechanics." "Java interfaces; Reactor Mono"
        policyCompilerEvaluator = component "Bounded Exact Policy Compiler and Evaluator" "CompiledPolicy canonicalizes exact rules and the optional typed bootstrap declaration into one semantic snapshot/hash. Bootstrap conformance requires the declared operation, exactly the declared refs, unborn expected objects, one exact seed result, and required atomic execution; missing, extra, conflicting, wrong-operation, and non-atomic candidates fail closed. Typed bootstrap and ordinary mutation evaluation remain distinct semantics of the same immutable policy: protected main initializes once from expected zero while its ordinary exact rule remains DENY. Ordinary exact rules retain deny precedence and fail-closed no-match behavior." "Pure Java 21 domain component"
        initializeGovernedRepositoryUseCase = component "Initialize Governed Repository Use Case" "Authorizes, resolves and pins the exact active binding/profile/hash, decodes persisted compiled fields, preflights the declaration's atomicity against reported hosted-storage capability before the pending guard and any ref mutation, delegates the compiled declaration's one typed initialization, checks exact resulting snapshot conformance, and requests activation only after verification. Same-key exact-request retries replay safely; mismatched replay and different-key later initialization are rejected. Unsupported required capability fails closed before initialization, preserves non-writability, and never dispatches to a fallback profile or policy-disabled path." "Java 21; Reactor Mono"
        bootstrapProvenancePort = component "Bootstrap Provenance and Activation Port" "Durable lookup by repository/idempotency key, pending-state guard, verified provenance plus activation in one transaction, and failure evidence without writability." "Java interface; Reactor Mono"
        sqliteBootstrapProvenanceStore = component "SQLite Bootstrap Provenance Store" "Requires durable GOVERNANCE_BOOTSTRAP_PENDING before a new attempt and stores repository, actor, binding identity, seed, resulting refs, idempotency key, and outcome. A successful transaction records VERIFIED_WRITABLE and changes pending metadata to GOVERNANCE_WRITABLE; exact same-key replay returns the durable result, while a different later key cannot pass the pending guard; failed outcomes preserve non-writability. Blocking JDBC runs on a dedicated bounded-elastic scheduler." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler"
        workflowProfileRepositoryPort = component "Immutable Profile Version Ports" "PublishImmutableProfileVersionPort and ResolvePublishedProfileVersionPort expose explicit immutable family/version/source/hash persistence without leaking Git refs, trees, commits, or object IDs." "Java interfaces; Reactor Mono"
        workflowBindingRepositoryPort = component "Initial Binding Revision Ports" "CreateInitialRepositoryProfileBindingPort and ResolveCurrentRepositoryProfileBindingPort persist and resolve binding revision one, pin exact family/version/hash, and reject rebinding." "Java interfaces; Reactor Mono"
        localGitGovernanceStoreAdapter = component "Local Bare Governance Git Store" "Creates or opens one private local bare repository and stores immutable profile source/manifests with canonical compiled exact-rule fields and compatibility metadata plus exact hash and binding revision manifests, preserves commit history, resolves the introducing revision for an exact customization source, rejects overwrite/rebinding, and updates refs with expected-old-object compare-and-set. For rebuild it deterministically enumerates authoritative profile and binding manifests and rejects path/record identity inconsistencies. All JGit/filesystem calls run on a dedicated governance-git bounded-elastic scheduler." "JGit 7.3.0.202506031305-r; filesystem; dedicated Reactor bounded-elastic Scheduler"
        policyProjections = component "Local Filesystem Governance Projection Store" "Writes deterministically ordered disposable profile snapshots, binding revision/current views, and a reproducible manifest to a staging generation, then replaces the complete projection directory with move-and-rollback handling. Reads and replacement run on a dedicated governance-projection bounded-elastic scheduler. The projections can be deleted and rebuilt from private Governance Git authority; they are not authority." "Local filesystem; dedicated Reactor bounded-elastic Scheduler"
      }

      sshTransport = container "SSH Transport" "Embedded restricted SSH endpoint. Accepts public-key authentication for the fixed username 'git', permits only upload-pack and receive-pack exec requests, and delegates identity, canonical path resolution, authorization, and Git execution. Embedded SSH library and port topology remain to be selected." "Java 21 embedded SSH endpoint; library TBD" "Bounded Context"

      codeReview = container "Code Review" "Owns pull request identity and lifecycle, discussion/review state, observed source and target tips, mergeability, policy orchestration, and merge audit. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. Git remains authoritative for branches and commits." "Java 21 bounded context; Spring Boot 4 integration" "Bounded Context"

      browserFrontend = container "Browser Frontend" "Provides an original GitHub-familiar application shell and repository Policy route. It makes no default profile selection, preserves immutable profile identity view contracts, invalidates previews when relevant revisions change, renders explicit loading/unavailable/empty states, and depends on injectable browser ports." "React 19.2.7; TypeScript 6.0.2; Vite 8.1.4; independently built static assets" {
        frontendShell = component "Application Shell and Routes" "Original GitHub-familiar navigation and route boundaries preserve group and repository context and expose the Policy route while data access remains behind browser ports." "React 19.2.7; React Router 7.18.1; TypeScript 6.0.2"
        repositoryPolicyUi = component "Repository Policy UI" "Renders the profile catalog, exact identity summary, preview panel, and honest loading, unavailable, and empty states." "React 19.2.7; accessible TypeScript components"
        repositoryPolicyState = component "Repository Policy State and Contracts" "Immutable view contracts preserve exact family/version/semantic-hash identity, selection starts unselected, exact catalog matching is required, local preview requests bind nothing, and revision changes mark preview state stale." "TypeScript 6.0.2 immutable contracts and pure functions"
        repositoryPolicyPorts = component "Repository Policy Browser Ports" "Injectable catalog, preview, command, and history boundaries isolate browser adapters from UI state and components." "TypeScript interfaces"
      }

      webExperience = container "Web Experience BFF" "Reactive web/API orchestration for repositories, trees, commits, diffs, nested groups, SSH-key management, pull requests, and governance. It delegates authorization to Identity and Access. It exposes authenticated backend APIs through browser adapters and remains independent of static frontend packaging." "Spring Boot 4 reactive web orchestration; Java 21" "Bounded Context"

      metadataStore = container "SQLite Metadata Database" "Stores catalog rows, identities, permissions, pull requests, audit records, immutable lifetime governance family, pending/writable state, durable bootstrap provenance/idempotency, current profile-customization author authorization, and mutable non-enforcing customization drafts with lineage, edited YAML, publication intent, and DRAFT/PUBLISHED state. Governed creation starts pending. Only a transaction that stores VERIFIED_WRITABLE provenance may activate GOVERNANCE_WRITABLE; FAILED_CLOSED evidence leaves pending state unchanged. Immutable published profiles and current bindings remain in private Governance Git. The stores cannot share one atomic transaction." "SQLite via synchronous Xerial JDBC; WAL-backed durable volume" "Database"

      governanceGitStore = container "Private Governance Git Store" "An application-owned local bare Git repository authoritative for immutable profile sources, versions, semantic hashes, source-introducing revisions, canonical compiled fields, compatibility metadata, and current repository binding revisions. JGit commits preserve history and ref updates use expected-old-object compare-and-set. Mutable customization drafts cannot enforce and do not replace this authority. Complete profile and binding records are enumerated after restart, compiled policies are reconstructed and verified, and disposable projections are replaced deterministically. It is internal infrastructure, not hosted repository storage, and has no tenant-facing clone or service route." "Private local bare Git repository; JGit 7.3.0.202506031305-r; filesystem" "Database"

      bareRepositoryStore = container "Hosted Bare-Repository Storage" "Stores repository-format-v1 reftable-backed hosted bare repositories, Git objects, and refs on a durable filesystem volume. Repository directories derive from stable repository identity; storage access is mediated by the Git Repository Service." "Local filesystem; JGit reftable-backed bare repository" "Database"
    }

    collaborator -> magrathea.browserFrontend.frontendShell "Navigates the application shell and repository Policy experience" "Browser interaction"
    collaborator -> magrathea.webExperience "Submits browser requests through the backend presentation context" "HTTPS"
    collaborator -> gitClient "Runs clone, fetch, and push commands"
    gitClient -> magrathea.sshTransport "Clones, fetches, and pushes using the fixed SSH username 'git'" "Git smart protocol over SSH"
    administrator -> magrathea.browserFrontend.frontendShell "Navigates the administration experience" "Browser interaction"
    administrator -> magrathea.webExperience "Administers identities, SSH keys, memberships, groups, and repositories through backend APIs" "HTTPS"

    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyUi "Routes repository Policy navigation while retaining repository context"
    magrathea.browserFrontend.repositoryPolicyUi -> magrathea.browserFrontend.repositoryPolicyState "Uses immutable identity, selection, preview, and honest view-state contracts"
    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyPorts "Injects the optional catalog boundary into the Policy route; absence is rendered honestly"
    magrathea.browserFrontend.repositoryPolicyPorts -> magrathea.webExperience "Calls authenticated backend APIs through a browser adapter" "Protocol not selected"

    magrathea.webExperience -> magrathea.identityAccess "Authenticates web sessions and requests authorization decisions" "In-process application port initially"
    magrathea.webExperience -> magrathea.namespaceCatalog "Uses group hierarchy, canonical repository routes, and catalog lifecycle use cases" "In-process application port initially"
    magrathea.webExperience -> magrathea.gitRepository "Queries refs, commits, trees, blobs, and diffs through bounded blocking adapters" "In-process application port initially"
    magrathea.webExperience -> magrathea.repositoryGovernance "Uses the repository Policy panel to list exact profiles, preview and explain policies, submit authorized governance commands, and inspect conformance and history" "In-process application port initially"
    magrathea.webExperience -> magrathea.codeReview "Uses pull request, discussion, review, and merge use cases" "In-process application port initially"

    magrathea.sshTransport -> magrathea.identityAccess "Maps an accepted public key to a principal and requests current repository/ref authorization" "In-process application port initially"
    magrathea.sshTransport -> magrathea.namespaceCatalog "Resolves a validated canonical namespace/repository path to stable repository identity" "In-process application port initially"
    magrathea.sshTransport -> magrathea.gitRepository "Dispatches authorized upload-pack or receive-pack sessions without invoking a shell" "Git service application port and byte streams"
    magrathea.gitRepository -> magrathea.identityAccess "Reauthorizes current permission for each proposed ref mutation at execution time, and reports the outcome for audit" "In-process application port initially"

    magrathea.namespaceCatalog -> magrathea.gitRepository "Requests hosted bare-repository provisioning and general Git operations through application ports; governed bootstrap uses the narrower Repository Governance path" "In-process application ports"
    magrathea.namespaceCatalog -> magrathea.repositoryGovernance "During governed creation resolves the exact installed profile and creates binding revision one; later family-neutral bootstrap verifies declared hosted initialization before activating SQLite writability" "In-process application ports"
    magrathea.gitRepository -> magrathea.repositoryGovernance "Requests deterministic policy decisions for complete Magrathea-mediated ref command sets using an exact binding revision/hash and current ref/object facts" "In-process application port initially"
    magrathea.codeReview -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations at execution time" "In-process application port initially"
    magrathea.codeReview -> magrathea.namespaceCatalog "Resolves stable source and target repository identities and lifecycle state" "In-process application port initially"
    magrathea.codeReview -> magrathea.gitRepository "Reads tips and diffs and requests a conditional merge/ref update using expected object IDs" "In-process application port initially"
    magrathea.codeReview -> magrathea.repositoryGovernance "Requests an execution-time decision for an exact pull-request or lifecycle mutation using current approval, check, actor, binding, and ref facts" "In-process application port initially"
    magrathea.repositoryGovernance -> magrathea.identityAccess "Requests identity/access decisions and platform capability facts for governance commands; dedicated SQLite state supplies current profile-customization author grants, and policy YAML cannot invent principals or bypass authorization" "In-process application port initially"

    magrathea.identityAccess -> magrathea.metadataStore "Uses replaceable command-repository and authorization-query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.identityAccess "Requests repository-creation authorization through a dedicated port" "Reactor Mono; adapter not selected"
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
    magrathea.codeReview -> magrathea.metadataStore "Uses replaceable pull-request command and purpose-specific query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
    magrathea.repositoryGovernance.initialProfileCatalog -> magrathea.repositoryGovernance.bundledPolicyProfileLoader "Loads the immutable initially unselected catalog in its fixed descriptor order" "Reactor Flux/Mono"
    magrathea.repositoryGovernance.bundledPolicyProfileLoader -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Passes every bundled YAML artifact through the existing public strict validation and normalization path" "Reactor Mono; classpath read on dedicated governance-bundled-policy Scheduler, blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates untrusted policy YAML before any publication or binding side effect" "Reactor Mono; blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Invokes only after validation passes; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.activeProfileBindingPort "Invokes only after validation and publication pass; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Strictly validates exact identity and obtains one domain-compiled canonical snapshot" "Reactor Mono; blocking parse on dedicated governance-yaml Scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.sqliteProfileCustomizationStore "Reauthorizes against current author grants and durably starts, resolves, prepares, and completes non-enforcing drafts" "Reactor Mono; blocking JDBC on dedicated governance-customization-sqlite Scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves the exact current binding as immutable lineage input; never creates or changes a binding" "Reactor Mono"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Resolves the exact immutable published source, semantic hash, and source-introducing revision" "Reactor Mono; JGit/filesystem on dedicated governance-git Scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.publishProfileVersionUseCase "Delegates prepared edited YAML with an explicit unused identity/version through strict CompiledPolicy publication, then marks only the draft PUBLISHED" "Reactor Mono"
    magrathea.repositoryGovernance.sqliteProfileCustomizationStore -> magrathea.metadataStore "Stores current customization authorization and mutable non-enforcing draft lineage, edited YAML, publication intent/hash, and DRAFT/PUBLISHED state" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
    magrathea.repositoryGovernance.strictPolicyYamlValidator -> magrathea.repositoryGovernance.policyCompilerEvaluator "Compiles exact branch scalar shorthand and branch/path mappings through the same bounded domain engine" "In-process Java call"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.semanticPolicyHash "Hashes canonical exact rules with fixed schema and compiler identities" "In-process Java call"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Publishes one explicit immutable family/version/source/hash with canonical compiled rules and optional bootstrap declaration after validation" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.identityAccess "Requests bootstrap authorization through a dedicated port" "Synchronous authorization port"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves and pins the exact repository binding revision, family, version, and semantic hash" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves the exact immutable profile and reconstructs its complete compiled snapshot" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires ordinary-rule allowance and verifies the complete expected-unborn-to-seed bootstrap snapshot" "In-process Java call"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Preflights concrete atomic-ref transaction capability, then requests typed initialization with exact refs, required atomicity, and exact seed commit only when supported" "Reactor Mono"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Implements capability reporting, capability recheck, exact expected-zero atomic initialization, and complete ref snapshot evidence"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.bareRepositoryStore "Creates the reftable-backed repository and real seed commit, atomically creates declared refs, and reads the complete refs snapshot" "JGit/filesystem on dedicated hosted-repository-git Scheduler"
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
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves immutable profiles for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves exact active binding revisions for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "Consumes verified projected profile and binding views while treating private Governance Git as authority"
    magrathea.repositoryGovernance -> magrathea.metadataStore "Stores mutable non-enforcing customization authoring/authorization state and records durable intent/outbox and security/policy-decision audit separately from bootstrap provenance and authoritative profile/binding history" "Synchronous JDBC on a dedicated bounded database scheduler"

    deploymentEnvironment "Production - Single Node" {
      deploymentNode "Single Application Host" "One operator-managed node hosts the application process and durable volumes; bounded contexts remain separable despite co-deployment." "Server operating system TBD" {
        deploymentNode "Magrathea Git Application Process" "One executable Spring Boot process co-deploys the seven backend contexts. Separate dedicated bounded-elastic schedulers isolate hosted JGit, governance JGit, YAML parsing, projections, customization JDBC, catalog JDBC, and provenance JDBC. Co-deployment is an optimization, not a merger of bounded-context ownership." "Java 21 JVM; Spring Boot 4 target; Reactor dedicated bounded-elastic schedulers" {
          containerInstance magrathea.identityAccess
          containerInstance magrathea.namespaceCatalog
          containerInstance magrathea.gitRepository
          containerInstance magrathea.repositoryGovernance
          containerInstance magrathea.sshTransport
          containerInstance magrathea.codeReview
          containerInstance magrathea.webExperience
        }

        deploymentNode "Durable Metadata Volume" "Contains the SQLite database for catalog identity, canonical paths, immutable lifetime governance family, pending/writable state, permissions, collaboration metadata, audit, durable bootstrap provenance/idempotency, current customization author grants, and mutable non-enforcing customization drafts. Verified provenance and activation share one SQLite transaction; immutable published profiles and current bindings remain in separate private Governance Git." "Local durable filesystem/volume; SQLite database, WAL, and SHM files" {
          containerInstance magrathea.metadataStore
        }

        deploymentNode "Private Governance Volume" "Contains the application-owned bare Governance Git repository, including canonical compiled policy fields. The volume is private, non-hosted, non-cataloged, and protected by restrictive filesystem ownership and path handling." "Private filesystem/volume; bare Git repository" "Accepted Direction" {
          containerInstance magrathea.governanceGitStore
        }

        deploymentNode "Durable Hosted Repository Volume" "Contains tenant hosted repository-format-v1 reftable-backed bare Git repositories and their objects and refs. Filesystem hardening, backup/restore, capacity management, and fencing protect repository integrity." "Durable filesystem/volume; JGit reftable-backed bare repositories" {
          containerInstance magrathea.bareRepositoryStore
        }
      }
    }
  }

  views {
    systemContext magrathea "SystemContext" {
      title "C1 System Context: Magrathea Git"
      description "Magrathea Git is a self-hosted Git collaboration system used by collaborators and administrators through browser workflows and by Git clients through the smart protocol over SSH. Internal containers are intentionally hidden."
      include collaborator
      include administrator
      include gitClient
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Magrathea Git"
      description "Bounded contexts separate identity and access, namespace catalog, Git repository operations, repository governance, SSH transport, code review, and web orchestration. Browser presentation, SQLite application metadata, private governance authority, and hosted repository storage have explicit boundaries. Repository bootstrap spans governance orchestration, Git ref creation, and transactional provenance without claiming cross-store atomicity."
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
      description "Governed creation stores canonical identity, immutable lifetime governance family, and GOVERNANCE_BOOTSTRAP_PENDING before binding revision one. Bootstrap provenance requires pending state and changes metadata to GOVERNANCE_WRITABLE only in the same SQLite transaction as VERIFIED_WRITABLE provenance. Git stores remain separate; failed bootstrap leaves the repository pending."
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
      title "C3 Browser Frontend: Shell and Repository Policy"
      description "The React/TypeScript frontend provides an original GitHub-familiar shell, repository Policy route, UI components, immutable state contracts, deliberate no-default selection, revision-based stale-preview handling, explicit loading/unavailable/empty states, and injectable browser ports."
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
      title "C3 Git Repository Service: Capability-Checked Declared Bootstrap"
      description "The Git Repository Service owns hosted repository provisioning and operations. Its profile-family-neutral bootstrap boundary reports concrete atomic-ref transaction capability before mutation. The adapter creates a repository-format-v1 reftable-backed repository and deterministic seed commit, rechecks capability, applies the compiled declaration's exact refs with expected-zero commands in one atomic batch, rejects unexpected pre-existing refs, and verifies the complete ref snapshot."
      include magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase
      include magrathea.gitRepository.hostedRepositoryBootstrapPort
      include magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "RepositoryGovernanceComponents" {
      title "C3 Repository Governance: Exact Binding, Catalog, Publication, Compilation, and Rebuild"
      description "Repository Governance keeps immutable published source/version/hash and current bindings authoritative in private Governance Git while SQLite holds current customization authorization and mutable non-enforcing draft lineage, edited YAML, publication intent, and DRAFT/PUBLISHED state. Customization publication delegates to strict CompiledPolicy immutable publication and does not rebind. Exact binding, storage-capability preflight, and fail-closed evaluation are shared across profile families; typed bootstrap and ordinary mutation remain distinct semantics of the same immutable policy."
      include magrathea.repositoryGovernance.initialProfileCatalog
      include magrathea.repositoryGovernance.bundledPolicyProfileLoader
      include magrathea.repositoryGovernance.profileSelection
      include magrathea.repositoryGovernance.semanticPolicyHash
      include magrathea.repositoryGovernance.publicPolicyAuthoringService
      include magrathea.repositoryGovernance.publishProfileVersionUseCase
      include magrathea.repositoryGovernance.profileCustomizationUseCases
      include magrathea.repositoryGovernance.sqliteProfileCustomizationStore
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
      title "Runtime: Capability-Checked Verified Repository Bootstrap"
      description "A family-neutral request pins actor, repository, exact binding/profile/hash, seed commit, and idempotency key. For a new attempt, concrete storage capability is checked before the pending-state guard and any hosted ref mutation. Required atomicity without support fails closed with no ref creation, activation, or profile/policy fallback. Otherwise the pending state gates an expected-zero atomic Git update, and complete result plus provenance are verified before one SQLite activation transaction. Exact same-key replay returns the durable result; mismatched replay or a different later key is rejected."
      magrathea.webExperience -> magrathea.repositoryGovernance "1. Adapt an exact bootstrap request"
      magrathea.repositoryGovernance -> magrathea.identityAccess "2. Authorize the actor for this repository"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "3. Resolve and pin the exact binding/profile/hash and reconstruct canonical typed bootstrap semantics"
      magrathea.repositoryGovernance -> magrathea.metadataStore "4. Replay an exact durable same-key result or continue with a new attempt"
      magrathea.repositoryGovernance -> magrathea.gitRepository "5. Inspect concrete hosted repository capabilities; fail closed if required atomic ref transactions cannot be guaranteed"
      magrathea.repositoryGovernance -> magrathea.metadataStore "6. Require GOVERNANCE_BOOTSTRAP_PENDING before ref mutation"
      magrathea.repositoryGovernance -> magrathea.gitRepository "7. Request the compiled INITIALIZE declaration's exact refs, REQUIRED atomicity, and exact seed without family-specific branching"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "8. Recheck capability, apply expected-zero ReceiveCommands atomically on reftable storage, and return the complete refs snapshot"
      magrathea.repositoryGovernance -> magrathea.metadataStore "9. After exact result conformance, atomically record provenance/idempotency and change pending to writable; different later initialization and failures remain non-writable"
      autoLayout lr
    }

    dynamic magrathea "SshFetch" {
      title "Runtime: SSH Fetch / Clone"
      description "SSH Transport validates the fixed username and strict upload-pack command without a shell; key identity, canonical repository resolution, and read authorization precede ref advertisement or object transfer."
      collaborator -> gitClient "1. Run clone or fetch"
      gitClient -> magrathea.sshTransport "2. Connect as 'git' and request git-upload-pack for a repository path" "Git smart protocol over SSH"
      magrathea.sshTransport -> magrathea.identityAccess "3. Authenticate the public key and map it to a principal" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "4. Read active key and principal data through a purpose-specific query port" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
      magrathea.sshTransport -> magrathea.namespaceCatalog "5. Parse the allowlisted command and resolve a canonical path to repository identity" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and repository catalog data through a purpose-specific query port" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize repository discovery/read for the current principal" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start the authorized upload-pack session on bounded blocking resources" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. Read refs, objects, and packs from the bare repository"
      autoLayout lr
    }

    dynamic magrathea "SshPush" {
      title "Runtime: SSH Push"
      description "SSH Transport validates the fixed username and strict receive-pack command without a shell. Starting receive-pack does not authorize a ref change. Git Repository Service validates quarantined objects and complete proposed commands, reauthorizes, pins the exact active binding revision/hash, and requests a deterministic Repository Governance decision using current facts. Missing, stale, corrupt, or inconsistent policy facts fail closed; accepted updates still require expected-old-ID and atomic ref checks, outcome audit, and reconciliation."
      collaborator -> gitClient "1. Run push"
      gitClient -> magrathea.sshTransport "2. Connect as 'git' and request git-receive-pack for a repository path" "Git smart protocol over SSH"
      magrathea.sshTransport -> magrathea.identityAccess "3. Authenticate the public key and map it to a principal" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "4. Read active key and principal data through a purpose-specific query port" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
      magrathea.sshTransport -> magrathea.namespaceCatalog "5. Parse the allowlisted command and resolve a canonical path to stable hosted-repository identity" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and hosted-repository catalog data through a purpose-specific query port" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize starting receive-pack for the current principal and repository" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start receive-pack processing on bounded blocking resources; ref updates remain unauthorized" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.identityAccess "9. Reauthorize current permission and load actor capability facts for the proposed mutation" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "10. Read current grants and authorization inputs through purpose-specific query ports" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
      magrathea.gitRepository -> magrathea.repositoryGovernance "11. Evaluate the complete validated command set against the exact active binding revision/hash and current ref/object facts" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "12. If accepted, atomically apply hosted ref updates only while expected old IDs still match"
      magrathea.gitRepository -> magrathea.repositoryGovernance "13. Report the mutation outcome for policy-decision audit and reconciliation" "In-process application port initially"
      magrathea.repositoryGovernance -> magrathea.metadataStore "14. Record durable policy-decision audit and cross-store intent outcome separately from Governance Git history" "Synchronous JDBC on a dedicated bounded database scheduler"
      autoLayout lr
    }

    dynamic magrathea "PullRequestMerge" {
      title "Runtime: Pull Request Merge"
      description "Code Review reloads exact pull-request, approval, check, actor, binding, and tip facts. Repository Governance evaluates the same immutable compiled policy used for receive-pack, and Git Repository Service applies the resulting conditional mutation only with matching expected object IDs. SQLite, Governance Git, hosted Git storage, and audit cannot share one atomic transaction, so durable intent, idempotency, and reconciliation are required."
      collaborator -> magrathea.webExperience "1. Request merge from the pull request page" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview "2. Invoke the merge pull request use case for the authenticated principal" "In-process application port initially"
      magrathea.codeReview -> magrathea.metadataStore "3. Reload pull request lifecycle, exact source/target tips, approvals, checks, and durable intent state" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
      magrathea.codeReview -> magrathea.identityAccess "4. Reauthorize pull request merge and target-ref mutation at execution time" "In-process application port initially"
      magrathea.codeReview -> magrathea.namespaceCatalog "5. Resolve stable source and target hosted-repository identities and current lifecycle state" "In-process application port initially"
      magrathea.codeReview -> magrathea.repositoryGovernance "6. Evaluate the exact server-mediated merge proposal against the active binding revision/hash and current gate, actor, and ref facts" "In-process application port initially"
      magrathea.codeReview -> magrathea.gitRepository "7. Request only the accepted conditional merge/ref proposal using exact expected object IDs" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "8. Re-read objects and atomically update the hosted target ref only if expected IDs still match"
      magrathea.codeReview -> magrathea.metadataStore "9. Record merged lifecycle state, durable intent completion, and immutable merge audit data" "Synchronous Xerial JDBC on a dedicated bounded database scheduler"
      autoLayout lr
    }

    deployment magrathea "Production - Single Node" "SingleNodeDeployment" {
      title "Deployment: Single-Node MVP"
      description "Seven backend bounded contexts are co-deployed in one Java 21/Spring Boot 4 process while retaining separate ownership. SQLite metadata, private Governance Git, reftable-backed hosted bare Git, and disposable projections use distinct stores. SQLite customization authoring is mutable and non-enforcing; immutable profiles and current bindings remain authoritative in private Governance Git. Dedicated bounded-elastic schedulers isolate blocking JDBC, JGit, filesystem, and YAML work. Required hosted-ref atomicity is capability-checked before mutation. Cross-store atomicity is not claimed; repository activation follows verified Git mutation and transactional SQLite provenance."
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
