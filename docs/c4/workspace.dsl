workspace "Magrathea Git" "Designed self-hosted Git collaboration across identity, catalog, Git storage, governance, SSH, review, web, and external integration boundaries." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software and collaborates through repositories, groups, and pull requests."
    administrator = person "Administrator" "Operates the server and administers identities, access, groups, and repositories."
    installationOperator = person "Installation Operator" "Controls the local operating-system account and performs stopped-service installation operations."
    gitClient = softwareSystem "Git Client" "External developer tool that uses the Git smart protocol over SSH." "External"
    apiClient = softwareSystem "API Client" "External command-line or integration client that presents bearer credentials to the HTTP API." "External"
    oidcIssuer = softwareSystem "OIDC Issuer" "External identity authority that issues RFC 9068 access tokens and publishes trusted HTTPS discovery metadata and JWKS." "External,Trust Boundary"
    ciSystem = softwareSystem "Jenkins-like CI System" "External CI authority that owns scheduling, orchestration, agents, build execution, and logs; Magrathea integrates without running jobs." "External,Planned,Trust Boundary"
    artifactService = softwareSystem "Nexus-like Artifact Service" "External artifact authority that owns package, artifact, and container protocols, stored bytes, and retention; Magrathea stores only correlations and links." "External,Planned,Trust Boundary"

    magrathea = softwareSystem "Magrathea Git" "Self-hosted Git collaboration with governed repositories, restricted SSH, code review, browser workflows, and external CI and artifact integration." {
      identityAccess = container "Identity and Access" "Owns immutable principals, credentials, login limits, SSH-key mappings, roles, current grants, tokens, authentication, and authorization decisions." "Java 21 bounded context; Spring Boot 4 integration" "Bounded Context" {
        localCredentialExchangeService = component "Local Credential Exchange Service" "Orchestrates exact-pair admission, credential verification, durable failure state, and local access-token issuance." "Java 21; Reactor Mono"
        localCredentialExchangeRepositoryPort = component "Local Credential Exchange Repository Port" "Defines exact username lookup and durable exact-pair limiter operations." "Java interface; Reactor Mono"
        localCredentialVerificationPort = component "Local Credential Verification Port" "Defines stored-PHC and cost-matched dummy credential verification." "Java interface; Reactor Mono"
        localAccessTokenIssuingPort = component "Local Access Token Issuing Port" "Defines installation-scoped signed access-token issuance." "Java interface; Reactor Mono"
        localBearerAuthenticationManager = component "Local Bearer Authentication Manager" "Coordinates strict local token validation and durable principal resolution before creating authority-free authentication." "Spring Security reactive resource server; Reactor Mono"
        localAccessTokenValidator = component "Strict Local Access-Token Validator" "Validates current-key ES256 tokens against the exact local header, claim, identity, time, lifetime, and no-grant profile." "Nimbus JOSE + JWT; bounded Reactor scheduler"
        localBearerPrincipalResolutionService = component "Local Bearer Principal Resolution Service" "Resolves each validated subject to the current durable immutable local administrator." "Java 21; Reactor Mono"
        localBearerPrincipalRepositoryPort = component "Local Bearer Principal Repository Port" "Defines durable active immutable-administrator resolution by claimed principal identity." "Java interface; Reactor Mono"
        sqliteLocalCredentialExchangeRepository = component "SQLite Local Authentication Adapter" "Loads exact credentials, maintains exact-pair rolling failures, and resolves the active immutable local administrator." "Xerial SQLite JDBC; bounded Reactor scheduler"
        argon2idLocalCredentialVerifier = component "Argon2id Local Credential Verifier" "Verifies stored or dummy Argon2id credentials on dedicated bounded capacity." "Spring Security Crypto; bounded Reactor scheduler"
        es256LocalAccessTokenIssuer = component "ES256 Local Access-Token Issuer" "Signs compact installation-scoped access tokens with the active P-256 key version." "Nimbus JOSE + JWT; bounded Reactor scheduler"
        installationSigningKeyAdapter = component "Installation Signing-Key Adapter" "Loads, prepares, and atomically activates owner-only P-256 signing material without following symlinks." "Java Cryptography Architecture; local filesystem"
        localAdministratorCommandAdapter = component "Packaged Local Administrator Command" "Dispatches recovery through no-flag TTY or --secret-stdin without accepting a secret from arguments, environment, or HTTP." "Java 21 command-line adapter"
        offlineLocalAdministratorRecoverySession = component "Offline Local Administrator Recovery Session" "Assembles one stopped-service operation and holds the installation lock until recovery resources close." "Java 21; bounded recovery scheduler"
        localAdministratorRecoveryService = component "Local Administrator Recovery Service" "Resumes only the same pending secret; a same-current-secret post-COMMIT retry is idempotent, while a different secret starts recovery." "Java 21; Reactor Mono"
        localAdministratorRecoveryRepositoryPort = component "Local Administrator Recovery Repository Port" "Defines durable intent, prepared-key activation, atomic credential and audit completion, and committed-recovery lookup." "Java interface; Reactor Mono"
        crashSafeLocalAdministratorRecoveryAdapter = component "Crash-Safe Local Administrator Recovery Adapter" "Coordinates durable SQLite intent, prepared P-256 material, atomic key replacement, and transactional completion under a held owner-only installation lock." "Xerial SQLite JDBC; filesystem; bounded Reactor scheduler"
        argon2idRecoveryCredentialHasher = component "Argon2id Recovery Credential Hasher" "Produces a fresh bounded Argon2id v19 PHC credential from the selected offline secret channel." "Spring Security Crypto; bounded Reactor scheduler"
        ownerOnlyInstallationLock = component "Owner-Only Installation Lock" "Provides process-wide and operating-system exclusion for the owner-only, no-symlink data directory." "POSIX file lock and live-process owner marker"
        localRuntimeStartupCheck = component "LOCAL Runtime Startup Check" "Spring context startup behavior in `LocalAuthenticationConfiguration.localRuntimeInstallationLock`: acquires the owner-only installation lock and requires complete recovery state before LOCAL identity beans are created." "Spring Boot context initialization; Java 21 POSIX file lock and SQLite validation"
        localAdministratorRecoveryState = component "Local Administrator Recovery State Guard" "Rejects prepared-key, SQLite intent, journal, WAL, or SHM residue before LOCAL runtime assembly." "Java 21; filesystem and SQLite validation"
        oidcBearerAuthenticationManager = component "OIDC Bearer Authentication Manager" "Validates before exact binding resolution; emits UUID-only admission or opaque no-admission with no claim-derived grants." "Spring Security reactive resource server; Reactor Mono"
        oidcAccessTokenDecoder = component "Strict RFC 9068 Access-Token Validator" "Enforces exact issuer/audience, RFC 9068 types/claims, <=60m lifetime, 30s skew, RS256/ES256, RSA >=2048, issuer keys, and rejects ID tokens and token key URLs." "Nimbus JOSE + JWT; Reactor Mono"
        trustedOidcIssuerClient = component "Trusted OIDC Issuer Client" "Fetches trusted issuer discovery/JWKS with 2s connect, 3s response, 256KiB decoded body, live-only <=15m caches, coalesced refresh, and 10s failure throttle." "TLS with owner-only trust store; bounded Reactor scheduler" "Component,Trust Boundary"
        externalSubjectKey = component "External Subject Key" "Represents exact decoded issuer and subject sequences without case folding, URI normalization, or Unicode normalization." "Java 21 record"
        externalBearerPrincipalResolutionService = component "External Bearer Principal Resolution Service" "Resolves an exact external subject key only through a current durable active binding to an immutable local UUID." "Java 21; Reactor Mono"
        externalPrincipalBindingRepositoryPort = component "External Principal Binding Repository Port" "Defines read-only exact active external-subject binding resolution to an immutable local UUID." "Java interface; Reactor Mono"
        sqliteExternalPrincipalBindingRepository = component "SQLite External Principal Binding Adapter" "Reads exact case-sensitive active issuer-subject bindings from owner-bound durable SQLite on dedicated bounded capacity." "Xerial SQLite JDBC; bounded Reactor scheduler"
        argon2idBlockingWorkScheduler = component "Argon2id Blocking Work Scheduler" "Dedicated bounded executor for Argon2id credential verification, hashing, and cost-matched dummy operations." "bounded Reactor scheduler"
        keyGenerationBlockingWorkScheduler = component "Signing-Key Generation Blocking Work Scheduler" "Dedicated bounded executor for P-256 signing-key material generation." "bounded Reactor scheduler"
        keyReplacementBlockingWorkScheduler = component "Signing-Key Replacement Blocking Work Scheduler" "Dedicated bounded executor for atomic owner-only signing-key file replacement and fsync operations." "bounded Reactor scheduler"
        overloadGuard = component "Overload Guard" "Detects bounded queue exhaustion (RejectedExecutionException) and maps to controlled Unavailability.SCHEDULER_SATURATION outcomes instead of blocking the event loop." "Java 21; Reactor Mono" "Component,Planned"
        securityModeValidator = component "SecurityModeValidator" "Validates mode is exactly LOCAL/OIDC, rejects NONE/wrong-case/cross-mode" "Java 21; Reactor Mono" "Component,Planned"
        listenerTransportValidator = component "ListenerTransportValidator" "Validates address binding, TLS version, TLS material" "Java 21; Reactor Mono" "Component,Planned"
        oidcPreBindValidator = component "OidcPreBindValidator" "Proactively fetches issuer metadata at startup" "Java 21; Reactor Mono" "Component,Planned"
        securityValidationConfiguration = component "SecurityValidationConfiguration" "Wires validation before listener bind" "Java 21; Reactor Mono" "Component,Planned"
      }

      namespaceCatalog = container "Namespace Catalog" "Owns stable group and repository identities, hierarchy, canonical routes, sibling reservations, repository kinds, and catalog lifecycle state." "Java 21; Reactor; Xerial SQLite JDBC" "Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "Handles stable-GroupId hierarchy commands, bounded immediate-child navigation, repository commands, stable identities, kinds, and canonical routes." "Java 21; Reactor Mono/Flux"
        requestRepositorySummaryUseCase = component "Repository Summary Authorization Use Case" "Resolves a canonical route to stable repository identity, then returns a summary and inherited read scope only when currently granted." "Java 21; Reactor Mono"
        governedRepositoryCreation = component "Governed Repository Creation Use Case" "Authorizes creation, persists pending catalog metadata, and creates authoritative binding revision one." "Java 21; Reactor Mono"
        repositoryCreationAuthorizationPort = component "Repository Creation Authorization Port" "Defines reactive repository-creation authorization for a principal and target group." "Java interface; Reactor Mono"
        currentGroupRepositoryCreationAuthorization = component "Current Group Repository-Creation Authorization" "Selects the deepest current positive REPOSITORY_CREATE grant on the target group ancestry." "Java 21; Reactor Mono"
        currentGroupPermissionQueryPort = component "Current Group Permission Query Port" "Finds the deepest current positive permission grant at a target group or ancestor." "Java interface; Reactor Mono"
        repositoryGovernanceQuery = component "Repository Governance Query" "Joins catalog metadata with the authoritative profile binding for governance queries." "Java 21; Reactor Mono"
        governanceAuthorityPorts = component "Installed Profile and Binding Authority Ports" "Resolves installed profiles and creates or reads immutable repository bindings." "Java interfaces; Reactor Mono"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "Defines hierarchy, repository, current positive group grants, and governed-pending writes." "Java interface; Reactor Mono"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "Defines repository listing, canonical route resolution, current inherited read-scope lookup by stable identity, and governed metadata queries." "Java interface; Reactor Flux/Mono"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "Persists catalog metadata and grants; resolves inherited access and fresh direct stable-UUID push authority with prepared queries." "Xerial SQLite JDBC; bounded Reactor scheduler"
        localFirstCreationStatePort = component "Local-First Creation State Port" "Defines atomic sibling reservation, stable IDs, explicit kind, typed creator grants, and versioned intent and exact-result lifecycle operations." "Java interface; Reactor Mono" "Component,Planned"
        onlineVanillaRepositoryCreationUseCase = component "Online VANILLA Repository Creation Use Case" "Begins or replays one durable VANILLA creation after current stable-parent authorization." "Java 21; Reactor Mono"
        onlineVanillaRepositoryReadyCreationCoordinator = component "Online VANILLA Ready-Creation Coordinator" "Coordinates begin or replay with exact online completion and returns one post-commit READY result." "Java 21; Reactor Mono"
        onlineVanillaRepositoryCompletionUseCase = component "Online VANILLA Repository Completion Use Case" "Reloads an exact intent, reauthorizes around RepositoryId-only Git verification, and atomically commits READY plus its exact result." "Java 21; Reactor Mono"
        onlineVanillaCreationStatePorts = component "Online VANILLA Creation State Ports" "Define begin or replay, exact-intent loading, and verified atomic completion over one durable VANILLA creation." "Java interfaces; Reactor Mono"
        sqliteOnlineVanillaCreationStateAdapter = component "SQLite Online VANILLA Creation State Adapter" "Persists versioned creation intent and exact results, verifies retained catalog facts, and atomically commits READY." "Xerial SQLite JDBC; bounded Reactor scheduler"
        hostedRepositoryReadinessAcl = component "Hosted Repository Readiness ACL" "Translates only RepositoryId to Git readiness verification and returns closed facts to Namespace Catalog." "Bootstrap adapter; Reactor Mono"
        bootstrapRecurringVanillaReconciliationLifecycleAdapter = component "Bootstrap Recurring VANILLA Reconciliation Lifecycle Adapter" "Owns one ready-event subscription; terminalizes selected Mono or Flux and shares one cached cycle across deadline and actual quiescence before delay or close." "Spring Boot lifecycle; Reactor Mono/Flux and bounded Scheduler"
        singleCandidateVanillaRepositoryReconciler = component "Bounded Serial VANILLA Repository Reconciler" "Limit 1, default or configured, keeps cold Mono 0..1; limits 2..32 use fresh key-only LIMIT 1 lookups in a finite serial Flux without collection or prefetch." "Java 21; Reactor Mono/Flux"
        pendingVanillaReconciliationQueryPort = component "Pending VANILLA Reconciliation Query Port" "Defines cold key-only 0..1 pending-candidate discovery that exposes only the canonical idempotency key." "Java interface; Reactor Mono"
        sqlitePendingVanillaReconciliationQueryAdapter = component "SQLite Pending VANILLA Reconciliation Query Adapter" "Uses deterministic order, the reconciliation index, and LIMIT 1 for one unblocked contract-v1 VANILLA WAL INTENT at RECOVERY_REQUIRED revision 1." "Xerial SQLite JDBC; bounded Reactor scheduler"
        currentRepositoryPermissionCommandPort = component "Current Repository Permission Command Port" "Defines durable positive permissions scoped directly to one stable repository UUID." "Java interface; Reactor Mono"
        currentRepositoryPushAuthorityQueryPort = component "Current Repository Push Authority Query Port" "Defines fresh direct REPOSITORY_PUSH and writable-state resolution by principal and stable repository UUID." "Java interface; Reactor Mono"
      }

      gitRepository = container "Git Repository Service" "Owns hosted Git objects, refs, UUID-only repository provisioning, policy bootstrap, exact-commit reads, and conditional ref mutations." "Java 21; Reactor; JGit 7.3.0.202506031305-r" "Bounded Context" {
        createRepositoryCollaborationUseCase = component "Create Repository Collaboration Use Case" "Sequences governed pending creation before stable-ID hosted storage and returns git@configured-host[:port]:<canonical-namespace-path>.git as typed data." "Java 21; Reactor Mono"
        hostedRepositoryProvisioningPort = component "Hosted Repository Provisioning Port" "Provisions or verifies empty hosted Git storage from a stable repository UUID." "Java interface; Reactor Mono"
        localBareHostedRepositoryProvisioningAdapter = component "Local Bare Hosted Repository Provisioning Adapter" "Idempotently creates existing-compatible bare repository-format-v1 reftable storage with symbolic HEAD to main and no tenant refs or objects." "JGit 7.3.0.202506031305-r; filesystem; bounded Reactor scheduler"
        // Bounded browsing core scope: no inbound HTTP/runtime bootstrap wiring,
        // repository-browsing frontend, pagination, token-expiry or rendering/privacy contract,
        // generalized limits/capacity policy, or packaged browsing endpoint.
        repositoryBrowsingUseCases = component "Authorized Repository Browsing Use Cases" "Reauthorizes every tree, exact-commit file, or exact-main history request before UUID-only hosted Git; denial invokes no storage." "Java 21; Reactor Mono"
        repositoryReadAuthorizationPort = component "Repository Read Authorization Port" "Defines per-request canonical-route resolution and current REPOSITORY_READ admission, returning only stable UUID or denial." "Java interface; Reactor Mono"
        hostedRepositoryReadPort = component "Hosted Repository Read Port" "Defines bounded UUID-only tree and deterministic all-parent history reads with COMPLETE/TRUNCATED, plus exact-commit file reads." "Java interface; Reactor Mono"
        localBareHostedRepositoryReadAdapter = component "Local Bare Hosted Repository Read Adapter" "Uses symbolic HEAD, exact refs and objects; rejects unsafe Git paths and non-blobs; closes resources after immutable materialization and ref proof." "JGit 7.3.0.202506031305-r; filesystem; dedicated bounded Reactor scheduler"
        hostedRepositoryBootstrapPort = component "Hosted Repository Bootstrap Port" "Reports atomic-ref capability and initializes exact refs from a typed declaration." "Java interface; Reactor Mono"
        localBareHostedRepositoryBootstrapAdapter = component "Local Bare Hosted Repository Bootstrap Adapter" "Initializes reftable repositories with an expected-zero atomic ref batch." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
        lifecycleStartGitPorts = component "Lifecycle Start Hosted Git Ports" "Inspects lifecycle-start Git state and creates one validated destination ref." "Java interfaces; Reactor Mono"
        localBareLifecycleStartAdapter = component "Local Bare Lifecycle Start Adapter" "Creates one expected-absent lifecycle ref at an existing origin commit." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
        lifecycleAbandonGitPorts = component "Lifecycle Abandon Hosted Git Ports" "Inspects abandonment state and deletes one validated source ref." "Java interfaces; Reactor Mono"
        localBareLifecycleAbandonAdapter = component "Local Bare Lifecycle Abandon Adapter" "Deletes one expected source ref while preserving other refs and objects." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
        releaseFinishGitPorts = component "Release Finish Hosted Git Ports" "Inspects release state and executes a validated compound release ref update." "Java interfaces; Reactor Mono"
        localBareReleaseFinishAdapter = component "Local Bare Release Finish Adapter" "Atomically merges release work, tags the result, and deletes the source ref." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
        hotfixFinishGitPorts = component "Hotfix Finish Hosted Git Ports" "Inspects hotfix state and executes a selector-resolved compound ref update." "Java interfaces; Reactor Mono"
        localBareHotfixFinishAdapter = component "Local Bare Hotfix Finish Adapter" "Atomically merges hotfix work, tags the result, and deletes the source ref." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
        hostedPushQuarantinePort = component "Hosted Push Quarantine and Mutation Port" "Defines fenced quarantine, recoverable promotion and cleanup, and one server-atomic multi-command expected-ID transaction." "Java interface; Reactor Mono" "Component,Planned"
        localBareQuarantinedPushAdapter = component "Local Bare Quarantined Push Adapter" "Coordinates recoverable promotion and one atomic multi-command ref transaction with durable fencing and reconciliation." "JGit; reftable; filesystem; bounded Reactor scheduler" "Component,Planned"
        crossRepositoryObjectTransfer = component "Hosted Cross-Repository Object Transfer Quarantine" "Transfers an authorized bounded object closure through target quarantine without copying refs." "Typed Git ports; bounded JGit scheduler" "Component,Planned"
        fencedMigrationGitPort = component "Fenced Migration Hosted Git Port" "Applies exact migration ref effects with a protected marker and safe recovery operations." "Java interface; Reactor Mono; bounded JGit scheduler" "Component,Planned"
      localBarePullRequestMergeAdapter = component "Local Bare Pull Request Merge Adapter" "Executes existing two-parent MERGE_COMMIT merge commit and expected-ID target CAS." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
      localBareFeatureFinishAdapter = component "Local Bare Feature Finish Adapter" "Executes existing MERGE_COMMIT merge for feature finish and expected-ID target CAS." "JGit 7.3.0.202506031305-r; reftable; filesystem; bounded Reactor scheduler"
      }

      repositoryGovernance = container "Repository Governance" "Owns policy profiles, bindings, compilation, evaluation, resource admission, integrity quarantine, and lifecycle orchestration." "Java 21; Reactor; SnakeYAML Engine 3.0.1; JGit 7.3.0.202506031305-r" "Bounded Context,Accepted Direction" {
        initialProfileCatalog = component "Initial Profile Catalog" "Returns the immutable, initially unselected profile catalog in fixed order." "Java 21 records; Reactor Flux/Mono"
        bundledPolicyProfileLoader = component "Classpath Bundled Policy Profile Loader" "Loads bundled YAML profiles through strict validation and canonical compilation." "Java 21; bounded Reactor scheduler; classpath YAML resources"
        profileSelection = component "Profile Selection" "Preserves the exact profile family, version, and semantic hash selected at creation." "Java 21 record"
        semanticPolicyHash = component "Semantic Policy Hash" "Hashes the complete canonical policy snapshot with deterministic SHA-256 framing." "Java 21; JDK SHA-256, UTF-8, big-endian framing"
        publicPolicyAuthoringService = component "Public Policy Authoring Service" "Validates policy candidates before any publication or binding side effect." "Java 21; Reactor Mono"
        publishProfileVersionUseCase = component "Publish Profile Version Use Case" "Validates and publishes one immutable profile version with canonical compiled fields." "Java 21; Reactor Mono"
        profileCustomizationUseCases = component "Profile Customization Use Cases" "Manages authorized non-enforcing drafts and publishes edited profiles without rebinding." "Java 21; Reactor Mono"
        sqliteProfileCustomizationStore = component "SQLite Profile Customization Store" "Stores profile-author grants, draft lineage, edited YAML, intent, and draft status." "Xerial SQLite JDBC; bounded Reactor scheduler"
        strictPolicyYamlValidator = component "Strict Policy YAML Validator" "Strictly parses the closed policy vocabulary and compiles only supported declarations." "SnakeYAML Engine 3.0.1; bounded Reactor scheduler"
        nextSchemaCapabilityCompleteness = component "Next-Schema Capability Completeness" "Validates complete and consistent schema-v2 capability decisions in canonical order." "Pure Java 21 domain component"
        governanceLimitSet = component "Immutable Governance Limit Set" "Defines immutable named semantic limits, canonical bound order, and deadlines." "Pure Java 21 domain component"
        governanceResourceBoundary = component "Governance Resource Boundary" "Maps complete resource observations to canonical decisions and sanitized audit records." "Java 21; Reactor Mono"
        boundedPolicyPublicationService = component "Bounded Policy Publication Service" "Bounds untrusted policy input before strict validation and immutable publication." "Java 21; Reactor Mono"
        boundedPolicyCompilationInspector = component "Bounded Policy Compilation Inspector" "Caps policy parsing, compilation, allocation, diagnostics, output, and deadline work." "SnakeYAML Engine 3.0.1; bounded Reactor scheduler"
        boundedRepositoryMutationService = component "Bounded Repository Mutation Service" "Requires complete bounded facts, policy allowance, and execution-time reauthorization." "Java 21; Reactor Mono"
        boundedRepositoryFactCounterAdapter = component "Bounded Repository Fact Counter Adapter" "Counts repository facts in canonical order and never exposes partial snapshots." "Java 21; bounded Reactor scheduler"
        sqliteGovernanceResourceAuditStore = component "SQLite Governance Resource Audit Store" "Persists bounded sanitized resource results without hostile input or partial data." "Xerial SQLite JDBC; bounded Reactor scheduler"
        profilePreviewPort = component "Profile Preview Port" "Reads an exact profile definition and compiled snapshot without binding or activation side effects." "Java interface; Reactor Mono" "Component,Planned"
        semanticDiffPort = component "Semantic Diff Port" "Compares two same-family profile versions, computing changed protections, gates, lifecycle effects, and impact on current work." "Java interface; Reactor Mono" "Component,Planned"
        conformanceReportPort = component "Conformance Report Port" "Evaluates a repository snapshot against a candidate profile hash, returning bounded violations with remediation guidance." "Java interface; Reactor Mono" "Component,Planned"
        policyHistoryPort = component "Policy History Port" "Queries binding revision history and policy audit decisions for a repository." "Java interface; Reactor Mono" "Component,Planned"
        profileVersionPublicationPort = component "Rejection-Safety Publication Port" "Publishes only validated profile versions; rejection produces no call." "Java interface; Reactor Mono"
        activeProfileBindingPort = component "Rejection-Safety Binding Port" "Binds only successfully validated and published profiles; rejection produces no call." "Java interface; Reactor Mono"
        rebuildGovernanceProjectionsUseCase = component "Rebuild Governance Projections Use Case" "Verifies authoritative profiles and bindings before replacing disposable projections." "Java 21; Reactor Mono"
        governanceProjectionRebuildPorts = component "Governance Projection Rebuild Ports" "Separates authoritative enumeration, atomic projection replacement, and projected reads." "Java interfaces; Reactor Mono"
        policyCompilerEvaluator = component "Bounded Exact Policy Compiler and Evaluator" "Canonicalizes and evaluates exact policy declarations; incomplete or stale facts fail closed." "Pure Java 21 domain component"
        startLifecycleUseCase = component "Start Lifecycle Use Case" "Reauthorizes and journals one generic lifecycle ref creation with replay safety." "Java 21; Reactor Mono"
        lifecycleStartStateJournalPorts = component "Lifecycle Start Authorization and Journal Ports" "Provides lifecycle-start authorization, snapshots, replay, intent, and completion boundaries." "Java interfaces; Reactor Mono"
        sqliteLifecycleStartStore = component "SQLite Lifecycle Start Store" "Stores lifecycle-start authorization, intent, evidence, completion, and ACTIVE snapshot." "Xerial SQLite JDBC; bounded Reactor scheduler"
        abandonLifecycleUseCase = component "Abandon Lifecycle Use Case" "Reauthorizes and journals one fixed-DELETE lifecycle abandonment with replay safety." "Java 21; Reactor Mono"
        lifecycleAbandonStateJournalPorts = component "Lifecycle Abandon Authorization and Journal Ports" "Provides abandonment authorization, snapshots, replay, transition, audit, and completion." "Java interfaces; Reactor Mono"
        sqliteLifecycleAbandonStore = component "SQLite Lifecycle Abandon Store" "Stores abandonment intent, evidence, audit, completion, and the ABANDONED transition." "Xerial SQLite JDBC; bounded Reactor scheduler"
        finishReleaseUseCase = component "Finish Release Use Case" "Revalidates and journals atomic release integration, tagging, and source deletion." "Java 21; Reactor Mono"
        releaseFinishStateJournalPorts = component "Release Finish State and Journal Ports" "Provides release state, current authorization, replay, intent, and completion boundaries." "Java interfaces; Reactor Mono"
        sqliteReleaseFinishStore = component "SQLite Release Finish Store" "Stores release lifecycle, gates, permission, intent, completion, and exact evidence." "Xerial SQLite JDBC; bounded Reactor scheduler"
        finishHotfixUseCase = component "Finish Hotfix Use Case" "Revalidates and journals selector-resolved hotfix integration, tagging, and source deletion." "Java 21; Reactor Mono"
        hotfixFinishStateJournalPorts = component "Hotfix Finish State and Journal Ports" "Provides hotfix identity, lifecycle, selector, authorization, replay, and journal boundaries." "Java interfaces; Reactor Mono"
        sqliteHotfixFinishStore = component "SQLite Hotfix Finish Store" "Stores hotfix lifecycle, selector, gates, permission, intent, completion, and evidence." "Xerial SQLite JDBC; bounded Reactor scheduler"
        executeRawReceivePackCommandSetUseCase = component "Execute Raw Receive-Pack Command Set Use Case" "Owns raw command-set policy evaluation and transactional command-level denial evidence." "Java 21; Reactor Mono"
        executeGovernedReceivePackUseCase = component "Execute Governed Receive-Pack Use Case" "Checks quarantine and fresh stable-ID push authority, gates on pinned verified policy authority, and journals applicable receive-pack outcomes." "Java 21; Reactor Mono"
        receivePackGovernanceAuthorityVerification = component "Receive-Pack Governance Authority Verification" "Pins one existing authority commit and verifies canonical binding history, exact profile identity, compatibility, normalized semantics, and semantic hash." "Java 21; Reactor Mono" "Component,Planned"
        governanceIntegrityQuarantinePort = component "Governance Integrity Quarantine Port" "Defines repository-scoped receive-pack fence lookup and atomic quarantine activation with bounded operator evidence." "Java interface; Reactor Mono" "Component,Planned"
        sqliteGovernanceIntegrityQuarantineStore = component "SQLite Governance Integrity Quarantine Store" "Persists a repository-scoped receive-pack overlay and bounded operator evidence atomically, independently of catalog write state." "Xerial SQLite JDBC; bounded Reactor scheduler" "Component,Planned"
        currentPushRepositoryAuthorityPort = component "Current Push Repository Authority Port" "Defines execution-time direct repository push permission and writable-state resolution by stable UUID." "Java interface; Reactor Mono"
        acceptedReceivePackAuditPort = component "Accepted Receive-Pack Audit Port" "Defines durable accepted intent, accepted completion, and stale expected-old terminal records." "Java interface; Reactor Mono"
        sqliteAcceptedReceivePackAuditStore = component "SQLite Accepted Receive-Pack Audit Store" "Persists accepted intent and migration-safe terminal outcomes with attempt-keyed overlays in file-backed SQLite." "Xerial SQLite JDBC; bounded Reactor scheduler"
        receivePackPermissionDenialAuditPort = component "Receive-Pack Permission Denial Audit Port" "Defines transactional sanitized DENIED_PERMISSION evidence before receive-pack denial." "Java interface; Reactor Mono"
        sqliteReceivePackPermissionDenialAuditStore = component "SQLite Receive-Pack Permission Denial Audit Store" "Atomically persists and reloads stable-UUID denial headers with ordered ref commands." "Xerial SQLite JDBC; bounded Reactor scheduler"
        persistRawReceivePackDenialAuditPort = component "Persist Raw Receive-Pack Denial Audit Port" "Defines transactional command-level policy evidence before receive-pack denial." "Java interface; Reactor Mono"
        sqliteRawReceivePackDenialAuditStore = component "SQLite Raw Receive-Pack Denial Audit Store" "Atomically persists and reloads exact raw receive-pack policy decisions and diagnostics." "Xerial SQLite JDBC; bounded Reactor scheduler"
        governedPushAttemptUseCase = component "Governed Push Attempt Use Case" "Coordinates universal fencing, recoverable promotion, reconciliation, and one server-atomic multi-command ref transaction." "Java 21; Reactor Mono" "Component,Planned"
        pushMutationJournalPorts = component "Push Mutation Journal and Fence Ports" "Defines denied audit, universal mutation-fence state, and reconciliation around accepted records." "Java interfaces; Reactor Mono" "Component,Planned"
        sqlitePushMutationJournal = component "SQLite Push Mutation Journal" "Persists denied audit plus fail-closed mutation-fence and reconciliation state." "Xerial SQLite JDBC; bounded Reactor scheduler" "Component,Planned"
        optionalSigningTrustCapability = component "Optional Signing and Trust Capability Boundary" "Defines optional signing and trust verification ports without selecting a backend." "Typed signing and trust ports" "Component,Planned"
        migrationCoordinator = component "Fenced Profile Migration Coordinator" "Coordinates a fenced profile migration across SQLite, hosted Git, and Governance Git." "Java 21; Reactor Mono" "Component,Planned"
        migrationFenceRecoveryState = component "Migration Fence and Recovery State Boundary" "Owns durable migration intent, mutation fence, recovery evidence, and quarantine state." "Java interfaces; Reactor Mono" "Component,Planned"
        migrationBindingRevisionPort = component "Migration Binding Revision Port" "Appends the exact authorized target binding revision by logical compare-and-set." "Java interface; Reactor Mono" "Component,Planned"
        migrationRecoveryReconciler = component "Startup and Scheduled Migration Reconciler" "Reconciles open migrations without restoring an obsolete authoritative policy family." "Java 21 scheduled service; bounded adapters" "Component,Planned"
        initializeGovernedRepositoryUseCase = component "Initialize Governed Repository Use Case" "Pins policy authority, checks storage capability, initializes refs, and activates after verification." "Java 21; Reactor Mono"
        bootstrapProvenancePort = component "Bootstrap Provenance and Activation Port" "Provides idempotency lookup, pending guard, provenance, activation, and failure evidence." "Java interface; Reactor Mono"
        sqliteBootstrapProvenanceStore = component "SQLite Bootstrap Provenance Store" "Stores bootstrap evidence and activates a verified pending repository atomically." "Xerial SQLite JDBC; bounded Reactor scheduler"
        workflowProfileRepositoryPort = component "Immutable Profile Version Ports" "Publishes and resolves immutable profile source, version, hash, and compiled fields." "Java interfaces; Reactor Mono"
        workflowBindingRepositoryPort = component "Initial Binding Revision Ports" "Creates binding revision one and resolves the current immutable repository binding." "Java interfaces; Reactor Mono"
        localGitGovernanceStoreAdapter = component "Local Bare Governance Git Store" "Stores authoritative profile and binding history in a private bare Git repository." "JGit 7.3.0.202506031305-r; filesystem; bounded Reactor scheduler"
        policyProjections = component "Local Filesystem Governance Projection Store" "Rebuilds disposable filesystem projections from private Governance Git authority." "Local filesystem; bounded Reactor scheduler"
      }

      sshTransport = container "SSH Transport" "Restricts public-key SSH to exact Git services and runs one-command receive-pack through fresh per-attempt object quarantine." "Java 21; Apache MINA SSHD integration; Reactor; JGit" "Bounded Context" {
        publicKeySshSessionAuthentication = component "Public-Key SSH Session Authentication" "Accepts only the fixed username git, resolves active public keys to immutable principals, and maps LOCAL keys to the sole administrator UUID." "Java 21; Apache MINA SSHD; Reactor Mono"
        restrictedSshGitCommandBoundary = component "Restricted SSH Git Command Boundary" "Accepts only exact single-quoted git-upload-pack or git-receive-pack exec requests; rejects shell, PTY, unsafe paths, and arbitrary commands generically." "Java 21; Apache MINA SSHD command factory"
        authorizeSshGitServiceUseCase = component "Authorize SSH Git Service Use Case" "Resolves the canonical namespace path before authorizing the principal and operation against the stable repository identity." "Java 21; Reactor Mono"
        localBareSshGitProtocolAdapter = component "Local Bare SSH Git Protocol Adapter" "Runs JGit upload-pack or one-command receive-pack with fresh bare quarantine, accepted promotion, target-owned refs, and typed policy and terminal hooks." "JGit; filesystem; bounded Reactor scheduler"
        quarantinedReceivePackRepository = component "Quarantined Receive-Pack Repository" "Combines isolated per-attempt objects with read-only target-object alternates and JGit target-ref authority; suppresses client atomic advertising." "JGit Repository wrapper; bare filesystem quarantine"
        sshReceivePackPolicyPort = component "Receive-Pack Policy Port" "Defines typed admission before JGit ref mutation and distinct accepted or stale terminal callbacks after verified results and post-state." "Java interface"
        governedPushAttemptPort = component "Governed Push Attempt Port" "Hands one stable-ID receive-pack attempt to application orchestration and returns its result without updating accepted refs." "Java interface; Git smart protocol streams" "Component,Planned"
      }

      codeReview = container "Code Review" "Owns pull requests, review state, mergeability, policy orchestration, and merge audit." "Java 21 bounded context; Spring Boot 4 integration" "Bounded Context" {
        openPullRequestUseCase = component "Open Pull Request Use Case" "Creates a PR between readable refs after authorization and current-tip validation." "Java 21; Reactor Mono" "Component,Planned"
        closePullRequestUseCase = component "Close Pull Request Use Case" "Closes an open PR without changing its target ref." "Java 21; Reactor Mono" "Component,Planned"
        addCommentUseCase = component "Add Comment Use Case" "Adds a PR comment with view/comment permission check." "Java 21; Reactor Mono" "Component,Planned"
        executePullRequestMergeUseCase = component "Execute Pull Request Merge Use Case" "Revalidates current source/target tips, authorization, and mergeability before executing merge commit and expected-ID target CAS." "Java 21; Reactor Mono"
        finishFeatureUseCase = component "Finish Feature Use Case" "Revalidates authorization and executes merge for feature-finish workflows with configurable merge topology strategy." "Java 21; Reactor Mono" "Component,Planned"
        pullRequestRepositoryPort = component "Pull Request Repository Port" "Defines command/query operations for lifecycle, comments, approvals, checks, and merge state." "Java interface; Reactor Mono" "Component,Planned"
        pullRequestReadAuthorizationPort = component "Pull Request Read Authorization Port" "Defines principal-to-PR view/comment permission and close permission checks." "Java interface; Reactor Mono" "Component,Planned"
        sqlitePullRequestRepositoryAdapter = component "SQLite Pull Request Repository Adapter" "Persists/queries PRs, comments, approvals, checks, merge permissions, and merge audit." "Xerial SQLite JDBC; bounded Reactor scheduler" "Component,Planned"
      }

      integrationHub = container "Integration Hub" "Owns configuration, secret references, ACL translation, signed delivery, exact result correlation, recovery, degraded-state disclosure, audit and lifecycle." "Provider-neutral bounded context" "Bounded Context,Planned,Trust Boundary"

      browserFrontend = container "Browser Frontend" "Provides a same-origin graphical SPA for namespace management, canonical repository deep links, bounded repository workspaces, and policy workflows." "React/TypeScript policy scaffold; vanilla ES modules; Vite; static assets served by Web Experience API" {
        frontendShell = component "Application Shell and Routes" "Preserves group and repository context across original application routes." "React 19.2.7; React Router 7.18.1; TypeScript 6.0.2"
        localFirstUi = component "Local-First Namespace and Repository UI" "Keeps the LOCAL bearer in memory and renders breadcrumbs, immediate children, exact-commit tree and history, and escaped README text." "React 19.2.7; accessible TypeScript components" "Component,Planned"
        localFirstBrowserPorts = component "Local-First Browser Ports" "Defines HAL discovery, LOCAL login, group and VANILLA creation, bounded navigation, and exact-commit repository-page boundaries." "TypeScript interfaces" "Component,Planned"
        repositoryPolicyUi = component "Repository Policy UI" "Renders profile identity, policy previews, and explicit loading, empty, and error states." "React 19.2.7; accessible TypeScript components"
        repositoryPolicyState = component "Repository Policy State and Contracts" "Defines immutable policy identity, selection, preview, and staleness contracts." "TypeScript 6.0.2 immutable contracts and pure functions"
        repositoryPolicyPorts = component "Repository Policy Browser Ports" "Defines injectable catalog, preview, command, and history boundaries for browser adapters." "TypeScript interfaces"
        vanillaShell = component "Vanilla SPA Shell and Bootstrap" "Bootstraps the same-origin static shell, binds canonical catalog navigation, composes routes and views, and invokes the isolated preview seam." "HTML; vanilla ES modules"
        inMemoryBearerState = component "Process-Memory Bearer State" "Holds a caller-supplied bearer only in module memory; reload or close clears it, while server-side admission remains authoritative." "Vanilla ES module; process-memory credential state"
        // This bundled test seam is not a production authentication mechanism.
        ephemeralTestBearerBootstrap = component "Ephemeral Test-Bearer Bootstrap" "Consumes one explicitly injected test bearer before startup and scrubs the global; this seam does not authenticate users or configure LOCAL/OIDC." "Vanilla ES module; test harness boundary" "Component,Test Boundary"
        halClient = component "Vanilla HAL Client" "Adds the caller-owned memory bearer to same-origin HAL requests, follows advertised mutations, and reads repository, Git, and pull-request representations." "Vanilla ES modules; browser fetch"
        routeState = component "Canonical Route Codec and Browser History" "Validates and formats identity-only hash routes, de-duplicates history events, and restores direct, reload, back, and forward destinations." "Vanilla ES modules; History API"
        router = component "Canonical Navigation Router" "Coordinates canonical group and repository navigation, reconstructs bounded context, and delegates workspace loading without accepting identity drift." "Vanilla ES modules"
        repositoryLoadCoordinator = component "Repository Workspace Load Coordinator" "Clears superseded values, starts independent tree, history, and pull-request reads, follows tree-dependent project files, and rejects stale results." "Vanilla ES modules; Promise-based orchestration"
        repositoryWidgetProjection = component "Repository Widget Projection" "Builds deeply immutable current, derived, and roadmap widgets from explicit async envelopes; rejects mismatched facts and derives only complete bounded values." "Vanilla ES module; pure functions"
        vanillaViews = component "Vanilla Group and Repository Workspace Views" "Composes group pages and the repository workspace; future-capability widgets are labelled, number-free, and inert while unavailable current data is disclosed." "Vanilla ES modules; accessible DOM"
        iconRegistry = component "Accessible Icon Registry" "Maps closed semantic IDs to local asset URLs and creates images whose accessible names come from visible labels or explicit standalone text." "Vanilla ES module"
        iconAssetCatalog = component "Local Icon Asset and Provenance Catalog" "Contains deployment-local SVGs and a provenance manifest describing source, authorship, modifications, intended roles, and declared license state." "Vite public SVG and JSON assets"
      }

      webExperience = container "Web Experience API" "Exposes the stateless reactive HAL API for repository, collaboration, governance, and administration workflows." "Java 21; Spring Boot 4 WebFlux; OAuth 2 resource server" "Bounded Context" {
        localCredentialExchangeHttpAdapter = component "Local Credential Exchange HTTP Adapter" "Publishes only HAL credential exchange and stable responses; recovery and password reset have no HTTP route." "Java 21; Spring WebFlux functional routing"
        localBearerAdmissionBoundary = component "Local Bearer Admission Boundary" "Routes every presented API credential through bearer admission, accepts only Authorization: Bearer, and returns generic failures." "Spring Security WebFlux; request-scoped security context"
        sameOriginApplicationHttpAdapter = component "Same-Origin Application HTTP Adapter" "Serves the production SPA and maps group, VANILLA creation, navigation, and exact-commit repository requests to HAL or RFC 9457." "Java 21; Spring WebFlux functional routing and static resources" "Component,Planned"
        oidcBearerAdmissionBoundary = component "OIDC Bearer Admission Boundary" "Accepts live WebFlux Authorization Bearer requests; maps invalid credentials to generic 401 and valid unbound or inactive identities to generic 403." "Spring Security WebFlux; request-scoped security context" "Component,Trust Boundary"
        oidcApiHttpAdapter = component "OIDC API HTTP Adapter" "Exposes only the authenticated OIDC API root without LOCAL credential routes, OAuth client login, cookies, or sessions." "Java 21; Spring WebFlux functional routing"
        restApiRootHandler = component "REST API Root Handler" "Publishes authorization-filtered HAL discovery at /api: resolves principal permissions and emits only authorized relation links." "Java 21; Spring WebFlux functional routing" "Component,Planned"
        problemBuilder = component "RFC 9457 Problem Builder" "Constructs safe RFC 9457 application/problem+json responses with stable types, correlation IDs, and Jakarta Validation errors[] shapes." "Java 21" "Component,Planned"
        restApiAuthorizationPort = component "REST API Authorization Port" "Defines REST-specific execution-time permission queries distinct from SSH/transport authorization ports." "Java interface; Reactor Mono" "Component,Planned"
        policyPanelHandler = component "Policy Panel Handler" "Handles /api/repositories/{repositoryId}/policy endpoints for profile preview, upgrade diff, conformance report, and policy history." "Java 21; Spring WebFlux functional routing" "Component,Planned"
        policyPanelAuthorizationPort = component "Policy Panel Authorization Port" "Defines REST-specific authorization for policy panel views distinct from mutation authorization ports." "Java interface; Reactor Mono" "Component,Planned"
        repositoryBrowsingRestHandler = component "Repository Browsing REST Handler" "Thin WebFlux adapter for repository code-view REST routes tree/file/commits; delegates to browsing use cases and maps failures to RFC 9457 problems." "Java 21; Spring WebFlux functional routing"
        namespaceCatalogRestHandler = component "Namespace Catalog REST Handler" "Thin WebFlux adapter for namespace-catalog group and repository REST API; repository detail advertises code-tree, commits, and pull-requests HAL relations." "Java 21; Spring WebFlux functional routing"
        localAuthenticationConfiguration = component "Local Authentication Configuration" "Wires the stateless LOCAL resource-server filter chain, RepositoryReadAuthorizationPort, browsing use cases, and REST handler beans." "Spring Boot configuration; Java 21"
      }

      metadataStore = container "SQLite Metadata Database" "Stores catalog, access, sibling reservations, creation WAL/idempotency, collaboration, governance audit, lifecycle, quarantine, and recovery metadata." "SQLite via synchronous Xerial JDBC; WAL-backed durable volume" "Database"

      installationKeyStore = container "Installation Signing-Key Store" "Stores one owner-only installation P-256 private and public signing-key pair for local ES256 access tokens." "Owner-only local filesystem; atomic no-symlink binary key material" "Database"

      installationLockStore = container "Installation Lock State" "Stores the owner-only lock file and live-process marker shared by LOCAL runtime and offline recovery." "Owner-only POSIX filesystem coordination files" "Database"

      oidcTrustStore = container "OIDC Issuer Trust Store" "Stores owner-only trust anchors used exclusively to authenticate the configured issuer's HTTPS discovery and JWKS endpoints." "Owner-only PKCS12 file; no-symlink validation" "Database,Owner-Only Trust Boundary"

      governanceGitStore = container "Private Governance Git Store" "Authoritative private Git store for immutable profiles, semantic hashes, and binding revisions." "Private local bare Git repository; JGit 7.3.0.202506031305-r; filesystem" "Database"

      bareRepositoryStore = container "Hosted Bare-Repository Storage" "Durable stable-UUID reftable targets plus transient per-attempt bare receive-pack quarantines; target objects and refs remain JGit-owned." "Local filesystem; JGit reftable-backed bare repository" "Database"
    }

    collaborator -> magrathea.browserFrontend.frontendShell "Navigates the application shell and repository Policy experience" "Browser interaction"
    collaborator -> magrathea.webExperience "Submits browser requests through the backend presentation context" "HTTPS"
    collaborator -> gitClient "Runs clone, fetch, and push commands"
    gitClient -> magrathea.sshTransport.restrictedSshGitCommandBoundary "Authenticates as git and requests an exact restricted Git service" "SSH public key; Git smart protocol"
    apiClient -> magrathea.webExperience.oidcBearerAdmissionBoundary "Presents a bearer access token to the protected API" "Live-socket HTTPS; Authorization: Bearer"
    apiClient -> magrathea.webExperience.restApiRootHandler "Requests API root discovery through the bearer-admitted API" "HTTPS; Authorization: Bearer; HAL+JSON" {
      tags "Planned"
    }
    apiClient -> magrathea.webExperience.policyPanelHandler "Requests policy preview, diff, conformance, or history" "HTTPS; Authorization: Bearer" {
      tags "Planned"
    }
    administrator -> magrathea.browserFrontend.frontendShell "Navigates the administration experience" "Browser interaction"
    administrator -> magrathea.browserFrontend.vanillaShell "Opens the same-origin graphical SPA" "Browser interaction"
    administrator -> magrathea.browserFrontend.router "Navigates and manages the vanilla graphical SPA" "Browser interaction"
    administrator -> magrathea.webExperience.localCredentialExchangeHttpAdapter "Discovers and submits local credentials" "HTTPS; HAL+JSON"
    administrator -> magrathea.webExperience.localBearerAdmissionBoundary "Presents a local bearer credential for API admission" "HTTPS; Authorization: Bearer"
    installationOperator -> magrathea.identityAccess.localAdministratorCommandAdapter "Runs packaged stopped-service local-administrator recovery" "OS-local CLI; TTY or stdin"

    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.localFirstUi "Routes LOCAL login, bounded group navigation, VANILLA creation, and browsing" {
      tags "Planned"
    }
    magrathea.browserFrontend.localFirstUi -> magrathea.browserFrontend.localFirstBrowserPorts "Uses typed hypermedia boundaries without persisting credentials" {
      tags "Planned"
    }
    magrathea.browserFrontend.localFirstBrowserPorts -> magrathea.webExperience.restApiRootHandler "Discovers only the anonymous LOCAL login affordance" "HTTPS; HAL+JSON" {
      tags "Planned"
    }
    magrathea.browserFrontend.localFirstBrowserPorts -> magrathea.webExperience.localCredentialExchangeHttpAdapter "Uses the discovered LOCAL login affordance" "HTTPS; HAL+JSON" {
      tags "Planned"
    }
    magrathea.browserFrontend.localFirstBrowserPorts -> magrathea.webExperience.localBearerAdmissionBoundary "Sends only the memory-held bearer on protected same-origin requests" "HTTPS; Authorization: Bearer" {
      tags "Planned"
    }
    magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.browserFrontend.router "Serves the packaged vanilla SPA shell and assets from the API origin" "HTTPS; static assets" {
      tags "Planned"
    }
    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyUi "Routes repository Policy navigation while retaining repository context"
    magrathea.browserFrontend.repositoryPolicyUi -> magrathea.browserFrontend.repositoryPolicyState "Uses immutable identity, selection, preview, and honest view-state contracts"
    magrathea.browserFrontend.frontendShell -> magrathea.browserFrontend.repositoryPolicyPorts "Injects the catalog boundary; absence remains explicit"
    magrathea.browserFrontend.repositoryPolicyPorts -> magrathea.webExperience "Discovers and follows authorized API links through the browser adapter" "HTTPS; HAL+JSON; OAuth 2 bearer token" {
      tags "Planned"
    }
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.routeState "Creates browser history before router startup" "In-process module call"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.router "Starts canonical routing and supplies the composed render boundary" "In-process module call"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.ephemeralTestBearerBootstrap "Invokes the optional test seam before router and HAL startup" "In-process module call" {
      tags "Test Boundary"
    }
    magrathea.browserFrontend.ephemeralTestBearerBootstrap -> magrathea.browserFrontend.inMemoryBearerState "Moves one injected test bearer into memory and scrubs the global" "In-process module call" {
      tags "Test Boundary"
    }
    magrathea.browserFrontend.halClient -> magrathea.browserFrontend.inMemoryBearerState "Reads the caller-owned bearer immediately before each request" "In-process module call"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.routeState "Parses, publishes, and restores canonical identity-only browser locations" "In-process module call"
    magrathea.browserFrontend.routeState -> magrathea.browserFrontend.router "Notifies one de-duplicated back, forward, or hash destination" "History events"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.repositoryLoadCoordinator "Uses repository-load sequencing and stale-result gates" "In-process module call"
    magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.halClient "Starts independent tree, history, and PR reads; then loads the project file" "In-process module call"
    magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "Clears old values and publishes only current envelopes as each request settles" "In-process render call"
    magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.repositoryWidgetProjection "Builds immutable widgets from current explicit result envelopes" "In-process pure function call"
    magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.iconRegistry "Creates accessible imagery for labelled controls and status widgets" "In-process DOM composition"
    magrathea.browserFrontend.iconRegistry -> magrathea.browserFrontend.iconAssetCatalog "Resolves closed semantic IDs to deployment-local assets" "Local asset URL"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.iconAssetCatalog "References local brand imagery and provenance metadata" "Static asset URL"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "Fetches group state and submits advertised create-* actions" "In-process module call"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "Dispatches canonical group, section, detail, and loading state" "In-process module call"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.sameOriginApplicationHttpAdapter "Requests same-origin HAL listings and submits create-* affordances" "HTTPS; HAL+JSON; Authorization: Bearer"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryBrowsingRestHandler "Requests repository code-view tree, commits, and file representations" "HTTPS; HAL+JSON; Authorization: Bearer"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.namespaceCatalogRestHandler "Requests group and repository listing and detail representations" "HTTPS; HAL+JSON; Authorization: Bearer"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.localBearerAdmissionBoundary "Presents only the caller-owned in-memory bearer" "HTTPS; Authorization: Bearer"
    magrathea.browserFrontend -> oidcIssuer "Obtains API access tokens as an OAuth public client with PKCE" "HTTPS; OAuth 2 Authorization Code; PKCE S256" {
      tags "Planned"
    }

    magrathea.webExperience.localCredentialExchangeHttpAdapter -> magrathea.identityAccess.localCredentialExchangeService "Delegates direct-peer credential exchanges" "Reactor Mono"
    magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.identityAccess.localBearerAuthenticationManager "Delegates Authorization bearer credentials and maps failures to generic 401" "Spring Security reactive authentication"
    magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.webExperience.localCredentialExchangeHttpAdapter "Continues anonymous or admitted requests without retaining a security context" "Spring WebFlux filter chain"
    magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.webExperience.sameOriginApplicationHttpAdapter "Continues admitted local-first requests without retaining a session" "Spring WebFlux filter chain" {
      tags "Planned"
    }
    magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.namespaceCatalogService "Delegates group creation and bounded navigation by stable GroupId" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator "Delegates explicit VANILLA creation with stable IDs and idempotency" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.webExperience.problemBuilder "Maps typed failures to safe problem responses" "In-process Java call" {
      tags "Planned"
    }
    magrathea.webExperience.oidcBearerAdmissionBoundary -> magrathea.identityAccess.oidcBearerAuthenticationManager "Delegates the bearer credential; maps invalid to 401 and no-admission to 403" "Spring Security reactive authentication"
    magrathea.webExperience.oidcBearerAdmissionBoundary -> magrathea.webExperience.oidcApiHttpAdapter "Continues only UUID-admitted requests without retaining security context" "Spring WebFlux filter chain"
    magrathea.webExperience -> magrathea.namespaceCatalog "Uses hierarchy, canonical repository routes, and catalog lifecycle use cases" "In-process application port"
    magrathea.webExperience -> magrathea.repositoryGovernance "For governed repositories, lists profiles, previews policy, and inspects history" "In-process application port"
    magrathea.webExperience -> magrathea.codeReview "Uses pull request, discussion, review, and merge use cases" "In-process application port"
    magrathea.webExperience -> magrathea.codeReview.openPullRequestUseCase "Uses open pull request use case" "In-process application port" {
      tags "Planned"
    }
    magrathea.webExperience -> magrathea.codeReview.closePullRequestUseCase "Uses close pull request use case" "In-process application port" {
      tags "Planned"
    }
    magrathea.webExperience -> magrathea.codeReview.addCommentUseCase "Uses add comment use case" "In-process application port" {
      tags "Planned"
    }
    magrathea.webExperience -> magrathea.codeReview.executePullRequestMergeUseCase "Uses execute pull request merge use case" "In-process application port"
    magrathea.webExperience.restApiRootHandler -> magrathea.identityAccess "Resolves principal permissions" "In-process application port" {
      tags "Planned"
    }
    magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.localBearerAdmissionBoundary "Uses bearer admission for LOCAL mode" "Spring Security WebFlux" {
      tags "Planned"
    }
    magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.oidcBearerAdmissionBoundary "Uses bearer admission for OIDC mode" "Spring Security WebFlux" {
      tags "Planned"
    }
    magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.problemBuilder "Constructs problem responses" "In-process Java call" {
      tags "Planned"
    }
    magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.restApiAuthorizationPort "Requests execution-time authorization" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.problemBuilder -> magrathea.metadataStore "Generates correlation IDs" "In-process Java call" {
      tags "Planned"
    }
    magrathea.webExperience.restApiAuthorizationPort -> magrathea.identityAccess "Resolves principal permissions" "In-process application port" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.profilePreviewPort "Delegates profile preview queries" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.semanticDiffPort "Delegates upgrade diff queries" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.conformanceReportPort "Delegates conformance report queries" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.policyHistoryPort "Delegates policy history queries" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelHandler -> magrathea.webExperience.policyPanelAuthorizationPort "Requests execution-time authorization for panel views" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.webExperience.policyPanelAuthorizationPort -> magrathea.identityAccess "Resolves principal permissions for policy panel views" "In-process application port" {
      tags "Planned"
    }
    apiClient -> magrathea.webExperience.repositoryBrowsingRestHandler "Requests repository tree, file, or bounded commit surfaces" "HTTPS; Authorization: Bearer; HAL+JSON"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.gitRepository.repositoryBrowsingUseCases "Delegates principal, canonical route, and one tree/file/history read request" "Reactor Mono"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves canonical repository route before authorization" "Reactor Mono"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.webExperience.problemBuilder "Maps typed browsing failures to RFC 9457 problems" "In-process Java call"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.webExperience.localBearerAdmissionBoundary "Routes the three browsing routes through authenticated() LOCAL admission" "Spring Security WebFlux"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.namespaceCatalog.namespaceCatalogService "Delegates group and repository catalog requests" "Reactor Mono"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.webExperience.repositoryBrowsingRestHandler "Advertises additive code-tree, commits, and pull-requests HAL navigation relations on repository detail" "HAL link templates"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.webExperience.localBearerAdmissionBoundary "Routes catalog listing and mutations through authenticated() LOCAL admission" "Spring Security WebFlux"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.webExperience.repositoryBrowsingRestHandler "Wires the REST browsing routes and their authenticated() admission" "Spring Boot configuration"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.webExperience.namespaceCatalogRestHandler "Wires the namespace-catalog REST routes and their authenticated() admission" "Spring Boot configuration"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.gitRepository.repositoryReadAuthorizationPort "Wires production route-to-UUID REPOSITORY_READ admission" "Reactor Mono"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.gitRepository.repositoryBrowsingUseCases "Wires browsing use cases with read authorization and the hosted read adapter" "Reactor Mono"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.webExperience.localBearerAdmissionBoundary "Wires the stateless LOCAL resource-server filter chain" "Spring Security WebFlux"

    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.publicKeySshSessionAuthentication "Requires the accepted public-key principal from the SSH session" "Apache MINA SSHD session attribute"
    magrathea.sshTransport.publicKeySshSessionAuthentication -> magrathea.identityAccess "Resolves an accepted non-revoked key to a principal" "Reactive identity repository port"
    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.authorizeSshGitServiceUseCase "Delegates a strictly parsed canonical service request" "Reactor Mono"
    magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.namespaceCatalog "Resolves canonical namespace path to stable repository identity" "Reactive resolver port"
    magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.identityAccess "Authorizes principal and operation using stable repository identity" "Reactive authorization port"
    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.localBareSshGitProtocolAdapter "Runs only the authorized service with principal and stable identity" "Reactive protocol port and SSH streams"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.quarantinedReceivePackRepository "Creates one fresh bare quarantine for each receive-pack attempt" "In-process JGit repository wrapper"
    magrathea.sshTransport.quarantinedReceivePackRepository -> magrathea.bareRepositoryStore "Reads target objects through alternates and delegates target ref authority" "JGit/filesystem"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.sshReceivePackPolicyPort "Submits exact commands and reports distinct verified terminal outcomes" "JGit pre/post receive hooks"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.repositoryGovernance.executeGovernedReceivePackUseCase "Requests governed admission and reports verified terminal outcomes" "In-process policy port"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.governedPushAttemptPort "Hands off one stable-ID push attempt and awaits one result without ref mutation" "In-process application port" {
      tags "Planned"
    }
    magrathea.sshTransport.governedPushAttemptPort -> magrathea.repositoryGovernance.governedPushAttemptUseCase "Delegates one quarantined complete-set attempt to application orchestration" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.bareRepositoryStore "Opens stable-ID targets, promotes accepted objects, and removes quarantines" "JGit/filesystem on bounded scheduler"
    magrathea.gitRepository -> magrathea.identityAccess "Reauthorizes each proposed ref mutation and reports its outcome" "In-process application port"

    magrathea.gitRepository -> magrathea.namespaceCatalog "Delegates governed catalog and binding creation before hosted provisioning" "In-process application port"
    magrathea.namespaceCatalog -> magrathea.repositoryGovernance "Creates binding revision one after pending catalog persistence" "In-process application port"
    magrathea.gitRepository -> magrathea.repositoryGovernance "For governed repositories, requests policy decisions from current Git facts" "In-process application port"
    magrathea.codeReview -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations at execution" "In-process application port"
    magrathea.codeReview -> magrathea.namespaceCatalog "Resolves stable source and target repository identities and lifecycle state" "In-process application port"
    magrathea.codeReview -> magrathea.gitRepository "Reads tips and diffs and requests expected-ID ref updates" "In-process application port"
    magrathea.codeReview -> magrathea.repositoryGovernance "Requests mutation decisions from current review, actor, binding, and ref facts" "In-process application port"
    magrathea.repositoryGovernance -> magrathea.identityAccess "Requests identity, authorization, and platform capability decisions" "In-process application port"

    magrathea.gitRepository -> magrathea.integrationHub "Supplies exact repository, ref, and commit outcomes" "In-process application port" {
      tags "Planned"
    }
    magrathea.integrationHub -> magrathea.identityAccess "Requests current authority for integration lifecycle actions" "In-process authorization port" {
      tags "Planned"
    }
    magrathea.integrationHub -> magrathea.namespaceCatalog "Maps stable repository and group identities to external resources" "In-process ACL port" {
      tags "Planned"
    }
    magrathea.codeReview -> magrathea.integrationHub "Reads exact-commit checks and provider health for merge decisions" "In-process query port" {
      tags "Planned"
    }
    magrathea.webExperience -> magrathea.integrationHub "Uses configuration, status, links, audit, and lifecycle use cases" "In-process application port" {
      tags "Planned"
    }
    magrathea.integrationHub -> ciSystem "Delivers signed idempotent events with retry, dead-letter, and reconciliation" "HTTPS webhook/API" {
      tags "Planned"
    }
    ciSystem -> magrathea.integrationHub "Reports exact commit/build checks, status, and allowlisted deep links" "Signed HTTPS callback/API" {
      tags "Planned"
    }
    magrathea.integrationHub -> artifactService "Reconciles exact build/artifact identities, status, and allowlisted deep links" "HTTPS artifact service API" {
      tags "Planned"
    }
    artifactService -> magrathea.integrationHub "Reports lifecycle events with exact artifact digests" "Signed HTTPS webhook" {
      tags "Planned"
    }
    ciSystem -> artifactService "Publishes and consumes build outputs" "Package, artifact, and container protocols" {
      tags "Planned"
    }

    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.localCredentialExchangeRepositoryPort "Uses durable credential lookup and exact-pair limiter operations" "Reactor Mono"
    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "Checks, registers, and clears durable exact-pair login state" "Reactive port; JDBC on bounded scheduler"
    magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.identityAccess.localCredentialExchangeRepositoryPort "Implements credential lookup and exact-pair limiter operations"
    magrathea.identityAccess.localBearerAuthenticationManager -> magrathea.identityAccess.localAccessTokenValidator "Validates only the strict current-key local ES256 token profile" "Reactive JWT decoder"
    magrathea.identityAccess.localAccessTokenValidator -> magrathea.identityAccess.installationSigningKeyAdapter "Uses current P-256 verification material loaded during runtime assembly" "In-process Java call"
    magrathea.identityAccess.localBearerAuthenticationManager -> magrathea.identityAccess.localBearerPrincipalResolutionService "Resolves the validated subject before creating request authentication" "Reactor Mono"
    magrathea.identityAccess.localBearerPrincipalResolutionService -> magrathea.identityAccess.localBearerPrincipalRepositoryPort "Requests durable active immutable-administrator resolution" "Reactor Mono"
    magrathea.identityAccess.localBearerPrincipalResolutionService -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "Resolves the active immutable administrator on bounded SQLite capacity" "Reactive port; JDBC on bounded scheduler"
    magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.identityAccess.localBearerPrincipalRepositoryPort "Implements active immutable-administrator resolution"
    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.localCredentialVerificationPort "Requests stored or dummy credential verification" "Reactor Mono"
    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.argon2idLocalCredentialVerifier "Verifies the presented secret on dedicated bounded capacity" "Reactive port; Argon2id"
    magrathea.identityAccess.argon2idLocalCredentialVerifier -> magrathea.identityAccess.localCredentialVerificationPort "Implements stored-PHC and dummy verification"
    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.localAccessTokenIssuingPort "Requests a local access token only after successful verification" "Reactor Mono"
    magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.es256LocalAccessTokenIssuer "Issues an installation-scoped token after successful verification" "Reactive port; ES256"
    magrathea.identityAccess.es256LocalAccessTokenIssuer -> magrathea.identityAccess.localAccessTokenIssuingPort "Implements compact signed access-token issuance"
    magrathea.identityAccess.es256LocalAccessTokenIssuer -> magrathea.identityAccess.installationSigningKeyAdapter "Acquires the active P-256 signing material" "In-process Java call"
    magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.installationKeyStore "Loads, prepares, or atomically activates owner-only signing material" "Atomic filesystem I/O"
    magrathea.identityAccess.localAdministratorCommandAdapter -> magrathea.identityAccess.offlineLocalAdministratorRecoverySession "Opens the stopped-service recovery session with the selected secret channel" "In-process Java call"
    magrathea.identityAccess.offlineLocalAdministratorRecoverySession -> magrathea.identityAccess.ownerOnlyInstallationLock "Acquires and holds the shared installation lock for the complete operation" "Owner-only filesystem lock"
    magrathea.identityAccess.offlineLocalAdministratorRecoverySession -> magrathea.identityAccess.localAdministratorRecoveryService "Delegates one recovery and closes all bounded resources afterward" "Reactor Mono"
    magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.argon2idRecoveryCredentialHasher "Hashes a replacement secret only when beginning a new recovery" "Reactor Mono; Argon2id"
    magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.argon2idLocalCredentialVerifier "Matches a pending or committed replacement without exposing the secret" "Reactor Mono; Argon2id"
    magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.localAdministratorRecoveryRepositoryPort "Resolves pending or committed state and drives prepare, activate, and complete" "Reactor Mono"
    magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter "Executes the crash-safe cross-store recovery protocol" "Reactive port"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.localAdministratorRecoveryRepositoryPort "Implements recovery intent, activation, completion, and retry lookup"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.installationSigningKeyAdapter "Fsyncs prepared P-256 material and atomically replaces the active key" "Filesystem adapter"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.metadataStore "Stores intent, then atomically commits credential, audit, and intent deletion" "SQLite/JDBC on bounded scheduler"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.ownerOnlyInstallationLock "Requires the held owner-only installation lock for exclusive recovery"
    magrathea.identityAccess.ownerOnlyInstallationLock -> magrathea.installationLockStore "Claims and releases the shared owner-only lock state" "POSIX lock and live-process owner marker"
    magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.ownerOnlyInstallationLock "Holds the shared installation lock until Spring context shutdown" "Owner-only filesystem lock"
    magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.localAdministratorRecoveryState "Requires complete recovery state before identity beans are created" "In-process Java call"
    magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.webExperience "Allows LOCAL listener startup only after the recovery-state check passes" "Spring context initialization"
    magrathea.identityAccess.localAdministratorRecoveryState -> magrathea.metadataStore "Rejects durable intent and SQLite journal, WAL, or SHM residue" "SQLite/JDBC and filesystem inspection"
    magrathea.identityAccess.localAdministratorRecoveryState -> magrathea.installationKeyStore "Rejects prepared replacement-key residue before runtime assembly" "Owner-only filesystem inspection"
    magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.metadataStore "Reads credentials and principal bindings and stores exact-pair failure state" "SQLite/JDBC on bounded scheduler"
    magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.oidcAccessTokenDecoder "Validates the strict access-token profile before principal resolution" "Reactive JWT decoder"
    magrathea.identityAccess.oidcAccessTokenDecoder -> magrathea.identityAccess.trustedOidcIssuerClient "Uses only configured-issuer keys; never dereferences token jku or x5u" "Reactor Mono"
    magrathea.identityAccess.trustedOidcIssuerClient -> oidcIssuer "Fetches exact discovery metadata and issuer-owned JWKS within hard bounds" "Trusted HTTPS; OIDC discovery and JWKS" {
      tags "Trusted HTTPS"
    }
    magrathea.identityAccess.trustedOidcIssuerClient -> magrathea.oidcTrustStore "Authenticates issuer HTTPS with owner-only configured trust anchors" "PKCS12 trust material"
    magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.externalSubjectKey "Constructs the exact decoded issuer-subject identity after validation" "In-process Java call"
    magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.externalBearerPrincipalResolutionService "Resolves the validated exact key before creating request authentication" "Reactor Mono"
    magrathea.identityAccess.externalBearerPrincipalResolutionService -> magrathea.identityAccess.externalPrincipalBindingRepositoryPort "Requests current exact active binding resolution" "Reactor Mono"
    magrathea.identityAccess.externalBearerPrincipalResolutionService -> magrathea.identityAccess.sqliteExternalPrincipalBindingRepository "Resolves only a durable active binding to an immutable UUID" "Reactive port; JDBC on bounded scheduler"
    magrathea.identityAccess.sqliteExternalPrincipalBindingRepository -> magrathea.identityAccess.externalPrincipalBindingRepositoryPort "Implements read-only exact active binding resolution"
    magrathea.identityAccess.sqliteExternalPrincipalBindingRepository -> magrathea.metadataStore "Reads exact active issuer-subject to immutable UUID bindings" "SQLite/JDBC on bounded scheduler"
    magrathea.identityAccess -> magrathea.metadataStore "Uses behavior-focused command and authorization query adapters" "SQLite/JDBC on bounded scheduler"
    magrathea.identityAccess.localCredentialVerificationPort -> magrathea.identityAccess.argon2idBlockingWorkScheduler "Delegates Argon2id work to dedicated bounded executor" "bounded scheduler"
    magrathea.identityAccess.argon2idLocalCredentialVerifier -> magrathea.identityAccess.argon2idBlockingWorkScheduler "Runs credential verification on bounded capacity" "bounded scheduler"
    magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.identityAccess.keyGenerationBlockingWorkScheduler "Delegates key generation to dedicated bounded executor" "bounded scheduler"
    magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.identityAccess.keyReplacementBlockingWorkScheduler "Delegates key file replacement to dedicated bounded executor" "bounded scheduler"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.keyGenerationBlockingWorkScheduler "Delegates recovery key generation to bounded executor" "bounded scheduler"
    magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.keyReplacementBlockingWorkScheduler "Delegates recovery key file replacement to bounded executor" "bounded scheduler"
    magrathea.identityAccess.argon2idBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "Reports queue exhaustion" "RejectedExecutionException"
    magrathea.identityAccess.keyGenerationBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "Reports queue exhaustion" "RejectedExecutionException"
    magrathea.identityAccess.keyReplacementBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "Reports queue exhaustion" "RejectedExecutionException"
    magrathea.identityAccess.overloadGuard -> magrathea.identityAccess.localCredentialExchangeService "Maps saturation to typed Unavailability" "Reactor Mono"
    magrathea.identityAccess.overloadGuard -> magrathea.identityAccess.localAdministratorRecoveryService "Maps saturation to typed Unavailability" "Reactor Mono"
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.securityModeValidator "Validates security mode" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.listenerTransportValidator "Validates transport binding" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.oidcPreBindValidator "Validates OIDC issuer pre-bind" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.localRuntimeStartupCheck "planned: validation pass would gate listener bind; not wired today" "planned" {
      tags "Planned"
    }
    magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.securityValidationConfiguration "planned: would trigger pre-bind validation; no production caller today" "planned" {
      tags "Planned"
    }
    magrathea.identityAccess.securityModeValidator -> magrathea.identityAccess.oidcBearerAuthenticationManager "Validates OIDC mode before admission" "In-process Java call" {
      tags "Planned"
    }
    magrathea.identityAccess.securityModeValidator -> magrathea.identityAccess.localCredentialExchangeService "Validates LOCAL mode before exchange" "In-process Java call" {
      tags "Planned"
    }
    magrathea.identityAccess.listenerTransportValidator -> magrathea.webExperience.localBearerAdmissionBoundary "Validates TLS transport before bearer admission" "In-process Java call" {
      tags "Planned"
    }
    magrathea.identityAccess.oidcPreBindValidator -> magrathea.identityAccess.trustedOidcIssuerClient "Proactively fetches issuer metadata at startup" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.identityAccess "Publishes stable GroupId, ancestry, and exact canonical-route resolution" "In-process ACL port"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.localFirstCreationStatePort "Uses the shared cross-kind sibling reservation for group creation" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.namespaceCatalog.requestRepositorySummaryUseCase -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Resolves canonical route, then checks current inherited scope by stable ID" "Reactor Mono"
    magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.gitRepository.repositoryReadAuthorizationPort "Requires current route-to-UUID admission before each hosted read" "Reactor Mono"
    magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.namespaceCatalog.requestRepositorySummaryUseCase "Resolves route and current REPOSITORY_READ through the authorization port" "Reactor Mono"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.repositoryCreationAuthorizationPort "Requests repository-creation authorization" "Reactor Mono"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.currentGroupRepositoryCreationAuthorization "Checks the current positive grant on the target group ancestry" "Reactor Mono"
    magrathea.namespaceCatalog.currentGroupRepositoryCreationAuthorization -> magrathea.namespaceCatalog.repositoryCreationAuthorizationPort "Implements reactive repository-creation authorization"
    magrathea.namespaceCatalog.currentGroupRepositoryCreationAuthorization -> magrathea.namespaceCatalog.currentGroupPermissionQueryPort "Queries the deepest current positive REPOSITORY_CREATE scope" "Reactor Mono"
    magrathea.namespaceCatalog.currentGroupRepositoryCreationAuthorization -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Runs the ancestor lookup on bounded SQLite capacity" "Reactive port; JDBC on bounded scheduler"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.governanceAuthorityPorts "Resolves the installed profile and creates binding revision one" "Reactor Mono"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.namespaceCatalog.namespaceCatalogService "Creates stable identity, canonical path, lifetime family, and pending state" "Reactor Mono"
    magrathea.namespaceCatalog.governedRepositoryCreation -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Creates authoritative binding revision one after catalog persistence" "Reactive port; JGit on bounded scheduler"
    magrathea.namespaceCatalog.repositoryGovernanceQuery -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Finds governed catalog metadata by canonical path" "Reactor Mono"
    magrathea.namespaceCatalog.repositoryGovernanceQuery -> magrathea.namespaceCatalog.governanceAuthorityPorts "Resolves authoritative binding version, hash, and revision" "Reactor Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Creates hierarchy, repository, and governed-pending rows" "Reactor Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Lists repositories and resolves governed metadata through the query port" "Reactor Flux/Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Executes catalog reads and writes on bounded SQLite capacity" "Reactive port; JDBC on bounded scheduler"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Implements group, repository, positive-grant, and governed-pending writes"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Implements catalog reads and deterministic inherited read-scope selection"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.currentGroupPermissionQueryPort "Implements deepest current positive group-permission lookup"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.localFirstCreationStatePort "Implements shared reservation and catalog lifecycle operations" {
      tags "Planned"
    }
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.currentRepositoryPermissionCommandPort "Implements direct stable-ID repository permission writes"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.currentRepositoryPushAuthorityQueryPort "Implements current direct push-authority queries"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.metadataStore "Stores catalog state, direct grants, governance writability, and lifetime family" "SQLite/JDBC on bounded scheduler"
    magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase "Delegates the begin or exact-replay phase" "Reactor Mono"
    magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "Delegates RECOVERY_REQUIRED results to exact online completion" "Reactor Mono"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.identityAccess "Reauthorizes current CREATE_REPOSITORY authority against the stable parent" "In-process application port"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.namespaceCatalog.onlineVanillaCreationStatePorts "Begins or replays exact versioned creation state" "Reactor Mono"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "Executes the short atomic begin or replay transaction" "Reactive port; JDBC on bounded scheduler"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "Reauthorizes before Git verification and before SQLite completion" "In-process application port"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.onlineVanillaCreationStatePorts "Loads exact intent and requests verified atomic completion" "Reactor Mono"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "Loads exact intent and commits READY on bounded SQLite capacity" "Reactive port; JDBC on bounded scheduler"
    magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.namespaceCatalog.onlineVanillaCreationStatePorts "Implements exact begin, intent loading, and completion operations"
    magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "Stores versioned intent and atomically completes READY and exact result" "SQLite/JDBC on bounded scheduler"
    magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "Requests RepositoryId-only hosted readiness verification" "Reactor Mono"
    magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.hostedRepositoryProvisioningPort "Delegates only the retained RepositoryId" "Reactor Mono"
    magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "Verifies compatible storage on bounded Git capacity" "Reactive port"
    magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "Runs the configured Mono or terminalized Flux behind one lifecycle fence" "Spring Boot lifecycle; Reactor Mono.when"
    magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.pendingVanillaReconciliationQueryPort "Requests each fresh key-only 0..1 candidate serially" "Reactor Mono"
    magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "Executes each fresh deterministic LIMIT 1 lookup on bounded SQLite capacity" "Reactive port"
    magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.namespaceCatalog.pendingVanillaReconciliationQueryPort "Implements cold indexed one-candidate discovery"
    magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "Queries the reconciliation index deterministically with LIMIT 1" "SQLite/JDBC on bounded scheduler"
    magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "Delegates only the discovered canonical idempotency key" "Reactor Mono"
    magrathea.gitRepository.createRepositoryCollaborationUseCase -> magrathea.namespaceCatalog.governedRepositoryCreation "Delegates governed catalog and binding creation before provisioning" "Reactor Mono"
    magrathea.gitRepository.createRepositoryCollaborationUseCase -> magrathea.gitRepository.hostedRepositoryProvisioningPort "Requests idempotent provisioning by stable repository UUID" "Reactor Mono"
    magrathea.gitRepository.createRepositoryCollaborationUseCase -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "Provisions storage after governed creation returns pending state" "Reactive port"
    magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.gitRepository.hostedRepositoryProvisioningPort "Implements stable-ID hosted repository provisioning"
    magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "Creates or verifies empty reftable storage by unpadded URL-safe Base64 UUID" "JGit/filesystem on bounded scheduler"
    magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.gitRepository.hostedRepositoryReadPort "Requests bounded tree, exact-commit file, or deterministic history reads" "Reactor Mono"
    magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.gitRepository.localBareHostedRepositoryReadAdapter "Passes only stable UUID and read input after current allowance" "Reactive port"
    magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.gitRepository.hostedRepositoryReadPort "Implements immutable bounded results and closes JGit resources"
    magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.bareRepositoryStore "Reads symbolic HEAD, exact refs/objects, and proves all refs unchanged" "JGit/filesystem on dedicated bounded scheduler"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.namespaceCatalog.governanceAuthorityPorts "Implements installed-profile and binding-revision authority" "Reactive port; JGit on bounded scheduler"
    magrathea.codeReview -> magrathea.metadataStore "Uses behavior-focused pull-request command and query adapters" "SQLite/JDBC on bounded scheduler"
    magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Persists the new pull request" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Checks source-read and target-read permission" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.openPullRequestUseCase -> magrathea.namespaceCatalog "Resolves stable source and target repository identities" "In-process application port" {
      tags "Planned"
    }
    magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Updates PR status to CLOSED" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Checks close permission" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.addCommentUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Persists the comment" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.addCommentUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Checks view/comment permission" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Reads current PR, approval, check, and permission state" "Reactor Mono"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Reauthorizes merge permission at execution" "Reactor Mono"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.namespaceCatalog "Resolves stable source and target repository identities" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "Reads current source/target tips and requests expected-ID ref update" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance "Requests mutation decision from current review, actor, binding, and ref facts" "In-process application port"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestRepositoryPort "Implements PR command and query operations" "Reactive port" {
      tags "Planned"
    }
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestReadAuthorizationPort "Implements view/comment/close permission checks" "Reactive port" {
      tags "Planned"
    }
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "Stores and queries pull requests, comments, approvals, checks, merge permissions, and audit" "SQLite/JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Delegates PR command and query operations" "Reactive port" {
      tags "Planned"
    }
    magrathea.codeReview.pullRequestReadAuthorizationPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Delegates permission checks" "Reactive port" {
      tags "Planned"
    }
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requests mutation decision from current review, actor, binding, ref, and topology facts" "In-process application port"
    magrathea.codeReview.finishFeatureUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Reads PR and feature commit state" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.finishFeatureUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requests mutation decision with merge topology strategy" "In-process application port" {
      tags "Planned"
    }
    magrathea.codeReview.finishFeatureUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Records merged state and audit" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.codeReview.pullRequestRepositoryPort -> magrathea.metadataStore "Journals merge intent and completion" "SQLite/JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance -> magrathea.gitRepository.localBarePullRequestMergeAdapter "Reads source/target tips and executes merge commit" "Reactor Mono"
    magrathea.repositoryGovernance -> magrathea.gitRepository.localBareFeatureFinishAdapter "Squashes feature commits or fast-forwards target ref" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.gitRepository.localBarePullRequestMergeAdapter -> magrathea.bareRepositoryStore "Updates target ref atomically" "JGit/filesystem on bounded scheduler"
    magrathea.gitRepository.localBareFeatureFinishAdapter -> magrathea.bareRepositoryStore "Creates squash commit or fast-forwards target ref" "JGit/filesystem on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.initialProfileCatalog -> magrathea.repositoryGovernance.bundledPolicyProfileLoader "Loads the immutable initially unselected catalog in its fixed descriptor order" "Reactor Flux/Mono"
    magrathea.repositoryGovernance.bundledPolicyProfileLoader -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates and normalizes each bundled YAML profile" "Reactive port; classpath and parsing on bounded schedulers"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates untrusted policy YAML before any publication or binding side effect" "Reactive port; parsing on bounded scheduler"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Invokes only after validation passes; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.activeProfileBindingPort "Binds only after validation and publication succeed" "Reactor Mono"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates supported schema declarations before persistence" "Reactive port; parsing on bounded scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.sqliteProfileCustomizationStore "Reauthorizes and manages non-enforcing profile drafts" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves immutable binding lineage without changing it" "Reactor Mono"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Resolves published source, semantic hash, and source revision" "Reactive port; JGit on bounded scheduler"
    magrathea.repositoryGovernance.profileCustomizationUseCases -> magrathea.repositoryGovernance.publishProfileVersionUseCase "Publishes prepared draft YAML as a new immutable profile version" "Reactor Mono"
    magrathea.repositoryGovernance.sqliteProfileCustomizationStore -> magrathea.metadataStore "Stores author grants, draft lineage, edited YAML, intent, and status" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.strictPolicyYamlValidator -> magrathea.repositoryGovernance.nextSchemaCapabilityCompleteness "Passes normalized schema-v2 presence and decision facts" "In-process Java call"
    magrathea.repositoryGovernance.strictPolicyYamlValidator -> magrathea.repositoryGovernance.policyCompilerEvaluator "Compiles supported declarations through the family-neutral engine" "In-process Java call"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.semanticPolicyHash "Hashes the complete canonical semantic snapshot" "In-process Java call"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Publishes validated immutable source, hash, and compiled fields" "Reactor Mono"
    magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.boundedPolicyCompilationInspector "Inspects untrusted policy input before strict validation" "Reactor Mono; bounded scheduler"
    magrathea.repositoryGovernance.boundedPolicyCompilationInspector -> magrathea.repositoryGovernance.governanceLimitSet "Uses the named semantic bounds, canonical order, and parse/compile deadline" "In-process Java call"
    magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.governanceResourceBoundary "Submits only bounded observations or typed operational unavailability" "Reactor Mono"
    magrathea.repositoryGovernance.governanceResourceBoundary -> magrathea.repositoryGovernance.governanceLimitSet "Selects the canonical first excess and maps the context-specific resource result" "In-process Java call"
    magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Delegates only after bounded inspection is and resource-allowed" "Reactor Mono"
    magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Publishes only after bounded inspection and strict validation" "Reactor Mono"
    magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter "Acquires complete repository facts before evaluation and mutation" "Reactor Mono; bounded scheduler"
    magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter -> magrathea.repositoryGovernance.governanceLimitSet "Stops each canonical fact source at limit plus one" "In-process Java call"
    magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.governanceResourceBoundary "Submits complete facts or typed operational unavailability" "Reactor Mono"
    magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requests policy decisions only for complete resource-allowed facts" "In-process Java call"
    magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.identityAccess "Reauthorizes the mutation at execution after policy allowance" "Typed application port"
    magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.gitRepository "Delegates only after reauthorization and a second complete preflight" "Typed mutation port"
    magrathea.repositoryGovernance.governanceResourceBoundary -> magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore "Appends a bounded sanitized record for each non-allowed resource result" "Reactor Mono"
    magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore -> magrathea.metadataStore "Persists and reloads bounded sanitized resource audit records" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.publishProfileVersionUseCase -> magrathea.repositoryGovernance.optionalSigningTrustCapability "Rejects required signing when capability or material is unavailable" "Typed capability port"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Revalidates the exact binding before intent and hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Revalidates the compiled profile before intent and hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires the same family-neutral one-ref start plan" "In-process Java call"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.repositoryGovernance.lifecycleStartStateJournalPorts "Reauthorizes, resolves replay, journals intent, and records ACTIVE completion" "Reactor Mono"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.repositoryGovernance.sqliteLifecycleStartStore "Checks authorization, lifecycle absence, fingerprint, replay, and intent" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteLifecycleStartStore -> magrathea.repositoryGovernance.lifecycleStartStateJournalPorts "Implements authorization, ACTIVE snapshots, replay, intent, and completion"
    magrathea.repositoryGovernance.sqliteLifecycleStartStore -> magrathea.metadataStore "Stores start permission, intent, evidence, completion, and ACTIVE snapshot" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.gitRepository.lifecycleStartGitPorts "Inspects inventories and requests one expected-zero destination creation" "Reactor Mono"
    magrathea.repositoryGovernance.startLifecycleUseCase -> magrathea.gitRepository.localBareLifecycleStartAdapter "Creates one destination and verifies unchanged objects and other refs" "Reactive port; JGit on bounded scheduler"
    magrathea.gitRepository.localBareLifecycleStartAdapter -> magrathea.gitRepository.lifecycleStartGitPorts "Implements lifecycle-start inspection and expected-zero execution"
    magrathea.gitRepository.localBareLifecycleStartAdapter -> magrathea.bareRepositoryStore "Creates only the absent destination at the existing origin" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Revalidates the exact binding before intent and hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Revalidates the compiled schema-v2 profile before intent and hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires the same fixed-DELETE plan and ABANDONED transition" "In-process Java call"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.repositoryGovernance.lifecycleAbandonStateJournalPorts "Reauthorizes, resolves replay, and journals transition and completion" "Reactor Mono"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.repositoryGovernance.sqliteLifecycleAbandonStore "Checks authorization, snapshot, profile, source, fingerprint, replay, and intent" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteLifecycleAbandonStore -> magrathea.repositoryGovernance.lifecycleAbandonStateJournalPorts "Implements authorization, snapshots, replay, transition, audit, and completion"
    magrathea.repositoryGovernance.sqliteLifecycleAbandonStore -> magrathea.metadataStore "Stores abandonment permission, intent, evidence, transition, and audit" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.gitRepository.lifecycleAbandonGitPorts "Inspects inventories and requests one expected-ID source deletion" "Reactor Mono"
    magrathea.repositoryGovernance.abandonLifecycleUseCase -> magrathea.gitRepository.localBareLifecycleAbandonAdapter "Deletes one source and verifies other refs, objects, and deleted tip" "Reactive port; JGit on bounded scheduler"
    magrathea.gitRepository.localBareLifecycleAbandonAdapter -> magrathea.gitRepository.lifecycleAbandonGitPorts "Implements source inspection and validated expected-ID deletion"
    magrathea.gitRepository.localBareLifecycleAbandonAdapter -> magrathea.bareRepositoryStore "Deletes only the expected source and preserves other refs and objects" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Revalidates the exact binding around intent and after hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Revalidates the compiled profile around intent and after hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires the exact generic release-completion plan and explanation" "In-process Java call"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.repositoryGovernance.releaseFinishStateJournalPorts "Loads release state, gates, permission, replay, intent, and completion" "Reactor Mono"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.repositoryGovernance.sqliteReleaseFinishStore "Checks current state around intent and records FINISHED and COMPLETED" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteReleaseFinishStore -> magrathea.repositoryGovernance.releaseFinishStateJournalPorts "Implements release state, authorization, replay, intent, and completion"
    magrathea.repositoryGovernance.sqliteReleaseFinishStore -> magrathea.metadataStore "Stores release lifecycle, gates, permission, intent, completion, and evidence" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.gitRepository.releaseFinishGitPorts "Inspects hosted facts and executes the reauthorized release plan" "Reactor Mono"
    magrathea.repositoryGovernance.finishReleaseUseCase -> magrathea.gitRepository.localBareReleaseFinishAdapter "Requests and verifies the validated four-ref release transaction" "Reactive port; JGit on bounded scheduler"
    magrathea.gitRepository.localBareReleaseFinishAdapter -> magrathea.gitRepository.releaseFinishGitPorts "Implements release-Git inspection and validated compound execution"
    magrathea.gitRepository.localBareReleaseFinishAdapter -> magrathea.bareRepositoryStore "Creates release merges and tag, then atomically updates four refs" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Revalidates the exact binding around intent and after hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Revalidates the compiled profile around intent and after hosted Git" "Reactor Mono"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Resolves the selector and requires the exact hotfix-completion plan" "In-process Java call"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.repositoryGovernance.hotfixFinishStateJournalPorts "Loads identity, hotfix state, selector, gates, replay, intent, and completion" "Reactor Mono"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.repositoryGovernance.sqliteHotfixFinishStore "Checks identity and state around intent and records FINISHED and COMPLETED" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteHotfixFinishStore -> magrathea.repositoryGovernance.hotfixFinishStateJournalPorts "Implements identity, hotfix state, authorization, replay, and journal boundaries"
    magrathea.repositoryGovernance.sqliteHotfixFinishStore -> magrathea.metadataStore "Stores hotfix lifecycle, selector, gates, permission, intent, and evidence" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.gitRepository.hotfixFinishGitPorts "Inspects hosted facts and executes the selector-resolved hotfix plan" "Reactor Mono"
    magrathea.repositoryGovernance.finishHotfixUseCase -> magrathea.gitRepository.localBareHotfixFinishAdapter "Requests and verifies the validated four-ref hotfix transaction" "Reactive port; JGit on bounded scheduler"
    magrathea.gitRepository.localBareHotfixFinishAdapter -> magrathea.gitRepository.hotfixFinishGitPorts "Implements hotfix-Git inspection and validated compound execution"
    magrathea.gitRepository.localBareHotfixFinishAdapter -> magrathea.bareRepositoryStore "Creates hotfix merges and tag, then atomically updates four refs" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves the current exact binding revision" "Reactor Mono"
    magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves the exact immutable compiled profile" "Reactor Mono"
    magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Evaluates the raw command set before mutation" "In-process Java call"
    magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase -> magrathea.repositoryGovernance.persistRawReceivePackDenialAuditPort "Records exact command-level policy evidence before denial" "Reactor Mono"
    magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase -> magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore "Persists transactional raw policy-denial evidence" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.currentPushRepositoryAuthorityPort "Re-reads direct permission and writable state by stable UUID" "Reactor Mono"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Resolves current push authority on bounded SQLite capacity" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.governanceIntegrityQuarantinePort "Checks the repository-scoped integrity fence before authority verification" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore "Checks or atomically activates quarantine before generic denial" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification "Requires pinned verified authority before audit, evaluation, or Git effects" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Reads one pinned existing commit without creation or projection fallback" "Reactive port; JGit on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Strictly recompiles source and verifies normalized semantics" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Evaluates the complete command set against verified policy" "In-process Java call"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.acceptedReceivePackAuditPort "Records intent before allowance and verified terminal outcome after JGit" "Reactor Mono"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore "Persists intent and verified terminal outcome" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore -> magrathea.repositoryGovernance.acceptedReceivePackAuditPort "Implements receive-pack intent and terminal journaling"
    magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore -> magrathea.metadataStore "Stores intent, completion, and stale terminal overlay" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore -> magrathea.repositoryGovernance.governanceIntegrityQuarantinePort "Implements repository-scoped fence lookup and atomic quarantine activation" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore -> magrathea.metadataStore "Stores the quarantine overlay and bounded operator evidence atomically" "SQLite/JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.receivePackPermissionDenialAuditPort "Records sanitized DENIED_PERMISSION before returning denial" "Reactor Mono"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore "Requests transactional stable-UUID permission-denial evidence" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore -> magrathea.repositoryGovernance.receivePackPermissionDenialAuditPort "Implements transactional permission-denial audit and reload"
    magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore -> magrathea.metadataStore "Atomically stores denial headers and ordered exact commands" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.persistRawReceivePackDenialAuditPort "Records exact command-level policy evidence before returning denial" "Reactor Mono"
    magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore "Commits raw policy denial before control returns to JGit" "Reactive port; JDBC on bounded scheduler"
    magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore -> magrathea.repositoryGovernance.persistRawReceivePackDenialAuditPort "Implements transactional raw policy-denial persistence"
    magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore -> magrathea.metadataStore "Atomically stores exact command policy decisions and diagnostics" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.namespaceCatalog.currentRepositoryPushAuthorityQueryPort "Resolves and revalidates current stable-ID push authority" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves and revalidates the current exact binding revision" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves and revalidates the exact immutable compiled profile" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Evaluates every command in the complete set before mutation" "In-process Java call" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.repositoryGovernance.pushMutationJournalPorts "Checks the universal fence and records denied or accepted attempt state" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.repositoryGovernance.sqlitePushMutationJournal "Persists denied audit, fence, and reconciliation state" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.sqlitePushMutationJournal -> magrathea.repositoryGovernance.pushMutationJournalPorts "Implements audit, universal fence, and reconciliation state" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.sqlitePushMutationJournal -> magrathea.metadataStore "Stores denied audit, mutation fence, and reconciliation state" "SQLite/JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.gitRepository.hostedPushQuarantinePort "Stages first; requests denial cleanup or one accepted server-atomic transaction" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.governedPushAttemptUseCase -> magrathea.gitRepository.localBareQuarantinedPushAdapter "Uses the sole JGit quarantine, cleanup, promotion, and ref-mutation adapter" "Reactive port" {
      tags "Planned"
    }
    magrathea.gitRepository.localBareQuarantinedPushAdapter -> magrathea.gitRepository.hostedPushQuarantinePort "Implements quarantine, denial cleanup, promotion, and atomic expected-ID refs" "JGit" {
      tags "Planned"
    }
    magrathea.gitRepository.localBareQuarantinedPushAdapter -> magrathea.bareRepositoryStore "Stages objects, cleans denial, promotes acceptance, and updates refs atomically" "JGit/filesystem on bounded scheduler" {
      tags "Planned"
    }
    magrathea.gitRepository -> magrathea.repositoryGovernance.pushMutationJournalPorts "Rejects repository mutations while a push outcome needs reconciliation" "Typed admission port" {
      tags "Planned"
    }
    magrathea.codeReview -> magrathea.gitRepository.crossRepositoryObjectTransfer "Submits contribution, review, source-tip, and target-tip facts" "Typed application port"
    magrathea.gitRepository.crossRepositoryObjectTransfer -> magrathea.namespaceCatalog "Resolves distinct hosted identities and rejects external locators" "In-process application port"
    magrathea.gitRepository.crossRepositoryObjectTransfer -> magrathea.identityAccess "Reauthorizes source-read and target-merge permissions" "In-process application port"
    magrathea.gitRepository.crossRepositoryObjectTransfer -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requests a bounded merge plan from current review, auth, ref, and object facts" "In-process Java call"
    magrathea.gitRepository.crossRepositoryObjectTransfer -> magrathea.bareRepositoryStore "Transfers the bounded source closure through target quarantine" "JGit/filesystem on bounded scheduler"
    magrathea.webExperience -> magrathea.repositoryGovernance.migrationCoordinator "Submits an acknowledged post-R1 profile-family migration command" "Typed application port"
    magrathea.repositoryGovernance.migrationCoordinator -> magrathea.identityAccess "Reauthorizes the actor and exact migration capability" "In-process application port"
    magrathea.repositoryGovernance.migrationCoordinator -> magrathea.repositoryGovernance.policyCompilerEvaluator "Validates the migration edge, snapshot, effect plan, and target conformance" "In-process Java call"
    magrathea.repositoryGovernance.migrationCoordinator -> magrathea.repositoryGovernance.migrationFenceRecoveryState "Persists PREPARED and the fence, then records completion or quarantine" "Reactor Mono"
    magrathea.repositoryGovernance.migrationCoordinator -> magrathea.gitRepository.fencedMigrationGitPort "Stages bounded objects and applies exact marked ref effects" "Reactor Mono"
    magrathea.repositoryGovernance.migrationCoordinator -> magrathea.repositoryGovernance.migrationBindingRevisionPort "Appends the target binding by logical compare-and-set" "Reactor Mono"
    magrathea.repositoryGovernance.migrationRecoveryReconciler -> magrathea.repositoryGovernance.migrationFenceRecoveryState "Scans open intents and records completion, abandonment, or quarantine" "Reactor Mono"
    magrathea.repositoryGovernance.migrationRecoveryReconciler -> magrathea.gitRepository.fencedMigrationGitPort "Completes or safely inverts pre-binding marked Git state" "Reactor Mono"
    magrathea.repositoryGovernance.migrationRecoveryReconciler -> magrathea.repositoryGovernance.migrationBindingRevisionPort "Completes only the preauthorized binding append" "Reactor Mono"
    magrathea.repositoryGovernance.migrationFenceRecoveryState -> magrathea.metadataStore "Stores the fence, intent, plans, recovery evidence, and quarantine state" "JDBC on bounded scheduler"
    magrathea.gitRepository -> magrathea.repositoryGovernance.migrationFenceRecoveryState "Checks the fence and rejects mediated mutations while it is open" "Typed admission port"
    magrathea.gitRepository.fencedMigrationGitPort -> magrathea.bareRepositoryStore "Applies or inspects exact protected-marker ref transactions" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.migrationBindingRevisionPort "Implements migration binding append and resolution with Governance Git CAS" "Reactive port; JGit on bounded scheduler"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.identityAccess "Requests bootstrap authorization" "Synchronous authorization port"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves and pins the exact binding revision, family, version, and hash" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves the immutable profile and reconstructs its compiled snapshot" "Reactor Mono"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Requires policy allowance and verifies the expected bootstrap snapshot" "In-process Java call"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Checks atomic-ref capability and requests exact typed initialization" "Reactor Mono"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.gitRepository.hostedRepositoryBootstrapPort "Implements capability checks, atomic initialization, and snapshot evidence"
    magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter -> magrathea.bareRepositoryStore "Creates the seed commit and declared refs atomically" "JGit/filesystem on bounded scheduler"
    magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase -> magrathea.repositoryGovernance.bootstrapProvenancePort "Resolves replay and records failure or verified provenance and activation" "Reactor Mono"
    magrathea.repositoryGovernance.sqliteBootstrapProvenanceStore -> magrathea.repositoryGovernance.bootstrapProvenancePort "Implements idempotency, provenance, failure evidence, and activation"
    magrathea.repositoryGovernance.sqliteBootstrapProvenanceStore -> magrathea.metadataStore "Stores bootstrap evidence and atomically changes pending to writable" "SQLite/JDBC on bounded scheduler"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Implements immutable profile publication and resolution"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Implements initial binding creation and current binding resolution"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Loads complete authority and replaces only fully verified projections" "Reactor Mono"
    magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase -> magrathea.repositoryGovernance.policyCompilerEvaluator "Reconstructs persisted declarations and recomputes semantic hashes" "In-process Java call"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements authoritative profile and binding enumeration after restart"
    magrathea.repositoryGovernance.policyProjections -> magrathea.repositoryGovernance.governanceProjectionRebuildPorts "Implements atomic projection replacement and projected reads"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.governanceGitStore "Reads and writes authoritative profile and binding records with CAS" "JGit/filesystem access on dedicated governance-git Scheduler"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves immutable profiles for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves active binding revisions for Git mutation evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "Consumes verified projections while Governance Git remains authoritative"
    magrathea.repositoryGovernance -> magrathea.metadataStore "Stores mutable authorization, journal, audit, and customization state" "JDBC on bounded scheduler"
    magrathea.repositoryGovernance.profilePreviewPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves exact profile definition and compiled snapshot" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.profilePreviewPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves current binding revision context" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.semanticDiffPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves source and candidate profile versions" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.semanticDiffPort -> magrathea.repositoryGovernance.policyCompilerEvaluator "Computes semantic diff between two profile versions" "In-process Java call" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Resolves candidate profile definition" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Resolves current binding and snapshot facts" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.policyCompilerEvaluator "Evaluates snapshot conformance against candidate profile" "In-process Java call" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Queries binding revision history" "Reactor Mono" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore "Queries accepted push audit records" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore "Queries permission denial audit records" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore "Queries raw policy denial audit records" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }
    magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore "Queries resource admission audit records" "Reactive port; JDBC on bounded scheduler" {
      tags "Planned"
    }

    production = deploymentEnvironment "Production - Single Node" {
      singleApplicationHost = deploymentNode "Single Application Host" "Operator-managed host for mutually exclusive live runtime and offline recovery processes." "Server operating system TBD" {
        liveApplicationProcess = deploymentNode "Magrathea Git Live Application Process" "Co-deploys seven backend contexts and owns the installation lock for the full Spring context lifecycle." "Java 21 JVM; Spring Boot 4; Reactor bounded schedulers" {
          liveIdentityAccess = containerInstance magrathea.identityAccess
          liveNamespaceCatalog = containerInstance magrathea.namespaceCatalog
          liveGitRepository = containerInstance magrathea.gitRepository
          liveRepositoryGovernance = containerInstance magrathea.repositoryGovernance
          liveSshTransport = containerInstance magrathea.sshTransport
          liveCodeReview = containerInstance magrathea.codeReview
          liveWebExperience = containerInstance magrathea.webExperience
        }

        offlineRecoveryProcess = deploymentNode "Offline Local Administrator Recovery Process" "Runs the packaged command without a listener and exits after releasing the installation lock." "Java 21 one-shot CLI process; bounded recovery scheduler" {
          recoveryIdentityAccess = containerInstance magrathea.identityAccess
        }

        installationDataDirectory = deploymentNode "Owner-Only Installation Data Directory" "Provides no-symlink OS-local custody and the shared live-process installation lock." "Owner-only POSIX filesystem directory" {
          installationLockBoundary = deploymentNode "Installation Lock Boundary" "Owner-only lock file and live-process marker shared by runtime and recovery." "POSIX filesystem coordination state" {
            containerInstance magrathea.installationLockStore
          }

          deploymentNode "Durable Metadata Volume" "Durable SQLite storage for catalog, access, audit, quarantine evidence, recovery intent, and journals." "Local durable filesystem; SQLite database and recovery journal files" {
            containerInstance magrathea.metadataStore
          }

          deploymentNode "Installation Signing-Key Volume" "Owner-only custody for one active P-256 key pair and crash-safe prepared replacement." "Local filesystem; atomic no-symlink key replacement" {
            containerInstance magrathea.installationKeyStore
          }

          deploymentNode "OIDC Issuer Trust Volume" "Owner-only custody for configured issuer HTTPS trust anchors." "Local filesystem; owner-only PKCS12 trust store" {
            containerInstance magrathea.oidcTrustStore
          }
        }

        deploymentNode "Private Governance Volume" "Private volume for authoritative profile and binding history in Governance Git." "Private filesystem/volume; bare Git repository" "Accepted Direction" {
          containerInstance magrathea.governanceGitStore
        }

        deploymentNode "Durable Hosted Repository Volume" "Hosts stable-UUID reftable targets and transient fresh bare receive-pack quarantines deleted after each attempt." "Durable filesystem/volume; JGit reftable-backed bare repositories" {
          containerInstance magrathea.bareRepositoryStore
        }
      }
    }

  }

  views {
    systemContext magrathea "SystemContext" {
      title "C1 System Context: Magrathea Git"
      description "Shows users, installation operations, client and identity systems, and external CI and artifact authorities around Magrathea Git."
      include collaborator
      include administrator
      include installationOperator
      include gitClient
      include apiClient
      include oidcIssuer
      include ciSystem
      include artifactService
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Magrathea Git"
      description "Shows bounded contexts, presentation and trust boundaries, durable stores, and provider-neutral external CI and artifact integration."
      include collaborator
      include administrator
      include installationOperator
      include gitClient
      include apiClient
      include oidcIssuer
      include ciSystem
      include artifactService
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.gitRepository
      include magrathea.repositoryGovernance
      include magrathea.sshTransport
      include magrathea.codeReview
      include magrathea.integrationHub
      include magrathea.browserFrontend
      include magrathea.webExperience
      include magrathea.metadataStore
      include magrathea.installationKeyStore
      include magrathea.installationLockStore
      include magrathea.oidcTrustStore
      include magrathea.governanceGitStore
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    container magrathea "ExternalIntegrationBoundary" {
      title "C2 External CI and Artifact Integration Boundary"
      description "Shows the provider-neutral Integration Hub as Magrathea's ACL between stable local identities and external CI execution and artifact-storage authorities."
      include ciSystem
      include artifactService
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.gitRepository
      include magrathea.codeReview
      include magrathea.integrationHub
      include magrathea.webExperience
      autoLayout lr
    }

    component magrathea.identityAccess "IdentityAccessComponents" {
      title "C3 Identity and Access: Local Credential Exchange"
      description "Shows durable exact-pair admission, Argon2id verification, and ES256 issuance with owner-only installation signing material."
      include administrator
      include magrathea.webExperience.localCredentialExchangeHttpAdapter
      include magrathea.identityAccess.localCredentialExchangeService
      include magrathea.identityAccess.localCredentialExchangeRepositoryPort
      include magrathea.identityAccess.localCredentialVerificationPort
      include magrathea.identityAccess.localAccessTokenIssuingPort
      include magrathea.identityAccess.sqliteLocalCredentialExchangeRepository
      include magrathea.identityAccess.argon2idLocalCredentialVerifier
      include magrathea.identityAccess.es256LocalAccessTokenIssuer
      include magrathea.identityAccess.installationSigningKeyAdapter
      include magrathea.metadataStore
      include magrathea.installationKeyStore
      autoLayout lr
    }

    component magrathea.identityAccess "LocalAdministratorRecoveryComponents" {
      title "C3 Identity and Access: Offline Local Administrator Recovery"
      description "Shows packaged secret dispatch, exclusive lifecycle locking, crash-safe key replacement, SQLite completion, retries, and pre-bind refusal."
      include installationOperator
      include magrathea.identityAccess.localAdministratorCommandAdapter
      include magrathea.identityAccess.offlineLocalAdministratorRecoverySession
      include magrathea.identityAccess.localAdministratorRecoveryService
      include magrathea.identityAccess.localAdministratorRecoveryRepositoryPort
      include magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter
      include magrathea.identityAccess.argon2idRecoveryCredentialHasher
      include magrathea.identityAccess.argon2idLocalCredentialVerifier
      include magrathea.identityAccess.installationSigningKeyAdapter
      include magrathea.identityAccess.ownerOnlyInstallationLock
      include magrathea.installationLockStore
      include magrathea.identityAccess.localRuntimeStartupCheck
      include magrathea.identityAccess.localAdministratorRecoveryState
      include magrathea.webExperience
      include magrathea.metadataStore
      include magrathea.installationKeyStore
      autoLayout lr
    }

    component magrathea.identityAccess "LocalBearerAdmissionComponents" {
      title "C3 Identity and Access: Strict Local Bearer Admission"
      description "Shows exact current-key ES256 validation and durable immutable-principal resolution before request-scoped authentication."
      include administrator
      include magrathea.webExperience.localBearerAdmissionBoundary
      include magrathea.identityAccess.localBearerAuthenticationManager
      include magrathea.identityAccess.localAccessTokenValidator
      include magrathea.identityAccess.localBearerPrincipalResolutionService
      include magrathea.identityAccess.localBearerPrincipalRepositoryPort
      include magrathea.identityAccess.sqliteLocalCredentialExchangeRepository
      include magrathea.identityAccess.installationSigningKeyAdapter
      include magrathea.metadataStore
      include magrathea.installationKeyStore
      autoLayout lr
    }

    component magrathea.identityAccess "OidcBearerAdmissionComponents" {
      title "C3 Identity and Access: Strict OIDC Bearer Admission"
      description "Shows trusted issuer acquisition, strict RFC 9068 validation, exact external-subject identity, and durable active UUID binding resolution."
      include apiClient
      include oidcIssuer
      include magrathea.webExperience.oidcBearerAdmissionBoundary
      include magrathea.identityAccess.oidcBearerAuthenticationManager
      include magrathea.identityAccess.oidcAccessTokenDecoder
      include magrathea.identityAccess.trustedOidcIssuerClient
      include magrathea.identityAccess.externalSubjectKey
      include magrathea.identityAccess.externalBearerPrincipalResolutionService
      include magrathea.identityAccess.externalPrincipalBindingRepositoryPort
      include magrathea.identityAccess.sqliteExternalPrincipalBindingRepository
      include magrathea.metadataStore
      include magrathea.oidcTrustStore
      autoLayout lr
    }

    component magrathea.webExperience "WebExperienceComponents" {
      title "C3 Web Experience API: Local Authentication"
      description "Shows anonymous HAL discovery, local credential exchange, and bearer-only request-scoped admission with generic failures."
      include administrator
      include magrathea.webExperience.localCredentialExchangeHttpAdapter
      include magrathea.webExperience.localBearerAdmissionBoundary
      include magrathea.identityAccess.localCredentialExchangeService
      include magrathea.identityAccess.localBearerAuthenticationManager
      autoLayout lr
    }

    component magrathea.webExperience "OidcWebExperienceComponents" {
      title "C3 Web Experience API: Stateless OIDC Resource Server"
      description "Shows Authorization Bearer admission, uniform authentication and admission failures, and the authenticated API root without LOCAL or session paths."
      include apiClient
      include magrathea.webExperience.oidcBearerAdmissionBoundary
      include magrathea.webExperience.oidcApiHttpAdapter
      include magrathea.identityAccess.oidcBearerAuthenticationManager
      autoLayout lr
    }

    component magrathea.webExperience "WebExperienceRestApiComponents" {
      title "C3 Web Experience API: Same-Origin HAL and Problem Responses"
      description "Shows production SPA delivery, bearer-admitted local-first HAL operations, the repository code-view and namespace-catalog REST handlers, authorization-filtered discovery, and safe RFC 9457 responses."
      include apiClient
      include administrator
      include magrathea.browserFrontend.frontendShell
      include magrathea.browserFrontend.localFirstBrowserPorts
      include magrathea.browserFrontend.halClient
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.vanillaViews
      include magrathea.webExperience.localCredentialExchangeHttpAdapter
      include magrathea.webExperience.localBearerAdmissionBoundary
      include magrathea.webExperience.sameOriginApplicationHttpAdapter
      include magrathea.webExperience.restApiRootHandler
      include magrathea.webExperience.problemBuilder
      include magrathea.webExperience.restApiAuthorizationPort
      include magrathea.webExperience.repositoryBrowsingRestHandler
      include magrathea.webExperience.namespaceCatalogRestHandler
      include magrathea.webExperience.localAuthenticationConfiguration
      include magrathea.webExperience.oidcBearerAdmissionBoundary
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator
      include magrathea.gitRepository.repositoryBrowsingUseCases
      include magrathea.gitRepository.repositoryReadAuthorizationPort
      include magrathea.identityAccess
      autoLayout lr
    }

    component magrathea.webExperience "WebExperiencePolicyPanelComponents" {
      title "C3 Web Experience API: Policy Panel REST Handler"
      description "Shows planned policy panel REST handler with authorization port and four read-only governance query ports."
      include apiClient
      include magrathea.webExperience.policyPanelHandler
      include magrathea.webExperience.policyPanelAuthorizationPort
      include magrathea.repositoryGovernance.profilePreviewPort
      include magrathea.repositoryGovernance.semanticDiffPort
      include magrathea.repositoryGovernance.conformanceReportPort
      include magrathea.repositoryGovernance.policyHistoryPort
      include magrathea.identityAccess
      autoLayout lr
    }

    component magrathea.namespaceCatalog "NamespaceCatalogComponents" {
      title "C3 Namespace Catalog: Stable Identity, Permissions, and Repository Kinds"
      description "Shows stable GroupId routes, bounded navigation, sibling reservations, current grants, explicit repository kinds, governed bindings, and durable creation state."
      include magrathea.namespaceCatalog.requestRepositorySummaryUseCase
      include magrathea.namespaceCatalog.governedRepositoryCreation
      include magrathea.namespaceCatalog.repositoryCreationAuthorizationPort
      include magrathea.namespaceCatalog.currentGroupRepositoryCreationAuthorization
      include magrathea.namespaceCatalog.currentGroupPermissionQueryPort
      include magrathea.namespaceCatalog.repositoryGovernanceQuery
      include magrathea.namespaceCatalog.governanceAuthorityPorts
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.namespaceCatalog.namespaceCatalogCommandPort
      include magrathea.namespaceCatalog.namespaceCatalogQueryPort
      include magrathea.namespaceCatalog.localFirstCreationStatePort
      include magrathea.namespaceCatalog.currentRepositoryPermissionCommandPort
      include magrathea.namespaceCatalog.currentRepositoryPushAuthorityQueryPort
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      autoLayout lr
    }

    component magrathea.sshTransport "SshTransportComponents" {
      title "C3 SSH Transport: Restricted Git Services"
      description "Shows strict service admission and one-command JGit receive-pack with fresh bare quarantine, target object alternates, and JGit-owned target refs."
      include gitClient
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.sshTransport.publicKeySshSessionAuthentication
      include magrathea.sshTransport.restrictedSshGitCommandBoundary
      include magrathea.sshTransport.authorizeSshGitServiceUseCase
      include magrathea.sshTransport.localBareSshGitProtocolAdapter
      include magrathea.sshTransport.quarantinedReceivePackRepository
      include magrathea.sshTransport.sshReceivePackPolicyPort
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.browserFrontend "BrowserFrontendComponents" {
      title "C3 Browser Frontend: Graphical SPA and Repository Policy Experiences"
      description "Shows the vanilla namespace and repository SPA, memory-held API credentials, canonical routes, local assets, and the separate React repository Policy boundary."
      include collaborator
      include administrator
      include magrathea.browserFrontend.frontendShell
      include magrathea.browserFrontend.localFirstUi
      include magrathea.browserFrontend.localFirstBrowserPorts
      include magrathea.browserFrontend.repositoryPolicyUi
      include magrathea.browserFrontend.repositoryPolicyState
      include magrathea.browserFrontend.repositoryPolicyPorts
      include magrathea.browserFrontend.vanillaShell
      include magrathea.browserFrontend.inMemoryBearerState
      include magrathea.browserFrontend.halClient
      include magrathea.browserFrontend.routeState
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.vanillaViews
      include magrathea.browserFrontend.iconAssetCatalog
      include magrathea.webExperience.restApiRootHandler
      include magrathea.webExperience.localCredentialExchangeHttpAdapter
      include magrathea.webExperience.localBearerAdmissionBoundary
      include magrathea.webExperience.sameOriginApplicationHttpAdapter
      autoLayout lr
    }

    component magrathea.browserFrontend "BrowserRepositoryWorkspaceComponents" {
      title "C3 Browser Frontend: Canonical Repository Workspace"
      description "Shows canonical history restoration, independently settled repository reads, stale-result rejection, immutable widget projection, local assets, and the isolated test-bearer seam."
      include administrator
      include magrathea.browserFrontend.vanillaShell
      include magrathea.browserFrontend.ephemeralTestBearerBootstrap
      include magrathea.browserFrontend.inMemoryBearerState
      include magrathea.browserFrontend.routeState
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.repositoryLoadCoordinator
      include magrathea.browserFrontend.halClient
      include magrathea.browserFrontend.repositoryWidgetProjection
      include magrathea.browserFrontend.vanillaViews
      include magrathea.browserFrontend.iconRegistry
      include magrathea.browserFrontend.iconAssetCatalog
      include magrathea.webExperience.localBearerAdmissionBoundary
      include magrathea.webExperience.repositoryBrowsingRestHandler
      include magrathea.webExperience.namespaceCatalogRestHandler
      autoLayout lr
    }

    component magrathea.gitRepository "GitRepositoryCreationComponents" {
      title "C3 Git Repository Service: Governed Repository Creation"
      description "Shows non-atomic governed creation followed by idempotent empty hosted storage provisioning from stable repository identity."
      include magrathea.namespaceCatalog.governedRepositoryCreation
      include magrathea.gitRepository.createRepositoryCollaborationUseCase
      include magrathea.gitRepository.hostedRepositoryProvisioningPort
      include magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.namespaceCatalog "VanillaRepositoryCreationComponents" {
      title "C3 Namespace Catalog: Recoverable Online VANILLA Repository Creation"
      description "Shows cold Mono 0..1 for default or configured limit 1 and explicit 2..32 finite serial Flux cycles under one lifecycle deadline/quiescence fence; SQLite and JGit remain the only authorities."
      include magrathea.webExperience.sameOriginApplicationHttpAdapter
      include magrathea.identityAccess
      include magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase
      include magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator
      include magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase
      include magrathea.namespaceCatalog.onlineVanillaCreationStatePorts
      include magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter
      include magrathea.namespaceCatalog.hostedRepositoryReadinessAcl
      include magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter
      include magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler
      include magrathea.namespaceCatalog.pendingVanillaReconciliationQueryPort
      include magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter
      include magrathea.gitRepository.hostedRepositoryProvisioningPort
      include magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter
      include magrathea.metadataStore
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "RepositoryBrowsingComponents" {
      title "C3 Git Repository Service: Authorized Immutable Browsing"
      description "Shows per-read route-to-UUID admission, UUID-only Git access, captured-commit tree/file reads, finite deterministic all-parent history, tree/history COMPLETE/TRUNCATED results, resource closure, and unchanged-ref proof."
      include collaborator
      include magrathea.webExperience
      include magrathea.namespaceCatalog.requestRepositorySummaryUseCase
      include magrathea.namespaceCatalog.namespaceCatalogQueryPort
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.gitRepository.repositoryBrowsingUseCases
      include magrathea.gitRepository.repositoryReadAuthorizationPort
      include magrathea.gitRepository.hostedRepositoryReadPort
      include magrathea.gitRepository.localBareHostedRepositoryReadAdapter
      include magrathea.metadataStore
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "GitRepositoryComponents" {
      title "C3 Git Repository Service: Bootstrap and Lifecycle Ref Effects"
      description "Shows exact bootstrap and lifecycle ref effects, capability checks, compare-and-set updates, and hosted storage boundaries."
      include magrathea.repositoryGovernance.initializeGovernedRepositoryUseCase
      include magrathea.repositoryGovernance.startLifecycleUseCase
      include magrathea.repositoryGovernance.abandonLifecycleUseCase
      include magrathea.repositoryGovernance.finishReleaseUseCase
      include magrathea.repositoryGovernance.finishHotfixUseCase
      include magrathea.gitRepository.hostedRepositoryBootstrapPort
      include magrathea.gitRepository.localBareHostedRepositoryBootstrapAdapter
      include magrathea.gitRepository.lifecycleStartGitPorts
      include magrathea.gitRepository.localBareLifecycleStartAdapter
      include magrathea.gitRepository.lifecycleAbandonGitPorts
      include magrathea.gitRepository.localBareLifecycleAbandonAdapter
      include magrathea.gitRepository.releaseFinishGitPorts
      include magrathea.gitRepository.localBareReleaseFinishAdapter
      include magrathea.gitRepository.hotfixFinishGitPorts
      include magrathea.gitRepository.localBareHotfixFinishAdapter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.sshTransport "ReceivePackMechanicsComponents" {
      title "C3 SSH Transport: JGit Receive-Pack Mechanics"
      description "Shows one-command JGit ingestion into fresh bare quarantine, target alternates and ref authority, accepted promotion, cleanup, and verified terminal outcomes."
      include magrathea.sshTransport.localBareSshGitProtocolAdapter
      include magrathea.sshTransport.quarantinedReceivePackRepository
      include magrathea.sshTransport.sshReceivePackPolicyPort
      include magrathea.repositoryGovernance.executeGovernedReceivePackUseCase
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "GitRepositoryPushComponents" {
      title "C3 Git Repository Service: Quarantined Push Mechanics"
      description "Future universal safety: recoverable promotion, durable fencing and reconciliation, and one server-mandatory atomic multi-command ref transaction."
      include magrathea.sshTransport.governedPushAttemptPort
      include magrathea.repositoryGovernance.governedPushAttemptUseCase
      include magrathea.repositoryGovernance.pushMutationJournalPorts
      include magrathea.gitRepository.hostedPushQuarantinePort
      include magrathea.gitRepository.localBareQuarantinedPushAdapter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "RepositoryGovernanceComponents" {
      title "C3 Repository Governance: Exact Authority, Generic Compilation, and Durable Lifecycle Orchestration"
      description "Shows profile authority, canonical compilation, resource admission, lifecycle orchestration, journals, and disposable projections."

      include magrathea.repositoryGovernance.initialProfileCatalog
      include magrathea.repositoryGovernance.bundledPolicyProfileLoader
      include magrathea.repositoryGovernance.profileSelection
      include magrathea.repositoryGovernance.semanticPolicyHash
      include magrathea.repositoryGovernance.publicPolicyAuthoringService
      include magrathea.repositoryGovernance.publishProfileVersionUseCase
      include magrathea.repositoryGovernance.profileCustomizationUseCases
      include magrathea.repositoryGovernance.sqliteProfileCustomizationStore
      include magrathea.repositoryGovernance.strictPolicyYamlValidator
      include magrathea.repositoryGovernance.nextSchemaCapabilityCompleteness
      include magrathea.repositoryGovernance.governanceLimitSet
      include magrathea.repositoryGovernance.governanceResourceBoundary
      include magrathea.repositoryGovernance.boundedPolicyPublicationService
      include magrathea.repositoryGovernance.boundedPolicyCompilationInspector
      include magrathea.repositoryGovernance.boundedRepositoryMutationService
      include magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter
      include magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore
      include magrathea.repositoryGovernance.profileVersionPublicationPort
      include magrathea.repositoryGovernance.activeProfileBindingPort
      include magrathea.repositoryGovernance.rebuildGovernanceProjectionsUseCase
      include magrathea.repositoryGovernance.governanceProjectionRebuildPorts
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.startLifecycleUseCase
      include magrathea.repositoryGovernance.lifecycleStartStateJournalPorts
      include magrathea.repositoryGovernance.sqliteLifecycleStartStore
      include magrathea.gitRepository.lifecycleStartGitPorts
      include magrathea.gitRepository.localBareLifecycleStartAdapter
      include magrathea.repositoryGovernance.abandonLifecycleUseCase
      include magrathea.repositoryGovernance.lifecycleAbandonStateJournalPorts
      include magrathea.repositoryGovernance.sqliteLifecycleAbandonStore
      include magrathea.gitRepository.lifecycleAbandonGitPorts
      include magrathea.gitRepository.localBareLifecycleAbandonAdapter
      include magrathea.repositoryGovernance.finishReleaseUseCase
      include magrathea.repositoryGovernance.releaseFinishStateJournalPorts
      include magrathea.repositoryGovernance.sqliteReleaseFinishStore
      include magrathea.gitRepository.releaseFinishGitPorts
      include magrathea.gitRepository.localBareReleaseFinishAdapter
      include magrathea.repositoryGovernance.finishHotfixUseCase
      include magrathea.repositoryGovernance.hotfixFinishStateJournalPorts
      include magrathea.repositoryGovernance.sqliteHotfixFinishStore
      include magrathea.gitRepository.hotfixFinishGitPorts
      include magrathea.gitRepository.localBareHotfixFinishAdapter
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

    component magrathea.repositoryGovernance "GovernedReceivePackComponents" {
      title "C3 Repository Governance: Receive-Pack Verified Authority and Audit"
      description "Shows fresh stable-ID authority, one-commit policy verification, repository-scoped integrity quarantine, bounded operator evidence, and receive-pack journaling."
      include magrathea.namespaceCatalog.currentRepositoryPushAuthorityQueryPort
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.repositoryGovernance.executeRawReceivePackCommandSetUseCase
      include magrathea.repositoryGovernance.executeGovernedReceivePackUseCase
      include magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification
      include magrathea.repositoryGovernance.governanceIntegrityQuarantinePort
      include magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore
      include magrathea.repositoryGovernance.currentPushRepositoryAuthorityPort
      include magrathea.repositoryGovernance.acceptedReceivePackAuditPort
      include magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore
      include magrathea.repositoryGovernance.receivePackPermissionDenialAuditPort
      include magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore
      include magrathea.repositoryGovernance.persistRawReceivePackDenialAuditPort
      include magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore
      include magrathea.repositoryGovernance.workflowProfileRepositoryPort
      include magrathea.repositoryGovernance.workflowBindingRepositoryPort
      include magrathea.repositoryGovernance.strictPolicyYamlValidator
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "PushGovernanceComponents" {
      title "C3 Repository Governance: Governed Push Admission and Journal"
      description "Future universal safety: exact policy, denied and accepted records, durable fencing and reconciliation, and one server-atomic multi-command transaction."
      include magrathea.sshTransport.governedPushAttemptPort
      include magrathea.namespaceCatalog.currentRepositoryPushAuthorityQueryPort
      include magrathea.repositoryGovernance.governedPushAttemptUseCase
      include magrathea.repositoryGovernance.pushMutationJournalPorts
      include magrathea.repositoryGovernance.sqlitePushMutationJournal
      include magrathea.repositoryGovernance.workflowProfileRepositoryPort
      include magrathea.repositoryGovernance.workflowBindingRepositoryPort
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "GovernanceResourceBoundComponents" {
      title "C3 Repository Governance: Semantic Resource Admission"
      description "Shows bounded policy inspection and repository-fact admission before validation, evaluation, publication, or mutation."
      include magrathea.repositoryGovernance.governanceLimitSet
      include magrathea.repositoryGovernance.governanceResourceBoundary
      include magrathea.repositoryGovernance.boundedPolicyPublicationService
      include magrathea.repositoryGovernance.boundedPolicyCompilationInspector
      include magrathea.repositoryGovernance.boundedRepositoryMutationService
      include magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter
      include magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore
      include magrathea.repositoryGovernance.strictPolicyYamlValidator
      include magrathea.repositoryGovernance.profileVersionPublicationPort
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.identityAccess
      include magrathea.gitRepository
      include magrathea.metadataStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "PolicyPanelComponents" {
      title "C3 Repository Governance: Policy Panel Query Ports"
      description "Shows planned read-only policy panel query ports for profile preview, semantic diff, conformance reporting, and binding history."
      include magrathea.repositoryGovernance.profilePreviewPort
      include magrathea.repositoryGovernance.semanticDiffPort
      include magrathea.repositoryGovernance.conformanceReportPort
      include magrathea.repositoryGovernance.policyHistoryPort
      include magrathea.repositoryGovernance.workflowProfileRepositoryPort
      include magrathea.repositoryGovernance.workflowBindingRepositoryPort
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore
      include magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore
      include magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore
      include magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore
      include magrathea.metadataStore
      autoLayout lr
    }

    component magrathea.gitRepository "PlannedGitRepositorySafetyComponents" {
      title "C3 Git Repository Service: Cross-Repository Quarantine and Fenced Migration"
      description "Shows quarantined cross-repository transfer and fenced migration Git boundaries without cross-store atomicity claims."
      include magrathea.gitRepository.crossRepositoryObjectTransfer
      include magrathea.gitRepository.fencedMigrationGitPort
      include magrathea.namespaceCatalog
      include magrathea.identityAccess
      include magrathea.codeReview
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.migrationFenceRecoveryState
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.repositoryGovernance "PlannedRepositoryGovernanceCapabilities" {
      title "C3 Repository Governance: Optional Signing and Fenced Migration Recovery"
      description "Shows optional signing ports and fenced migration coordination, recovery state, binding updates, and reconciliation."
      include magrathea.repositoryGovernance.publishProfileVersionUseCase
      include magrathea.repositoryGovernance.optionalSigningTrustCapability
      include magrathea.repositoryGovernance.migrationCoordinator
      include magrathea.repositoryGovernance.migrationFenceRecoveryState
      include magrathea.repositoryGovernance.migrationBindingRevisionPort
      include magrathea.repositoryGovernance.migrationRecoveryReconciler
      include magrathea.repositoryGovernance.policyCompilerEvaluator
      include magrathea.repositoryGovernance.localGitGovernanceStoreAdapter
      include magrathea.gitRepository.fencedMigrationGitPort
      include magrathea.identityAccess
      include magrathea.webExperience
      include magrathea.metadataStore
      include magrathea.governanceGitStore
      autoLayout lr
    }

    component magrathea.codeReview "CodeReviewComponents" {
      title "C3 Code Review: Pull Request Lifecycle"
      description "Shows pull request use cases, repository ports, authorization ports, and SQLite adapter for PR lifecycle."
      include collaborator
      include magrathea.codeReview.openPullRequestUseCase
      include magrathea.codeReview.closePullRequestUseCase
      include magrathea.codeReview.addCommentUseCase
      include magrathea.codeReview.executePullRequestMergeUseCase
      include magrathea.codeReview.pullRequestRepositoryPort
      include magrathea.codeReview.pullRequestReadAuthorizationPort
      include magrathea.codeReview.sqlitePullRequestRepositoryAdapter
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.gitRepository
      include magrathea.repositoryGovernance
      include magrathea.metadataStore
      autoLayout lr
    }

    dynamic magrathea.identityAccess "OfflineLocalAdministratorRecovery" {
      title "Runtime: Crash-Safe Offline Local Administrator Recovery"
      description "One packaged TTY or stdin operation rotates the sole LOCAL credential and current key. A same-current-secret post-COMMIT retry is idempotent; a different secret starts recovery."
      installationOperator -> magrathea.identityAccess.localAdministratorCommandAdapter "1. Run no-flag TTY or --secret-stdin recovery while the service is stopped"
      magrathea.identityAccess.localAdministratorCommandAdapter -> magrathea.identityAccess.offlineLocalAdministratorRecoverySession "2. Pass the in-memory secret without argv, environment, logging, or HTTP"
      magrathea.identityAccess.offlineLocalAdministratorRecoverySession -> magrathea.identityAccess.ownerOnlyInstallationLock "3. Acquire the shared owner-only lock for the complete operation"
      magrathea.identityAccess.offlineLocalAdministratorRecoverySession -> magrathea.identityAccess.localAdministratorRecoveryService "4. Delegate recovery on bounded resources"
      magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter "5. Resolve pending intent or same-secret committed completion"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.ownerOnlyInstallationLock "Requires the held owner-only lock for exclusive recovery"
      magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.argon2idRecoveryCredentialHasher "6. Hash only a new replacement secret as fresh Argon2id PHC"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.installationSigningKeyAdapter "7. Prepare fresh P-256 material before durable intent"
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.installationKeyStore "8. Write and fsync the owner-only prepared key"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.metadataStore "9. Commit the recovery intent in SQLite"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.installationSigningKeyAdapter "10. Activate only the prepared key named by the intent"
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.installationKeyStore "11. Atomically replace and verify the active current key"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.metadataStore "12. Commit PHC, four-field audit, and intent deletion in one transaction"
      magrathea.identityAccess.offlineLocalAdministratorRecoverySession -> magrathea.identityAccess.ownerOnlyInstallationLock "13. Release the lock only after recovery resources close"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "InterruptedLocalAdministratorRecovery" {
      title "Runtime: Interrupted Recovery Resume and Pre-Bind Refusal"
      description "An activated key with open intent blocks LOCAL startup. Only the same stopped-service secret resumes; normal rotation policy and external enrollment are outside this flow."
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.installationSigningKeyAdapter "1. Request activation of the prepared replacement key"
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.installationKeyStore "2. Atomically activate and verify the replacement key"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.metadataStore "3. Leave durable intent when execution stops before SQLite completion"
      magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.ownerOnlyInstallationLock "4. Acquire the lock before creating LOCAL identity beans"
      magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.localAdministratorRecoveryState "5. Check prepared-key and SQLite recovery residue before listener bind"
      magrathea.identityAccess.localAdministratorRecoveryState -> magrathea.installationKeyStore "6. Detect prepared-key residue or confirm its absence"
      magrathea.identityAccess.localAdministratorRecoveryState -> magrathea.metadataStore "7. Detect intent, journal, WAL, or SHM residue and refuse startup"
      magrathea.identityAccess.localAdministratorCommandAdapter -> magrathea.identityAccess.offlineLocalAdministratorRecoverySession "8. Resume through the same stopped-service packaged command"
      magrathea.identityAccess.localAdministratorRecoveryService -> magrathea.identityAccess.argon2idLocalCredentialVerifier "9. Require the same replacement secret for an open intent"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.metadataStore "10. Commit credential, audit, and intent deletion atomically"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.ownerOnlyInstallationLock "Requires the held owner-only lock for exclusive recovery"
      magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.webExperience "11. Permit listener startup only after complete state validation"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "LocalCredentialExchange" {
      title "Runtime: Durable Stateless Local Credential Exchange"
      description "After WebFlux delegation, loads signing material, admits an exact direct-address and username pair, verifies Argon2id, and issues ES256 only after success."
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.installationKeyStore "1. Load or atomically create owner-only P-256 signing material"
      magrathea.identityAccess.es256LocalAccessTokenIssuer -> magrathea.identityAccess.installationSigningKeyAdapter "2. Acquire the active key version for ES256 issuance"
      magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "3. Check the exact-pair limit and load the exact username"
      magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.metadataStore "4. Read durable credential and counted failure state"
      magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.argon2idLocalCredentialVerifier "5. Verify the stored PHC or a cost-matched dummy credential"
      magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "6. Atomically register failure or clear only the successful pair"
      magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.metadataStore "7. Persist exact-pair limiter state"
      magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.es256LocalAccessTokenIssuer "8. Issue an installation-scoped access token after success"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "LocalBearerAdmission" {
      title "Runtime: Strict Stateless Local Bearer Admission"
      description "Authorization, query, and cookie credentials enter admission. Only Authorization: Bearer continues; failures return generic 401. Each request rechecks SQLite, so binding removal rejects the same token and no security context persists."
      magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.identityAccess.localBearerAuthenticationManager "1. Delegate only Authorization: Bearer and map failures to a generic 401"
      magrathea.identityAccess.localBearerAuthenticationManager -> magrathea.identityAccess.localAccessTokenValidator "2. Validate current-key ES256 and the exact local token profile"
      magrathea.identityAccess.localBearerAuthenticationManager -> magrathea.identityAccess.localBearerPrincipalResolutionService "3. Resolve the validated immutable-principal UUID"
      magrathea.identityAccess.localBearerPrincipalResolutionService -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "4. Look up the active immutable administrator on bounded SQLite capacity"
      magrathea.identityAccess.sqliteLocalCredentialExchangeRepository -> magrathea.metadataStore "5. Read durable principal and active login binding"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "OidcBearerAdmission" {
      title "Runtime: Strict Stateless OIDC Bearer Admission"
      description "A live WebFlux request validates configured issuer trust and the RFC 9068 profile before exact durable binding resolution. Invalid tokens return generic 401; valid unmapped or inactive identities return generic 403."
      apiClient -> magrathea.webExperience.oidcBearerAdmissionBoundary "1. Present Authorization Bearer on a live-socket GET /api"
      magrathea.webExperience.oidcBearerAdmissionBoundary -> magrathea.identityAccess.oidcBearerAuthenticationManager "2. Delegate bearer admission and apply uniform 401 or 403 outcomes"
      magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.oidcAccessTokenDecoder "3. Validate exact RFC 9068 type, claims, time, algorithm, and key"
      magrathea.identityAccess.oidcAccessTokenDecoder -> magrathea.identityAccess.trustedOidcIssuerClient "4. Resolve only a live configured-issuer verification key set"
      magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.externalSubjectKey "5. Build the exact decoded issuer-subject identity"
      magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.externalBearerPrincipalResolutionService "6. Resolve only the validated exact identity"
      magrathea.identityAccess.externalBearerPrincipalResolutionService -> magrathea.identityAccess.sqliteExternalPrincipalBindingRepository "7. Request the current durable active UUID binding"
      magrathea.identityAccess.sqliteExternalPrincipalBindingRepository -> magrathea.metadataStore "8. Read the exact active binding on bounded SQLite capacity"
      magrathea.webExperience.oidcBearerAdmissionBoundary -> magrathea.webExperience.oidcApiHttpAdapter "9. Continue only a UUID-admitted request without persistence"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "OidcUnknownKeyRefresh" {
      title "Runtime: Controlled OIDC Unknown-Key Refresh"
      description "An unknown key uses only configured discovery and JWKS locations. Concurrent refresh is coalesced, failures throttle for 10 seconds, stale data is not used, and token jku or x5u URLs are never fetched."
      apiClient -> magrathea.webExperience.oidcBearerAdmissionBoundary "1. Present a signed access token with an unknown kid"
      magrathea.webExperience.oidcBearerAdmissionBoundary -> magrathea.identityAccess.oidcBearerAuthenticationManager "2. Delegate bearer admission"
      magrathea.identityAccess.oidcBearerAuthenticationManager -> magrathea.identityAccess.oidcAccessTokenDecoder "3. Validate the token profile before key selection"
      magrathea.identityAccess.oidcAccessTokenDecoder -> magrathea.identityAccess.trustedOidcIssuerClient "4. Request one controlled configured-issuer refresh"
      magrathea.identityAccess.trustedOidcIssuerClient -> magrathea.oidcTrustStore "5. Authenticate issuer HTTPS with owner-only trust anchors"
      magrathea.identityAccess.trustedOidcIssuerClient -> oidcIssuer "6. Refresh only configured metadata and issuer-owned JWKS"
      autoLayout lr
    }

    dynamic magrathea.repositoryGovernance "GovernanceResourceAdmission" {
      title "Runtime: Bounded Governance Publication and Mutation Admission"
      description "Bounds policy input and repository facts before side effects; non-allowed results produce only sanitized durable audit."
      magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.boundedPolicyCompilationInspector "Inspect the untrusted policy candidate within semantic limits"
      magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.governanceResourceBoundary "Submit complete inspection facts or typed unavailability"
      magrathea.repositoryGovernance.governanceResourceBoundary -> magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore "Record a sanitized audit for each non-allowed result"
      magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Perform strict validation after resource allowance"
      magrathea.repositoryGovernance.boundedPolicyPublicationService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Publish only after strict validation succeeds"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter "Acquire each repository fact source within semantic limits"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.governanceResourceBoundary "Submit complete facts or typed unavailability"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.policyCompilerEvaluator "Evaluate policy only from complete allowed facts"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.identityAccess "Reauthorize the mutation at execution time"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.repositoryGovernance.boundedRepositoryFactCounterAdapter "Reacquire complete current facts before mutation"
      magrathea.repositoryGovernance.boundedRepositoryMutationService -> magrathea.gitRepository "Delegate only after reauthorization and the second preflight"
      magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore -> magrathea.metadataStore "Persist and reload sanitized resource audit records"
      autoLayout lr
    }

    dynamic magrathea "RepositoryCreation" {
      title "Runtime: Governed Repository Creation and Empty Storage Provisioning"
      description "Identity and Access evaluates current positive Group grants using published GroupId and ancestry. SQLite co-location does not transfer ownership; catalog and binding persistence precede UUID-only storage without cross-store atomicity."
      magrathea.gitRepository -> magrathea.namespaceCatalog "1. Delegate governed pending catalog and binding creation"
      magrathea.namespaceCatalog -> magrathea.identityAccess "2. Request current positive REPOSITORY_CREATE by stable GroupId and ancestry"
      magrathea.namespaceCatalog -> magrathea.metadataStore "3. Persist stable identity and pending governed metadata"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "4. Create authoritative binding revision one"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "5. Commit the immutable repository binding"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "6. Create or verify empty stable-ID reftable storage"
      autoLayout lr
    }

    dynamic magrathea.namespaceCatalog "VanillaRepositoryCreation" {
      title "Runtime: Recoverable Online VANILLA Repository Creation"
      description "Two short SQLite transitions surround RepositoryId-only bare storage verification. VANILLA bypasses Repository Governance."
      administrator -> magrathea.browserFrontend.router "1. Open the same-origin vanilla SPA"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "2. Choose group and VANILLA creation through its advertised affordance"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "3. Render the current repository-listing surface"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.localBearerAdmissionBoundary "4. Present the memory-held bearer on a protected same-origin request"
      magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.webExperience.sameOriginApplicationHttpAdapter "5. Revalidate the current administrator UUID"
      magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator "6. Delegate stable-parent and canonical idempotency facts"
      magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase "7. Begin or replay the exact durable creation"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.identityAccess "8. Reauthorize current CREATE_REPOSITORY authority on the stable parent"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "9. Commit or replay the exact RECOVERY_REQUIRED intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "10. Persist the aggregate, reservation, creator grants, and versioned intent"
      magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "11. Delegate RECOVERY_REQUIRED work to exact online completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "12. Reload the exact retained intent"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "13. Reauthorize immediately before Git verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "14. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "15. Verify compatible UUID-addressed bare storage"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "16. Create or verify the empty reftable repository"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "17. Reauthorize immediately before SQLite completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "18. Request verified atomic READY completion"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "19. Commit READY and the exact completed result atomically"
      autoLayout lr
    }

    dynamic magrathea.namespaceCatalog "ScheduledSingleCandidateVanillaReconciliation" {
      title "Runtime: Bounded Serial VANILLA Reconciliation Batch"
      description "Batch mode composes fresh cold key-only Mono 0..1 lookups serially. One lifecycle deadline/quiescence fence reaches actual source terminal before full delay. SQLite/JGit remain the only authorities; no collect, prefetch, or parallelism."
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Ready event subscribes once; limit 1 keeps Mono, explicit 2..32 selects Flux"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "2. Cycle 1 uses one deadline/quiescence fence around the whole batch"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "3. Subscribe to a fresh cold key-only Mono 0..1 lookup for A"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "4. Select A's key by deterministic index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "5. Delegate only A's canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "6. Reload A's exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "7. Read A's catalog, grant, reservation, and WAL state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "8. Reauthorize A before Git verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "9. Request RepositoryId-only readiness verification for A"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "10. Verify A's compatible UUID-addressed hosted storage"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "11. Read A's existing bare repository"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "12. Reauthorize A before SQLite completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "13. Request A's verified atomic completion"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "14. Commit A as READY with its exact WAL completion"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "15. After A READY onNext then onComplete, make a fresh lookup for B"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "16. Select B's key by deterministic index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "17. Delegate only B's canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "18. Reload B's exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "19. Read B's catalog, grant, reservation, and WAL state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "20. Reauthorize B before Git verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "21. Request RepositoryId-only readiness verification for B"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "22. Verify B's compatible UUID-addressed hosted storage"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "23. Read B's existing bare repository"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "24. Reauthorize B before SQLite completion"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "25. B fails before commit; A stays READY and no C lookup is generated"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "26. Batch terminates onError; outcome is FAILED_SAFELY and non-atomic"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "27. Actual source terminal releases the fence; wait the full fixed delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "28. Start fresh cycle 2 with one fence around the whole batch"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "29. Subscribe to a fresh cold key-only Mono 0..1 lookup for B"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "30. Select B's key again by deterministic index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "31. Delegate only B's freshly discovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "32. Reload B's exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "33. Read B's catalog, grant, reservation, and WAL state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "34. Reauthorize B before Git verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "35. Request RepositoryId-only readiness verification for B"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "36. Verify B's compatible UUID-addressed hosted storage"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "37. Read B's existing bare repository"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "38. Reauthorize B before SQLite completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "39. Request B's verified atomic completion"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "40. Commit B as READY with its exact WAL completion"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "41. After B READY onNext then onComplete, make a fresh lookup for C"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "42. Select C's key by deterministic index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "43. Delegate only C's canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "44. Reload C's exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "45. Read C's catalog, grant, reservation, and WAL state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "46. Reauthorize C before Git verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "47. Request RepositoryId-only readiness verification for C"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "48. Verify C's compatible UUID-addressed hosted storage"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "49. Read C's existing bare repository"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "50. Reauthorize C before SQLite completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "51. Request C's verified atomic completion"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "52. Commit C as READY with its exact WAL completion"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "53. C completes; maximum 2 ends Flux onComplete without a third lookup"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "54. Actual batch onComplete releases the cycle-2 fence"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "55. Only after actual terminal, wait the full fixed delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "56. Start fresh empty cycle 3 with one fence around the whole batch"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "57. Subscribe to a fresh cold key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "58. Observe no eligible candidate"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "59. Empty lookup ends batch onComplete; no second lookup; release fence"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "60. Only after actual terminal, wait the full fixed delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "61. Close while waiting prevents a successor and disposes runtime resources"
      autoLayout lr
    }

    dynamic magrathea.namespaceCatalog "ScheduledVanillaReconciliationCurrentGrantRevocation" {
      title "Runtime: Current-Grant Denial and Fresh VANILLA Recovery"
      description "An exact-parent creation ACL serves online begin and completion; LOCAL REST ACLs remain separate. Denial preserves state before Git. After delay and grant restoration, the same key and RepositoryId reach READY; later discovery is empty."
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Start a fresh single-candidate cycle under one quiescence fence"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "2. Subscribe to fresh cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "3. Select the pending key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "4. Delegate only the freshly discovered canonical idempotency key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "5. Reload the exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "6. Read retained principal, parent GroupId, RepositoryId, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "7. No current positive REPOSITORY_CREATE tuple for principal + parent GroupId"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "8. Stop before Git, second authorization, or completion; preserve recovery state"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "9. Wait the full ordinary delay; restoring that exact grant does not shorten it"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "10. Start a fresh cycle after the full delay with no retained key"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "11. Subscribe to a new cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "12. Rediscover the same idempotency key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "13. Delegate only the freshly rediscovered idempotency key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "14. Reload the same intent, RepositoryId, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "15. Restored exact current positive REPOSITORY_CREATE allows Git"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "16. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "17. Verify the same compatible UUID-addressed hosted repository"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "18. Read the same bare repository without mutation"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "19. The same exact current positive REPOSITORY_CREATE allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "20. Request verified atomic completion for the same RepositoryId"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "21. Commit READY for the same RepositoryId and complete the exact WAL result"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "22. After actual terminal, wait the full ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "23. Subscribe to a later fresh key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "24. Observe no eligible pending candidate after READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "25. Empty lookup completes without delegation, result, or mutation"
      autoLayout lr
    }

    // The acceptance-only interleaving is omitted because it is not a product participant.
    dynamic magrathea.namespaceCatalog "ScheduledVanillaReconciliationSecondAuthorizationRevocation" {
      title "Runtime: Second-Authorization Revocation and Delayed VANILLA Recovery"
      description "Fresh exact-parent checks surround same-RepositoryId JGit verification. Interleaved grant deletion makes the deferred second query deny before completion; full delay and exact restoration precede same-key recovery and an empty lookup."
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Start a fresh cycle under the sole actual-terminal and quiescence fence"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "2. Subscribe to fresh cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "3. Select the pending key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "4. Delegate only the freshly discovered canonical idempotency key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "5. Reload the exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "6. Read principal, stable parent, RepositoryId, grant, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "7. First fresh exact current authorization allows for the retained tuple"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "8. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "9. Start real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "10. Verify the same UUID-addressed hosted tree unchanged"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "11. Real JGit emits and terminates; its value remains withheld from production"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "12. Exact-grant deletion precedes same-value delivery; fresh query 2 denies"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "13. Denial precedes completion subscription; preserve state and hosted tree"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "14. After true terminal and quiescence, report sanitized FAILED_SAFELY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "15. Independent same-tuple restoration does not shorten the full ordinary delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "16. Start fresh cycle 2 only after the full ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "17. Subscribe to a new cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "18. Rediscover the same key only after the full delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "19. Delegate only the freshly rediscovered key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "20. Reload the same intent, key, RepositoryId, grant, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "21. First fresh exact current authorization finds the restored tuple"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "22. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "23. Run the second real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "24. Verify the same UUID-addressed hosted tree unchanged"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "25. Second fresh exact current authorization finds the restored tuple"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "26. Subscribe to verified atomic completion only after both checks"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "27. Commit one READY aggregate and WAL completion for the same RepositoryId"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "28. After actual terminal, report READY and wait the full ordinary delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "29. Start a fresh later cycle after the delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "30. Subscribe to a later fresh key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "31. Observe an empty fresh lookup with no delegation, result, or mutation"
      autoLayout lr
    }

    // Acceptance-only corruption and repair are omitted because they are not product participants.
    dynamic magrathea.namespaceCatalog "ScheduledVanillaReconciliationReservationOwnerMismatch" {
      title "Runtime: Reservation-Owner Mismatch and Delayed VANILLA Recovery"
      description "Fresh checks and real JGit verification precede SQLite rejection of one schema-valid reservation-owner mismatch. Rollback and full delay preserve recovery; guarded acceptance repair permits same-identity READY, then an empty lookup."
      properties {
        "status" "planned"
      }
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Ready event starts the default or configured-one cycle under one fence"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "2. Subscribe to fresh cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "3. Select the pending key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "4. Delegate only the freshly discovered canonical idempotency key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "5. Reload the exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "6. Read retained principal, exact parent/name, RepositoryId, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "7. First fresh exact-parent authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "8. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "9. Start real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "10. Verify the same UUID-addressed hosted tree without mutation"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "11. Second fresh exact-parent authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "12. Subscribe once to the real exact SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "13. Query the reservation by retained owner ID or exact parent/name"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "14. Find exact parent/name with owner GROUP and a fresh distinct canonical UUID"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "15. Require owner REPOSITORY plus retained RepositoryId; tuple mismatches"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "16. Reject with typed COMPLETION_EVIDENCE_MISMATCH; roll back with no READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "17. Rollback preserves recovery and WAL INTENT; production performs no repair"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "18. True terminal reports one sanitized FAILED_SAFELY outcome"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "19. Quiescence starts the complete ordinary fixed delay; no immediate retry"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "20. Acceptance-only guarded owner CAS during delay cannot shorten cadence"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "21. Start fresh cycle 2 only after the complete ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "22. Subscribe to a new cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "23. Rediscover the same key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "24. Delegate only the freshly rediscovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "25. Reload the same retained intent and RepositoryId"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "26. Read repaired owner REPOSITORY plus retained RepositoryId; plan stays exact"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "27. First fresh exact-parent authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "28. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "29. Run the second real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "30. Verify the same UUID-addressed hosted tree without mutation"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "31. Second fresh exact-parent authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "32. Subscribe once to the same exact SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "33. Commit one READY aggregate and WAL result for the same RepositoryId"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "34. True terminal reports READY, then starts the full ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "35. Subscribe to a later fresh cold key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "36. Observe no eligible candidate after the same identity is READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "37. Empty completion emits no result or mutation; close prevents a successor"
      autoLayout lr
    }

    // The guarded PUSH-principal substitution and inverse repair are validation-fixture
    // controls only; they are not runtime participants or production repair authority.
    dynamic magrathea.namespaceCatalog "ScheduledVanillaReconciliationCreatorPushPrincipalMismatch" {
      title "Runtime: Creator PUSH-Principal Mismatch and Delayed VANILLA Recovery"
      description "Identity and Access owns current grants despite SQLite co-location. A guarded validation fixture changes only creator PUSH principal while READ stays exact; rollback, full delay, fixture repair, same-identity READY, then EMPTY."
      properties {
        "status" "planned"
      }
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Start cycle 1 after validation-fixture control changed only PUSH principal"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "2. Subscribe to fresh cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "3. Select the pending key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "4. Delegate only the freshly discovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "5. Reload the exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "6. Read retained creator, parent, RepositoryId, grants, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "7. First fresh exact-parent CREATE authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "8. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "9. Run real same-RepositoryId JGit compatibility verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "10. Verify the same hosted repository is compatible and unchanged"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "11. Second fresh exact-parent CREATE authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "12. Subscribe once to the real SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "13. Reload exact intent, aggregate, reservation, WAL, and direct grants"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "14. Find creator READ exact; PUSH principal is a distinct canonical UUID"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "15. Raise generic COMPLETION_EVIDENCE_MISMATCH and roll back; no READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "16. Actual terminal exposes sanitized FAILED_SAFELY and preserves the plan"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "17. Quiescence starts the full ordinary delay; no immediate retry"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "18. Delay continues while guarded fixture restores only PUSH principal"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "19. Production receives no repair authority, candidate, or shortened delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "20. Start fresh cycle 2 only after the complete ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "21. Subscribe to a new cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "22. Rediscover the same canonical key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "23. Delegate only the freshly rediscovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "24. Reload the same retained intent and RepositoryId"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "25. Read the repaired exact creator READ and PUSH pair"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "26. First fresh exact-parent CREATE authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "27. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "28. Run the second real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "29. Verify the same hosted repository is compatible and unchanged"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "30. Second fresh exact-parent CREATE authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "31. Subscribe once to the same SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "32. Commit the same RepositoryId and WAL result as READY atomically"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "33. Actual terminal exposes READY, then starts the full ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "34. Subscribe to a later fresh cold key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "35. Observe no eligible candidate after the same identity is READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "36. Empty terminal exposes EMPTY; close prevents a successor"
      autoLayout lr
    }

    // The guarded parent-route substitution and inverse repair are validation-fixture
    // controls only; they are not runtime participants or production repair authority.
    dynamic magrathea.namespaceCatalog "ScheduledVanillaReconciliationIntentCanonicalRouteMismatch" {
      title "Runtime: Intent Canonical-Route Mismatch and Delayed VANILLA Recovery"
      description "Namespace Catalog derives the canonical route from the current parent group route and the repository name. A guarded validation fixture changes only the parent group canonical route while the retained intent keeps its begin-time snapshot; rollback, full delay, fixture repair, same-identity READY, then EMPTY."
      properties {
        "status" "planned"
      }
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "1. Start cycle 1 after validation-fixture control changed only the parent group canonical route"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "2. Subscribe to fresh cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "3. Select the pending key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "4. Delegate only the freshly discovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "5. Reload the exact retained intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "6. Read retained creator, parent, RepositoryId, grants, and recovery state"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "7. First fresh exact-parent CREATE authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "8. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "9. Run real same-RepositoryId JGit compatibility verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "10. Verify the same hosted repository is compatible and unchanged"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "11. Second fresh exact-parent CREATE authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "12. Subscribe once to the real SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "13. Reload exact intent, aggregate, reservation, WAL, and direct grants"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "14. Read the drifted current parent group canonical route beside the retained intent route"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "15. Re-derive the canonical route and find it differs from the retained intent route"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "16. Raise generic COMPLETION_EVIDENCE_MISMATCH and roll back; no READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "17. Actual terminal exposes sanitized FAILED_SAFELY and preserves the plan"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "18. Quiescence starts the full ordinary delay; no immediate retry"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "19. Delay continues while guarded fixture restores only the parent group canonical route"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "20. Production receives no repair authority, candidate, or shortened delay"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "21. Start fresh cycle 2 only after the complete ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "22. Subscribe to a new cold key-only Mono 0..1 discovery"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "23. Rediscover the same canonical key by index order and LIMIT 1"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase "24. Delegate only the freshly rediscovered canonical key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "25. Reload the same retained intent and RepositoryId"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "26. Read the restored parent group canonical route and the matching intent route"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "27. First fresh exact-parent CREATE authorization allows verification"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.hostedRepositoryReadinessAcl "28. Request RepositoryId-only hosted readiness verification"
      magrathea.namespaceCatalog.hostedRepositoryReadinessAcl -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "29. Run the second real same-RepositoryId JGit verification"
      magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter -> magrathea.bareRepositoryStore "30. Verify the same hosted repository is compatible and unchanged"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.identityAccess "31. Second fresh exact-parent CREATE authorization allows completion"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCompletionUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "32. Subscribe once to the same SQLite completion transaction"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "33. Commit the same RepositoryId and WAL result as READY atomically"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "34. Actual terminal exposes READY, then starts the full ordinary delay"
      magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler -> magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter "35. Subscribe to a later fresh cold key-only Mono 0..1 lookup"
      magrathea.namespaceCatalog.sqlitePendingVanillaReconciliationQueryAdapter -> magrathea.metadataStore "36. Observe no eligible candidate after the same identity is READY"
      magrathea.namespaceCatalog.bootstrapRecurringVanillaReconciliationLifecycleAdapter -> magrathea.namespaceCatalog.singleCandidateVanillaRepositoryReconciler "37. Empty terminal exposes EMPTY; close prevents a successor"
      autoLayout lr
    }

    dynamic magrathea.browserFrontend "VanillaSpaCreateFlow" {
      title "Runtime: Vanilla SPA Create-* Flow via Advertised HAL Affordances"
      description "The vanilla SPA discovers only advertised create-root-group, create-subgroup, and create-repository relations and posts to those exact affordances; after each create it reloads the live listing."
      administrator -> magrathea.browserFrontend.router "1. Open the same-origin vanilla SPA"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "2. Fetch the root or group listing and read only advertised create-* relations"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.localBearerAdmissionBoundary "3. Send the caller-owned in-memory bearer on protected same-origin requests"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.sameOriginApplicationHttpAdapter "4. Request the HAL representation and its advertised create-* affordances" "HTTPS; HAL+JSON; Authorization: Bearer"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "5. Render the create form only when the current representation advertises the affordance"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "6. Submit the admitted slug or name through the advertised create-* link"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.sameOriginApplicationHttpAdapter "7. POST to the exact advertised create-* href" "HTTPS; HAL+JSON; Authorization: Bearer"
      magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.namespaceCatalogService "8. Delegate group creation and repository-listing delegation" "Reactor Mono"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "9. Reload the live listing so the new item appears"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "10. Re-render the live group or repository-listing page"
      autoLayout lr
    }

    dynamic magrathea.browserFrontend "BrowserRepositoryWorkspaceRestoration" {
      title "Runtime: Canonical Repository Workspace Restoration and Load"
      description "Direct open, reload, and browser traversal restore stable repository section and detail destinations. Superseded values are cleared, independent reads settle separately, and only current facts are projected."
      administrator -> magrathea.browserFrontend.vanillaShell "1. Opens, reloads, or traverses a canonical repository location"
      magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.router "2. Starts routing against the current browser location"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.routeState "3. Parses the identity-only hash and suppresses duplicate history signals"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.repositoryLoadCoordinator "4. Delegates current repository destination loading"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "5. Clears prior repository result envelopes for the new page token"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.halClient "6. Resolves repository detail and bounded namespace context by stable identity"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "7. Publishes independent loading envelopes for advertised reads"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.halClient "8. Starts tree, history, and pull-request reads independently"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "9. Publishes each current identity-matched result as it settles"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.halClient "10. After the root tree settles, requests its matching project document"
      magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "11. Publishes matching project content or explicit unavailability"
      magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.repositoryWidgetProjection "12. Builds immutable widgets only from current complete facts"
      magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.iconRegistry "13. Creates accessible imagery from deployment-local semantic assets"
      magrathea.browserFrontend.iconRegistry -> magrathea.browserFrontend.iconAssetCatalog "14. Resolves semantic IDs to local SVGs and provenance metadata"
      magrathea.browserFrontend.routeState -> magrathea.browserFrontend.router "15. Notifies one changed destination on later browser traversal"
      autoLayout lr
    }

    dynamic magrathea.browserFrontend "EphemeralTestBearerHandoff" {
      title "Test Runtime: Ephemeral Test-Bearer Handoff"
      description "Optional test seam only. It moves one injected bearer into module memory and scrubs the global before routing; server admission remains the authentication authority."
      magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.ephemeralTestBearerBootstrap "1. Invokes the optional test seam before router and HAL startup"
      magrathea.browserFrontend.ephemeralTestBearerBootstrap -> magrathea.browserFrontend.inMemoryBearerState "2. Moves one injected test bearer into memory and scrubs the global"
      magrathea.browserFrontend.halClient -> magrathea.browserFrontend.inMemoryBearerState "3. Reads the caller-owned bearer when a same-origin request starts"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.localBearerAdmissionBoundary "4. Presents the bearer; server-side admission remains authoritative"
      autoLayout lr
    }

    dynamic magrathea.gitRepository "RepositoryBrowsing" {
      title "Runtime: Authorized Immutable Repository Browsing Core"
      description "Core reads reauthorize before UUID-only JGit access. Tree/file stay on one captured commit; history is deterministic, finite, all-parent, and includes merged side reachability."
      apiClient -> magrathea.webExperience.repositoryBrowsingRestHandler "1. GET tree/file/commits with Authorization Bearer"
      magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.namespaceCatalog "2. Resolve the exact canonical repository route before authorization"
      magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.gitRepository.repositoryBrowsingUseCases "3. Delegate principal, canonical route, and a core read request"
      magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.gitRepository.repositoryReadAuthorizationPort "4. Require a fresh decision; denial invokes no hosted storage"
      magrathea.namespaceCatalog -> magrathea.identityAccess "5. Publish stable GroupId and ancestry for current REPOSITORY_READ"
      magrathea.gitRepository.repositoryBrowsingUseCases -> magrathea.gitRepository.localBareHostedRepositoryReadAdapter "6. After allowance, pass UUID; reject unsafe Git-internal paths before storage"
      magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.bareRepositoryStore "7. Capture all refs and symbolic HEAD target or exact main tip"
      magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.bareRepositoryStore "8. Read captured tree/file despite main movement; reject non-tree/non-blob paths"
      magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.bareRepositoryStore "9. Walk all-parent history with merged sides; return COMPLETE/TRUNCATED"
      magrathea.gitRepository.localBareHostedRepositoryReadAdapter -> magrathea.bareRepositoryStore "10. Re-read refs, require equality, close resources, emit immutable results"
      autoLayout lr
    }

    dynamic magrathea "RepositoryPolicyBootstrap" {
      title "Runtime: Capability-Checked Verified Repository Bootstrap"
      description "Pins exact policy authority, checks atomic-ref capability, initializes expected refs, verifies conformance, and activates atomically."
      magrathea.webExperience -> magrathea.repositoryGovernance "1. Adapt the exact bootstrap request"
      magrathea.repositoryGovernance -> magrathea.identityAccess "2. Authorize repository bootstrap"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "3. Resolve binding, profile, hash, and bootstrap declaration"
      magrathea.repositoryGovernance -> magrathea.metadataStore "4. Resolve durable replay or begin a new attempt"
      magrathea.repositoryGovernance -> magrathea.gitRepository "5. Check hosted atomic-ref capability"
      magrathea.repositoryGovernance -> magrathea.metadataStore "6. Require the pending write state"
      magrathea.repositoryGovernance -> magrathea.gitRepository "7. Request exact declared ref initialization"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "8. Atomically create expected refs and return the snapshot"
      magrathea.repositoryGovernance -> magrathea.metadataStore "9. Record provenance and activate the repository atomically"
      autoLayout lr
    }

    dynamic magrathea "StartLifecycle" {
      title "Runtime: Reauthorized Generic Lifecycle Start"
      description "Revalidates exact authority and Git state around durable intent, creates one destination ref, and records an ACTIVE snapshot."
      magrathea.repositoryGovernance -> magrathea.metadataStore "1. Resolve replay, conflicts, open intent, and lifecycle absence"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "2. Resolve binding and verify the compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "3. Resolve authorization and lifecycle absence"
      magrathea.repositoryGovernance -> magrathea.gitRepository "4. Inspect origin, destination, refs, and objects"
      magrathea.repositoryGovernance -> magrathea.metadataStore "5. Persist the exact request as durable intent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "6. Revalidate binding and compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "7. Reauthorize and recheck lifecycle absence"
      magrathea.repositoryGovernance -> magrathea.gitRepository "8. Reinspect Git state and revalidate the plan"
      magrathea.repositoryGovernance -> magrathea.gitRepository "9. Request one expected-zero destination creation"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "10. Create the destination and verify unchanged inventories"
      magrathea.repositoryGovernance -> magrathea.gitRepository "11. Verify object IDs, compare-and-set evidence, and inventories"
      magrathea.repositoryGovernance -> magrathea.metadataStore "12. Commit completion and the ACTIVE snapshot atomically"
      autoLayout lr
    }

    dynamic magrathea "AbandonLifecycle" {
      title "Runtime: Reauthorized Generic Lifecycle Abandonment"
      description "Revalidates exact authority and Git state around durable intent, deletes one source ref, and records ABANDONED evidence."
      magrathea.repositoryGovernance -> magrathea.metadataStore "1. Resolve replay, conflicts, and open intent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "2. Resolve binding and verify abandonment declarations"
      magrathea.repositoryGovernance -> magrathea.metadataStore "3. Resolve authorization and load the ACTIVE snapshot"
      magrathea.repositoryGovernance -> magrathea.gitRepository "4. Inspect source ref, refs, and objects"
      magrathea.repositoryGovernance -> magrathea.metadataStore "5. Persist the exact request as durable intent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "6. Revalidate binding and compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "7. Reauthorize and reload the ACTIVE snapshot"
      magrathea.repositoryGovernance -> magrathea.gitRepository "8. Reinspect Git state and revalidate the deletion plan"
      magrathea.repositoryGovernance -> magrathea.gitRepository "9. Request one expected-ID source deletion"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "10. Delete the source and verify other refs and objects"
      magrathea.repositoryGovernance -> magrathea.gitRepository "11. Verify deletion evidence and deleted-tip readability"
      magrathea.repositoryGovernance -> magrathea.metadataStore "12. Commit completion, transition, and audit atomically"
      autoLayout lr
    }

    dynamic magrathea "FinishRelease" {
      title "Runtime: Reauthorized Atomic Release Finish"
      description "Revalidates release facts around durable intent, atomically updates integration refs and tag, then records completion."
      magrathea.repositoryGovernance -> magrathea.metadataStore "1. Resolve replay, conflicts, and journal absence"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "2. Resolve binding and verify the compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "3. Load ACTIVE release, gates, and permission"
      magrathea.repositoryGovernance -> magrathea.gitRepository "4. Inspect refs, ancestry, tag state, and atomic capability"
      magrathea.repositoryGovernance -> magrathea.metadataStore "5. Persist the exact request as durable intent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "6. Revalidate binding and compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "7. Reload lifecycle, gates, and permission"
      magrathea.repositoryGovernance -> magrathea.gitRepository "8. Reinspect Git state and revalidate the effect plan"
      magrathea.repositoryGovernance -> magrathea.gitRepository "9. Request the validated four-ref atomic update"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "10. Create merge and tag objects, then update refs atomically"
      magrathea.repositoryGovernance -> magrathea.gitRepository "11. Verify IDs, topology, ancestry, tag, deletion, and atomicity"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "12. Confirm the same binding and compiled profile after Git"
      magrathea.repositoryGovernance -> magrathea.metadataStore "13. Commit FINISHED and COMPLETED atomically"
      autoLayout lr
    }

    dynamic magrathea "FinishHotfix" {
      title "Runtime: Reauthorized Selector-Resolved Atomic Hotfix Finish"
      description "Resolves the reintegration target, revalidates hotfix facts, atomically updates refs and tag, then records completion."
      magrathea.repositoryGovernance -> magrathea.metadataStore "1. Resolve identity, replay, conflicts, and open intent"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "2. Resolve binding and verify the compiled profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "3. Load ACTIVE hotfix, gates, permission, and selector inputs"
      magrathea.repositoryGovernance -> magrathea.gitRepository "4. Inspect Git state and resolve the reintegration target"
      magrathea.repositoryGovernance -> magrathea.metadataStore "5. Persist the exact request and selected target as intent"
      magrathea.repositoryGovernance -> magrathea.metadataStore "6. Revalidate identity, lifecycle, gates, and permission"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "7. Revalidate binding and compiled profile"
      magrathea.repositoryGovernance -> magrathea.gitRepository "8. Reinspect Git state, selector result, and effect plan"
      magrathea.repositoryGovernance -> magrathea.gitRepository "9. Request the validated four-ref atomic update"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "10. Create merge and tag objects, then update refs atomically"
      magrathea.repositoryGovernance -> magrathea.gitRepository "11. Verify IDs, topology, ancestry, tag, deletion, and atomicity"
      magrathea.repositoryGovernance -> magrathea.metadataStore "12. Revalidate stable repository identity after Git"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "13. Confirm binding, profile, and conformance after Git"
      magrathea.repositoryGovernance -> magrathea.metadataStore "14. Commit FINISHED and COMPLETED atomically"
      autoLayout lr
    }

    dynamic magrathea "PlannedCrossRepositoryTransfer" {
      title "Runtime: Quarantined Hosted Cross-Repository Object Transfer"
      description "Transfers only an authorized missing object closure through target quarantine, then conditionally updates the target ref."
      magrathea.codeReview -> magrathea.gitRepository "Submit exact hosted repositories, review, and tip facts"
      magrathea.gitRepository -> magrathea.namespaceCatalog "Resolve distinct stable hosted-repository identities"
      magrathea.gitRepository -> magrathea.identityAccess "Reauthorize source read and target merge permissions"
      magrathea.gitRepository -> magrathea.repositoryGovernance "Resolve the exact bounded merge plan"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Copy the bounded missing closure into target quarantine"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Validate integrity, types, connectivity, and exact closure"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Conditionally update only the target ref and audit cleanup"
      autoLayout lr
    }

    dynamic magrathea "PlannedMigrationRecovery" {
      title "Runtime: Fenced Cross-Store Profile Migration and Recovery"
      description "Coordinates a fenced migration across SQLite, hosted Git, and Governance Git with bounded reconciliation."
      magrathea.webExperience -> magrathea.repositoryGovernance "Submit a migration command pinned to exact authority and intent"
      magrathea.repositoryGovernance -> magrathea.identityAccess "Reauthorize and validate the exact migration plan"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist PREPARED intent and the mutation fence atomically"
      magrathea.gitRepository -> magrathea.repositoryGovernance "Deny mediated mutations while the fence is open"
      magrathea.repositoryGovernance -> magrathea.gitRepository "Stage bounded objects and request exact marked ref effects"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Apply and verify one atomic hosted-ref transaction"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Append the target binding by logical compare-and-set"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Verify conformance and record COMPLETED evidence"
      magrathea.repositoryGovernance -> magrathea.gitRepository "Remove only the verified migration marker"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Release the fence after verified completion"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Load open migration intents at startup and on schedule"
      magrathea.repositoryGovernance -> magrathea.gitRepository "Complete or safely invert pre-binding Git state"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Complete or verify the preauthorized binding"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Complete, abandon, or retain a quarantined fence"
      autoLayout lr
    }

    dynamic magrathea.sshTransport "SshFetch" {
      title "Runtime: SSH Fetch / Clone"
      description "Authenticates the fixed SSH user, strictly parses git-upload-pack, resolves and authorizes by stable repository identity, then serves a requested object on bounded JGit capacity."
      collaborator -> gitClient "1. Run clone or fetch"
      gitClient -> magrathea.sshTransport.restrictedSshGitCommandBoundary "2. Connect as git with an accepted key and request exact git-upload-pack"
      magrathea.sshTransport.publicKeySshSessionAuthentication -> magrathea.identityAccess "3. Resolve the active accepted key to its principal"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.publicKeySshSessionAuthentication "4. Read the accepted public-key principal from the SSH session"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.authorizeSshGitServiceUseCase "5. Delegate the strictly parsed canonical request"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.namespaceCatalog "6. Resolve canonical namespace path to stable repository ID"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.identityAccess "7. Authorize read against principal and stable repository ID"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.localBareSshGitProtocolAdapter "8. Run upload-pack with principal and stable repository ID"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.bareRepositoryStore "9. Map Base64 stable ID; advertise refs; serve requested object and PACK" "JGit/filesystem on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.sshTransport "SshPush" {
      title "Runtime: SSH Push"
      description "Target SSH route only. Focused push views show the one-command production-adapter evidence without packaged-listener or network E2E claims."
      collaborator -> gitClient "Run push"
      gitClient -> magrathea.sshTransport.restrictedSshGitCommandBoundary "Connect as git with an accepted key and request exact git-receive-pack"
      magrathea.sshTransport.publicKeySshSessionAuthentication -> magrathea.identityAccess "Resolve the active accepted key to its principal"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.publicKeySshSessionAuthentication "Read the accepted public-key principal from the SSH session"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.authorizeSshGitServiceUseCase "Delegate the strictly parsed canonical request"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.namespaceCatalog "Resolve canonical namespace path to stable repository ID"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.identityAccess "Authorize write against principal and stable repository ID"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.localBareSshGitProtocolAdapter "Run receive-pack with principal and stable repository ID"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.quarantinedReceivePackRepository "Create one fresh bare per-attempt quarantine"
      magrathea.sshTransport.quarantinedReceivePackRepository -> magrathea.bareRepositoryStore "Ingest objects only there and read target objects through alternates"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.sshReceivePackPolicyPort "Submit principal, stable ID, and one exact ref command"
      autoLayout lr
    }

    // The exact 1.1.0 profile resource is published by the acceptance assembly only;
    // it is not a descriptor in the global bundled profile catalog.
    dynamic magrathea "AcceptedFeatureNavigationPush" {
      title "Runtime: Governed feature/navigation Fast-Forward Push"
      description "Acceptance assembly invokes the production adapter without packaged listener or network E2E. Its one-command path proves quarantine, governance, promotion, expected-old target-ref mutation, and reopened audit."
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Create fresh bare quarantine with target-object alternates"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Let stock JGit ingest B only in quarantine while target A remains visible"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Begin with principal, stable UUID, authority snapshot, and one command"
      magrathea.repositoryGovernance -> magrathea.namespaceCatalog "Re-read direct REPOSITORY_PUSH and GOVERNANCE_WRITABLE"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Load current stable-ID authority from SQLite"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Verify exact binding, profile source, compiled fields, and semantic hash"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist accepted intent before returning ALLOW"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Promote accepted reachable B while target refs remain JGit-owned"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Let stock JGit perform the sole expected-old target-ref update"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Report typed OK command result and exact post-state"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist verified completion"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Reload accepted audit after the file store reopens"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Delete the accepted per-attempt quarantine"
      autoLayout lr
    }

    // This bounded target view reuses the production in-process receive-pack boundary.
    // The competing JGit writer is external to that adapter, not a second B mutation path.
    dynamic magrathea "StaleExpectedOldRejection" {
      title "Runtime: Stale Expected-Old Receive-Pack Rejection"
      description "One production-adapter A-to-B command uses sibling descendants B and C. After durable intent, a competing JGit A-to-C update causes LOCK_FAILURE; C remains, stale terminal evidence is persisted, and B stays unreachable."
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Create fresh quarantine while feature/navigation starts at A"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Ingest sibling descendant B only in quarantine; C is also based on A"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Submit alice, stable UUID, and one exact expected-A proposed-B command"
      magrathea.repositoryGovernance -> magrathea.namespaceCatalog "Re-read current REPOSITORY_PUSH and GOVERNANCE_WRITABLE"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Load current authority and writable state"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Verify exact binding and immutable profile integrity"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Admit exact feature/navigation update under the current profile"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist durable PENDING intent before object or ref effects"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Competing JGit transaction moves feature/navigation from A to C"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Promote B into ordinary storage before JGit's final expected-old recheck"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Return from pre-receive; JGit observes C and records LOCK_FAILURE"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Treat the empty successful subset as non-completion"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Read getAllCommands and retain the rejected A-to-B command"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Re-read exact observed C after JGit records LOCK_FAILURE"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Report REJECTED_STALE_EXPECTED_OLD with A, B, C, and LOCK_FAILURE"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist the attempt-keyed stale terminal before adapter return"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Exclude known stale from unresolved PENDING and block completion"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Record no accepted completion or policy-denial audit"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Delete quarantine without erasing promoted B or running garbage collection"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Reload intent and stale terminal with no accepted completion"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Keep final refs initial except A-to-C; retain B as ordinary unreachable data"
      autoLayout lr
    }

    dynamic magrathea "RevokedPushPermissionDenial" {
      title "Runtime: Receive-Pack Permission Revocation"
      description "After provisional service admission, a real pack remains quarantined while a fresh stable-UUID permission query is denied and transactionally audited before cleanup."
      magrathea.sshTransport -> magrathea.namespaceCatalog "Provisionally admit receive-pack while the direct grant exists"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Read current stable-UUID REPOSITORY_PUSH for service admission"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Create a fresh physical per-attempt bare quarantine"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Ingest real B only there; expose target A read-only through alternates"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Durably revoke REPOSITORY_PUSH after service admission"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Submit principal, stable UUID, and the proposed ref update"
      magrathea.repositoryGovernance -> magrathea.namespaceCatalog "Perform a fresh stable-UUID push-authority query at execution"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Resolve the direct current permission as absent"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Request transactionally sanitized DENIED_PERMISSION"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Commit denial before response; create no accepted intent"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Deny without promotion or target-ref mutation"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Delete quarantine; B stays absent, A stays visible, and refs stay unchanged"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Reload the sanitized denial after the store reopens"
      autoLayout lr
    }

    // REQ-GOV-012 remains the owner of the raw four-form policy matrix.
    // This view captures only one in-process production-adapter main fast-forward.
    // It does not claim force/delete, stale-race, multi-command, resource-limit,
    // failure-alternative, fencing/reconciliation, packaged-listener, or network E2E behavior.
    dynamic magrathea "ProtectedMainPolicyDenial" {
      title "Runtime: Protected Main Fast-Forward Policy Denial"
      description "One in-process production-adapter A-to-B fast-forward of exact refs/heads/main revalidates authority and profile, commits raw DENY before generic JGit rejection, and cleans quarantine without ref or ordinary-object changes; no network E2E."
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Create a fresh physical quarantine while exact refs/heads/main starts at A"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Ingest descendant B only there; expose target A read-only through alternates"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Submit alice as actorId and principalId with one A-to-B refs/heads/main update"
      magrathea.repositoryGovernance -> magrathea.namespaceCatalog "Re-read alice's current REPOSITORY_PUSH and GOVERNANCE_WRITABLE by stable UUID"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Load current positive push authority and writable state"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Verify scenario-private revision 2: magrathea:protected-main-via-pr 1.1.0"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Revalidate profile source, stored fields, compiled policy, and recomputed hash"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Match sha256:665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Evaluate exact refs/heads/main as Decision.DENY with GOV-POLICY-002"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist exact actor, principal, binding, command, decision, and diagnostic"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Commit the raw command-level denial transaction before returning to JGit"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Get denial after commit; emit only ng refs/heads/main ref update rejected"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Create no accepted intent and invoke no post-receive completion"
      magrathea.sshTransport -> magrathea.repositoryGovernance "Leak no policy, profile, stable UUID, route, or filesystem details"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Perform no object promotion or ref mutation; refs/heads/main remains at A"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Delete the physical per-attempt quarantine"
      magrathea.sshTransport -> magrathea.bareRepositoryStore "Confirm A stays ordinarily visible and B remains absent after cleanup"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Reload the exact denial audit after the SQLite store reopens"
      autoLayout lr
    }

    dynamic magrathea.repositoryGovernance "ReceivePackGovernanceIntegrityQuarantine" {
      title "Runtime: Receive-Pack Governance Integrity Quarantine"
      description "A failed pinned-authority check atomically fences one repository with bounded evidence before generic denial; cleanup promotes nothing and leaves hosted refs and ordinary objects unchanged."
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.bareRepositoryStore "1. Ingest incoming objects only into a fresh physical quarantine"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.repositoryGovernance.executeGovernedReceivePackUseCase "2. Submit stable UUID and exact commands while objects remain quarantined"
      magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "3. Check fresh direct push permission and repository writability"
      magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore "4. Deny when the repository-scoped integrity fence is active"
      magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification "5. Require verified authority before intent, policy audit, or Git effects"
      magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "6. Pin one existing commit and read exact binding, source, and manifest"
      magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.governanceGitStore "7. Read private authority without creation or moving-head rereads"
      magrathea.repositoryGovernance.receivePackGovernanceAuthorityVerification -> magrathea.repositoryGovernance.strictPolicyYamlValidator "8. Verify compatibility, identity, normalized semantics, and hash"
      magrathea.repositoryGovernance.executeGovernedReceivePackUseCase -> magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore "9. Atomically activate quarantine and request bounded operator evidence"
      magrathea.repositoryGovernance.sqliteGovernanceIntegrityQuarantineStore -> magrathea.metadataStore "10. Commit the fence and evidence before generic denial"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.repositoryGovernance.executeGovernedReceivePackUseCase "11. Receive only the tenant-neutral ref update rejection"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.bareRepositoryStore "12. Delete quarantine without promotion or hosted-ref mutation"
      autoLayout lr
    }

    dynamic magrathea "QuarantinedGovernedPushTarget" {
      title "Runtime: Quarantined Governed Push"
      description "Future safety increment beyond current one-command paths: recoverable promotion failure, universal fencing and reconciliation, and server-mandatory atomic multi-command refs."
      magrathea.sshTransport -> magrathea.repositoryGovernance "Hand off one stable-ID complete command set without ref mutation"
      magrathea.repositoryGovernance -> magrathea.gitRepository "Create physical per-attempt quarantine and stage incoming objects"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Keep staged objects outside ordinary repository object storage"
      magrathea.repositoryGovernance -> magrathea.namespaceCatalog "Resolve current writable state and direct REPOSITORY_PUSH"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Load current stable-ID authority"
      magrathea.repositoryGovernance -> magrathea.governanceGitStore "Resolve the current exact binding and immutable compiled profile"
      magrathea.repositoryGovernance -> magrathea.gitRepository "On denial, discard quarantined objects without changing ordinary objects or refs"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Persist accepted records and open the universal mutation fence"
      magrathea.gitRepository -> magrathea.repositoryGovernance "Reject mediated mutations while the fence remains open"
      magrathea.repositoryGovernance -> magrathea.gitRepository "Promote accepted objects and request one atomic command-set update"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Apply all expected-ID ref changes in one server-mandatory transaction"
      magrathea.repositoryGovernance -> magrathea.metadataStore "Reconcile the outcome, record completion, and close the fence"
      autoLayout lr
    }

    dynamic magrathea.sshTransport "SshRequestRejection" {
      title "Runtime: Restricted SSH Request Rejection"
      description "Rejects shell, PTY, upload-archive, nested or arbitrary exec, and traversal, absolute, or NUL paths before resolution, authorization, or storage, with one no-disclosure response."
      collaborator -> gitClient "1. Request shell, PTY, upload-archive, nested exec, or unsafe path"
      gitClient -> magrathea.sshTransport.restrictedSshGitCommandBoundary "2. Receive a generic rejection before any repository port is invoked"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestOpen" {
      title "Runtime: PR-001 — Open Pull Request"
      description "Alice opens a pull request from feature/navigation to main: authorizes source-read and target-read, validates current tips, and persists the new PR."
      collaborator -> magrathea.webExperience "1. Request open pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.openPullRequestUseCase "2. Invoke open PR use case" "In-process application port"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.namespaceCatalog "3. Resolve stable source and target repository identities" "In-process application port"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "4. Check source-read and target-read permission" "Reactor Mono"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "5. Persist the new pull request" "Reactor Mono"
      magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "6. Implement PR persistence" "Reactive port"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "7. Store pull request in SQLite" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestComment" {
      title "Runtime: PR-002 — Add Comment"
      description "Bob adds a comment to an open PR: checks view/comment permission, persists the comment."
      collaborator -> magrathea.webExperience "1. Request add comment" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.addCommentUseCase "2. Invoke add comment use case" "In-process application port"
      magrathea.codeReview.addCommentUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "3. Check view/comment permission" "Reactor Mono"
      magrathea.codeReview.addCommentUseCase -> magrathea.codeReview.pullRequestRepositoryPort "4. Persist the comment" "Reactor Mono"
      magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "5. Implement comment persistence" "Reactive port"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "6. Store comment in SQLite" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestClose" {
      title "Runtime: PR-003 — Close Pull Request"
      description "Alice closes an open PR: checks close permission, updates PR status to CLOSED."
      collaborator -> magrathea.webExperience "1. Request close pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.closePullRequestUseCase "2. Invoke close PR use case" "In-process application port"
      magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "3. Check close permission" "Reactor Mono"
      magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "4. Update PR status to CLOSED" "Reactor Mono"
      magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "5. Implement PR status update" "Reactive port"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "6. Store updated PR status in SQLite" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestMerge" {
      title "Runtime: PR-004 — Merge Pull Request"
      description "Bob merges an authorized and mergeable PR: revalidates tips, authorization, policy, and executes merge commit with expected-ID target CAS."
      collaborator -> magrathea.webExperience "1. Request merge pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.executePullRequestMergeUseCase "2. Invoke execute merge use case" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "3. Read current PR, approval, check, and permission state" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "4. Reauthorize merge permission at execution" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.identityAccess "5. Reauthorize pull request and target-ref mutations" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.namespaceCatalog "6. Resolve stable source and target repository identities" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance "7. Request mutation decision from current review, actor, binding, and ref facts" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "8. Read current source/target tips and request expected-ID ref update" "In-process application port"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. Update target ref only while expected IDs match"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "10. Record merged state and audit" "Reactor Mono"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestStaleMerge" {
      title "Runtime: PR-005 — Stale Ref Makes Merge Decision Stale"
      description "Stale source/target tip IDs cause revalidation failure and rejection of the merge."
      collaborator -> magrathea.webExperience "1. Request merge pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.executePullRequestMergeUseCase "2. Invoke execute merge use case" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "3. Read current PR, approval, check, and permission state" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "4. Reauthorize merge permission at execution" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.identityAccess "5. Reauthorize pull request and target-ref mutations" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.namespaceCatalog "6. Resolve stable source and target repository identities" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "7. Read current source/target tips — stale IDs detected" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "8. Record merge rejection due to stale tips" "Reactor Mono"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestRevokedMerge" {
      title "Runtime: PR-006 — Merge Permission Revoked Before Execution"
      description "Merge permission is revoked between PR read and execution-time reauthorization, causing rejection."
      collaborator -> magrathea.webExperience "1. Request merge pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.executePullRequestMergeUseCase "2. Invoke execute merge use case" "In-process application port"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "3. Read current PR, approval, check, and permission state" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "4. Reauthorize merge permission at execution — revoked" "Reactor Mono"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "5. Record merge rejection due to revoked permission" "Reactor Mono"
      autoLayout lr
    }

    dynamic magrathea.webExperience "ApiRootDiscovery" {
      title "Runtime: Authorization-Filtered HAL API Root Discovery"
      description "Authenticated client discovers /api and receives only links authorized for their principal."
      apiClient -> magrathea.webExperience.restApiRootHandler "1. GET /api with Authorization Bearer token"
      magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.restApiAuthorizationPort "2. Query principal permissions"
      magrathea.webExperience.restApiRootHandler -> magrathea.identityAccess "3. Resolve current authorization decisions"
      magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.localBearerAdmissionBoundary "4. Verify bearer token and extract principal"
      magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.oidcBearerAdmissionBoundary "5. Verify OIDC bearer token if OIDC mode"
      magrathea.webExperience.restApiRootHandler -> apiClient "6. Return HAL+JSON with only authorized links"
      autoLayout lr
    }

    dynamic magrathea.webExperience "ApiProblemResponse" {
      title "Runtime: RFC 9457 Safe Problem Response"
      description "Any REST request failure produces a stable application/problem+json with correlation ID and safe diagnostics."
      apiClient -> magrathea.webExperience.restApiRootHandler "1. Request that fails validation, authorization, or domain logic"
      magrathea.webExperience.restApiRootHandler -> magrathea.webExperience.problemBuilder "2. Delegate error to RFC 9457 builder"
      magrathea.webExperience.problemBuilder -> magrathea.webExperience.restApiRootHandler "3. Return problem with stable type, correlation ID, and safe errors[]"
      magrathea.webExperience.restApiRootHandler -> apiClient "4. Return application/problem+json response"
      autoLayout lr
    }

    dynamic magrathea.webExperience "PolicyPreview" {
      title "Runtime: GOV-021 — Policy Preview"
      description "Alice selects an exact profile while creating a repository; preview is read-only and never creates, binds, or makes the repository writable."
      apiClient -> magrathea.webExperience.policyPanelHandler "1. GET /api/repositories/{repositoryId}/policy/preview?family=magrathea:git-flow&version=1.0.0"
      magrathea.webExperience.policyPanelHandler -> magrathea.webExperience.policyPanelAuthorizationPort "2. Query principal preview permission"
      magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.profilePreviewPort "3. Request profile preview"
      magrathea.repositoryGovernance.profilePreviewPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "4. Resolve exact profile definition and compiled snapshot"
      magrathea.repositoryGovernance.profilePreviewPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "5. Resolve current binding revision context"
      magrathea.repositoryGovernance.profilePreviewPort -> magrathea.webExperience.policyPanelHandler "6. Return preview with provenance, compatibility, hash, bootstrap requirements"
      magrathea.webExperience.policyPanelHandler -> apiClient "7. Return authorization-filtered preview; no creation, binding, or writability side effect"
      autoLayout lr
    }

    dynamic magrathea.webExperience "UpgradeDiff" {
      title "Runtime: GOV-022 — Upgrade Diff"
      description "Alice requests a same-family semantic diff between current version 1.0.0 and candidate 1.0.1; activation requires acknowledgement."
      apiClient -> magrathea.webExperience.policyPanelHandler "1. GET /api/repositories/{repositoryId}/policy/diff?source=1.0.0&candidate=1.0.1"
      magrathea.webExperience.policyPanelHandler -> magrathea.webExperience.policyPanelAuthorizationPort "2. Query principal preview permission for both versions"
      magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.semanticDiffPort "3. Request semantic diff"
      magrathea.repositoryGovernance.semanticDiffPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "4. Resolve source and candidate profile versions"
      magrathea.repositoryGovernance.semanticDiffPort -> magrathea.repositoryGovernance.policyCompilerEvaluator "5. Compute changed protections, gates, lifecycle effects"
      magrathea.repositoryGovernance.semanticDiffPort -> magrathea.webExperience.policyPanelHandler "6. Return exact versions, hashes, and impact analysis"
      magrathea.webExperience.policyPanelHandler -> apiClient "7. Return diff; activation unavailable until acknowledgement"
      autoLayout lr
    }

    dynamic magrathea.webExperience "ConformanceReport" {
      title "Runtime: GOV-023 — Conformance Report"
      description "Alice views a conformance report against candidate profile hash; report labels stale when relevant facts change."
      apiClient -> magrathea.webExperience.policyPanelHandler "1. GET /api/repositories/{repositoryId}/policy/conformance?candidate=sha256:profile-b"
      magrathea.webExperience.policyPanelHandler -> magrathea.webExperience.policyPanelAuthorizationPort "2. Query principal preview permission"
      magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.conformanceReportPort "3. Request conformance report"
      magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "4. Resolve candidate profile definition"
      magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "5. Resolve current binding and snapshot facts"
      magrathea.repositoryGovernance.conformanceReportPort -> magrathea.repositoryGovernance.policyCompilerEvaluator "6. Evaluate snapshot conformance"
      magrathea.repositoryGovernance.conformanceReportPort -> magrathea.webExperience.policyPanelHandler "7. Return violations, remediation, staleness label"
      magrathea.webExperience.policyPanelHandler -> apiClient "8. Return report; stale report cannot activate upgrade"
      autoLayout lr
    }

    dynamic magrathea.webExperience "PolicyHistory" {
      title "Runtime: GOV-024 — Policy History"
      description "Alice views binding revision history and policy audit decisions; rollback presented as new binding revision."
      apiClient -> magrathea.webExperience.policyPanelHandler "1. GET /api/repositories/{repositoryId}/policy/history"
      magrathea.webExperience.policyPanelHandler -> magrathea.webExperience.policyPanelAuthorizationPort "2. Query principal view-history permission"
      magrathea.webExperience.policyPanelHandler -> magrathea.repositoryGovernance.policyHistoryPort "3. Request policy history"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "4. Query binding revision history"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteAcceptedReceivePackAuditStore "5. Query accepted push audit records"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteReceivePackPermissionDenialAuditStore "6. Query permission denial audit records"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteRawReceivePackDenialAuditStore "7. Query raw policy denial audit records"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.repositoryGovernance.sqliteGovernanceResourceAuditStore "8. Query resource admission audit records"
      magrathea.repositoryGovernance.policyHistoryPort -> magrathea.webExperience.policyPanelHandler "9. Return binding entries and policy decisions"
      magrathea.webExperience.policyPanelHandler -> apiClient "10. Return history with family, version, hash, revision, actor, reason, outcome"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "ReactiveEventLoopIsolation" {
      title "Runtime: Reactive Event-Loop Isolation and Saturation Handling"
      description "Shows how blocking Argon2id, key generation, and key replacement work is delegated to dedicated bounded executors. Queue exhaustion produces controlled Unavailability outcomes instead of blocking the event loop."
      administrator -> magrathea.webExperience.localCredentialExchangeHttpAdapter "1. Present credentials via HTTPS"
      magrathea.webExperience.localCredentialExchangeHttpAdapter -> magrathea.identityAccess.localCredentialExchangeService "2. Delegate credential exchange on the event-loop thread"
      magrathea.identityAccess.localCredentialExchangeService -> magrathea.identityAccess.argon2idLocalCredentialVerifier "3. Request Argon2id verification"
      magrathea.identityAccess.argon2idLocalCredentialVerifier -> magrathea.identityAccess.argon2idBlockingWorkScheduler "4. Offload verification to bounded executor"
      magrathea.identityAccess.argon2idBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "5. Report queue exhaustion on saturation"
      magrathea.identityAccess.overloadGuard -> magrathea.identityAccess.localCredentialExchangeService "6. Map saturation to controlled Unavailability"
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.identityAccess.keyGenerationBlockingWorkScheduler "7. Delegate P-256 key generation to bounded executor"
      magrathea.identityAccess.installationSigningKeyAdapter -> magrathea.identityAccess.keyReplacementBlockingWorkScheduler "8. Delegate key file replacement to bounded executor"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.keyGenerationBlockingWorkScheduler "9. Delegate recovery key generation to bounded executor"
      magrathea.identityAccess.crashSafeLocalAdministratorRecoveryAdapter -> magrathea.identityAccess.keyReplacementBlockingWorkScheduler "10. Delegate recovery key file replacement to bounded executor"
      magrathea.identityAccess.keyGenerationBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "11. Report queue exhaustion"
      magrathea.identityAccess.keyReplacementBlockingWorkScheduler -> magrathea.identityAccess.overloadGuard "12. Report queue exhaustion"
      magrathea.identityAccess.overloadGuard -> magrathea.identityAccess.localAdministratorRecoveryService "13. Map saturation to controlled Unavailability"
      autoLayout lr
    }

    dynamic magrathea.identityAccess "StartupSecurityValidation" {
      title "Runtime: Startup Security Validation"
      description "Shows pre-bind security validation sequence: the installation operator triggers lifecycle gate, which invokes SecurityValidationConfiguration to validate security mode, transport binding, and OIDC issuer pre-bind before allowing listener startup."
      installationOperator -> magrathea.identityAccess.localAdministratorCommandAdapter "1. Run stopped-service operations"
      magrathea.identityAccess.localRuntimeStartupCheck -> magrathea.identityAccess.securityValidationConfiguration "2. planned: would trigger pre-bind validation (no production caller today)"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.securityModeValidator "3. Validates security mode"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.listenerTransportValidator "4. Validates transport binding"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.oidcPreBindValidator "5. Validates OIDC issuer pre-bind"
      magrathea.identityAccess.securityModeValidator -> magrathea.identityAccess.localCredentialExchangeService "6. Confirms LOCAL mode"
      magrathea.identityAccess.securityModeValidator -> magrathea.identityAccess.oidcBearerAuthenticationManager "7. Confirms OIDC mode"
      magrathea.identityAccess.listenerTransportValidator -> magrathea.webExperience.localBearerAdmissionBoundary "8. Confirms TLS transport"
      magrathea.identityAccess.oidcPreBindValidator -> magrathea.identityAccess.trustedOidcIssuerClient "9. Fetches and validates issuer metadata"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.localRuntimeStartupCheck "10. planned: would report the validation result to startup"
      autoLayout lr
    }

    dynamic magrathea "MergeTopologyVariants" {
      title "Runtime: Merge Topology Variants — MERGE_COMMIT, SQUASH, FAST_FORWARD_ONLY"
      description "Three parallel merge topology lanes: existing two-parent MERGE_COMMIT merge commit via LocalBarePullRequestMergeAdapter (existing), planned SQUASH (single-parent squash) via LocalBareFeatureFinishAdapter (planned), and planned FAST_FORWARD_ONLY (reject divergence) via LocalBareFeatureFinishAdapter (planned)."
      collaborator -> magrathea.webExperience "1. Request merge pull request" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview "2. Delegate merge request; read PR state, reauthorize, resolve identities" "In-process application port"
      // ── MERGE_COMMIT lane (existing) ──
      magrathea.codeReview -> magrathea.repositoryGovernance "3a. [MERGE_COMMIT] Request mutation decision with existing two-parent merge strategy" "In-process application port"
      magrathea.repositoryGovernance -> magrathea.gitRepository "4a. Read source/target tips and execute two-parent merge commit with expected-ID CAS" "Reactor Mono"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "5a. Update target ref only while expected IDs match" "JGit/filesystem on bounded scheduler"
      magrathea.codeReview -> magrathea.metadataStore "6a. Record merged state, audit, and journal MERGE_COMMIT completion" "SQLite/JDBC on bounded scheduler"
      // ── SQUASH lane (planned) ──
      magrathea.webExperience -> magrathea.codeReview "3b. [SQUASH] Invoke Code Review with squash strategy; read PR, reauthorize (planned)" "In-process application port"
      magrathea.codeReview -> magrathea.repositoryGovernance "4b. Request mutation decision with SQUASH strategy (planned)" "In-process application port"
      magrathea.repositoryGovernance -> magrathea.gitRepository "5b. Squash all feature commits into single parent and update target ref (planned)" "Reactor Mono"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "6b. Create squash commit and update target ref atomically (planned)" "JGit/filesystem on bounded scheduler"
      magrathea.codeReview -> magrathea.metadataStore "7b. Record merged state, audit, and journal SQUASH completion (planned)" "SQLite/JDBC on bounded scheduler"
      // ── FAST_FORWARD_ONLY lane (planned) ──
      magrathea.webExperience -> magrathea.codeReview "3c. [FAST_FORWARD_ONLY] Invoke Code Review with fast-forward-only strategy; read PR, reauthorize (planned)" "In-process application port"
      magrathea.codeReview -> magrathea.repositoryGovernance "4c. Request mutation decision with FAST_FORWARD_ONLY strategy (planned)" "In-process application port"
      magrathea.repositoryGovernance -> magrathea.gitRepository "5c. Verify fast-forward, reject divergence, update target ref (planned)" "Reactor Mono"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "6c. Update ref only if fast-forward possible, reject otherwise (planned)" "JGit/filesystem on bounded scheduler"
      magrathea.codeReview -> magrathea.metadataStore "7c. Record merged state, audit, and journal FAST_FORWARD_ONLY completion (planned)" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    deployment magrathea "Production - Single Node" "SingleNodeDeployment" {
      title "Deployment: Single-Node MVP"
      description "Co-deploys seven backend contexts while isolating metadata, installation keys, governance authority, and hosted repositories in durable stores."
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
      element "Planned" {
        background #fff2cc
        color #5f4b00
        stroke #b38f00
      }
      element "Test Boundary" {
        background #e8f1ff
        color #17365d
        stroke #3b82f6
        strokeWidth 3
      }
      element "Trust Boundary" {
        stroke #7c3aed
        strokeWidth 4
      }
      element "Owner-Only Trust Boundary" {
        stroke #7c3aed
        strokeWidth 4
      }
      relationship "Test Boundary" {
        color #3b82f6
        dashed true
      }
      relationship "Trusted HTTPS" {
        color #7c3aed
        thickness 3
      }
      relationship "Planned" {
        color #b38f00
        dashed true
      }
    }

    theme default
  }

  configuration {
    scope softwaresystem
  }
}
