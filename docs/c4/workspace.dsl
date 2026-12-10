workspace "Magrathea Git" "Designed self-hosted Git collaboration across identity, catalog, Git storage, governance, SSH, review, web, and external integration boundaries." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software and collaborates through repositories, groups, and pull requests."
    administrator = person "Administrator" "Operates the server and administers identities, access, groups, and repositories."
    installationOperator = person "Installation Operator" "Controls the local operating-system account and performs stopped-service installation operations."
    gitClient = softwareSystem "Git Client" "External developer tool that manages local Git worktrees and uses the Git smart protocol over SSH." "External"
    gitTransferRunner = softwareSystem "Git Bundle Transfer Runner" "Workstation command that coordinates verified Git bundle transfer and optional restoration of the captured symbolic default. Reports native push deadlines and reobserves destination refs on retry." "External"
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
        localSshKeyEnrollment = component "Stopped-Service LOCAL SSH Key Enrollment" "Binds the exact public key to the existing LOCAL administrator UUID. Exact active bindings replay and revoked or foreign bindings are refused. The packaged CLI holds the installation lock. Repository grants come from Namespace Catalog." "Java 21; Reactor Mono; SQLite transaction"
        localAdministratorCommandAdapter = component "Packaged Local Administrator Command" "Dispatches recovery through no-flag TTY or --secret-stdin without accepting a secret from arguments, environment, or HTTP." "Java 21 command-line adapter"
        offlineLocalAdministratorRecoverySession = component "Offline Local Administrator Recovery Session" "Assembles one stopped-service operation and holds the installation lock until recovery resources close." "Java 21; bounded recovery scheduler"
        localAdministratorRecoveryService = component "Local Administrator Recovery Service" "Resumes only the same pending secret; a same-current-secret post-COMMIT retry is idempotent, while a different secret starts recovery." "Java 21; Reactor Mono"
        localAdministratorRecoveryRepositoryPort = component "Local Administrator Recovery Repository Port" "Defines durable intent, prepared-key activation, atomic credential and audit completion, and committed-recovery lookup." "Java interface; Reactor Mono"
        crashSafeLocalAdministratorRecoveryAdapter = component "Crash-Safe Local Administrator Recovery Adapter" "Coordinates durable SQLite intent, prepared P-256 material, atomic key replacement, and transactional completion under a held owner-only installation lock." "Xerial SQLite JDBC; filesystem; bounded Reactor scheduler"
        argon2idRecoveryCredentialHasher = component "Argon2id Recovery Credential Hasher" "Produces a fresh bounded Argon2id v19 PHC credential from the selected offline secret channel." "Spring Security Crypto; bounded Reactor scheduler"
        ownerOnlyInstallationLock = component "Owner-Only Installation Lock" "Provides process-wide and operating-system exclusion for the owner-only, no-symlink data directory." "POSIX file lock and live-process owner marker"
        localRuntimeStartupCheck = component "LOCAL Runtime Startup Check" "Spring context startup behavior in `LocalCatalogConfiguration.localRuntimeInstallationLock`: acquires the owner-only installation lock and requires complete recovery state before LOCAL identity beans are created. The explicit development SSH launcher enrolls the key before this check and starts both listeners on loopback with a persistent host key." "Spring Boot context initialization; Java 21 POSIX file lock and SQLite validation"
        localAdministratorRecoveryState = component "Local Administrator Recovery State Guard" "Rejects prepared-key, SQLite intent, journal, WAL, or SHM residue before LOCAL runtime assembly." "Java 21; filesystem and SQLite validation"
        oidcBearerAuthenticationManager = component "OIDC Bearer Authentication Manager" "Validates before exact binding resolution; emits UUID-only admission or opaque no-admission with no claim-derived grants." "Spring Security reactive resource server; Reactor Mono"
        oidcAccessTokenDecoder = component "Strict RFC 9068 Access-Token Validator" "Enforces exact issuer/audience, RFC 9068 types/claims, <=60m lifetime, 30s skew, RS256/ES256, RSA >=2048, issuer keys, and rejects ID tokens and token key URLs." "Nimbus JOSE + JWT; Reactor Mono"
        trustedOidcIssuerClient = component "Trusted OIDC Issuer Client" "Fetches trusted issuer discovery/JWKS with 2s connect, 3s response, 256KiB decoded body, live-only <=15m caches, coalesced refresh, and 10s failure throttle." "TLS with owner-only trust store; bounded Reactor scheduler" "Component,Trust Boundary"
        externalSubjectKey = component "External Subject Key" "Represents exact decoded issuer and subject sequences without case folding, URI normalization, or Unicode normalization." "Java 21 record"
        externalBearerPrincipalResolutionService = component "External Bearer Principal Resolution Service" "Resolves an exact external subject key only through a current durable active binding to an immutable local UUID." "Java 21; Reactor Mono"
        externalPrincipalBindingRepositoryPort = component "External Principal Binding Repository Port" "Defines read-only exact active external-subject binding resolution to an immutable local UUID." "Java interface; Reactor Mono"
        manageExternalPrincipalBinding = component "Manage External Principal Binding" "The owner enables or revokes an exact issuer and subject. A first assignment receives a UUID and reactivation retains it." "Identity and Access application service"
        externalReviewerDirectory = component "External Reviewer Directory" "Looks up a bounded set of active exact subject or principal matches and supplies labels for assigned stable IDs." "Read-only SQLite projection"
        sqliteExternalBindingAdministration = component "SQLite External Binding Administration" "Changes one binding atomically under the installation lock." "Xerial SQLite JDBC on a bounded scheduler"
        sqliteExternalPrincipalBindingRepository = component "SQLite External Principal Binding Adapter" "Reads exact case-sensitive active issuer-subject bindings from owner-bound durable SQLite on dedicated bounded capacity." "Xerial SQLite JDBC; bounded Reactor scheduler"
        argon2idBlockingWorkScheduler = component "Argon2id Blocking Work Scheduler" "Dedicated bounded executor for Argon2id credential verification, hashing, and cost-matched dummy operations." "bounded Reactor scheduler"
        keyGenerationBlockingWorkScheduler = component "Signing-Key Generation Blocking Work Scheduler" "Dedicated bounded executor for P-256 signing-key material generation." "bounded Reactor scheduler"
        keyReplacementBlockingWorkScheduler = component "Signing-Key Replacement Blocking Work Scheduler" "Dedicated bounded executor for atomic owner-only signing-key file replacement and fsync operations." "bounded Reactor scheduler"
        overloadGuard = component "Overload Guard" "Detects bounded queue exhaustion (RejectedExecutionException) and maps to controlled Unavailability.SCHEDULER_SATURATION outcomes instead of blocking the event loop." "Java 21; Reactor Mono" "Component,Planned"
        securityModeValidator = component "SecurityModeValidator" "Validates the exact LOCAL/OIDC mode and the supplied inactive-mode configuration indicator." "Java 21; synchronous validation" "Component"
        listenerTransportValidator = component "ListenerTransportValidator" "Requires cleartext at 127.0.0.1 or non-loopback TLS 1.2/1.3 with readable owner-only non-symlink files." "Java 21; filesystem validation" "Component"
        oidcPreBindValidator = component "OidcPreBindValidator" "Checks HTTPS issuer/metadata URI shape, audience, and host consistency; does not fetch metadata/JWKS." "Java 21; synchronous validation" "Component"
        securityValidationConfiguration = component "SecurityValidationConfiguration" "Runs aggregate security validation from a SmartInitializingSingleton in a WebServerApplicationContext before the HTTP listener starts." "Spring Boot; Java 21" "Component"
      }

      namespaceCatalog = container "Namespace Catalog" "Owns stable group and repository identities, hierarchy, canonical routes, sibling reservations, repository kinds, and catalog lifecycle state." "Java 21; Reactor; Xerial SQLite JDBC" "Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "Handles stable-GroupId hierarchy commands, bounded immediate-child navigation, repository commands, stable identities, kinds, and canonical routes." "Java 21; Reactor Mono/Flux"
        requestRepositorySummaryUseCase = component "Repository Summary Authorization Use Case" "Resolves a canonical route to stable repository identity, then returns a summary and inherited read scope only when currently granted." "Java 21; Reactor Mono"
        verifiedGovernedAdmission = component "Verified Governed Repository Admission" "Admits the verified governed repository under its stable parent using the existing repository UUID and sibling name." "Java application port"
        governedRepositoryCreation = component "Governed Repository Creation Use Case" "Authorizes creation, persists pending catalog metadata, and creates authoritative binding revision one." "Java 21; Reactor Mono"
        repositoryCreationAuthorizationPort = component "Repository Creation Authorization Port" "Defines reactive repository-creation authorization for a principal and target group." "Java interface; Reactor Mono"
        currentGroupRepositoryCreationAuthorization = component "Current Group Repository-Creation Authorization" "Selects the deepest current positive REPOSITORY_CREATE grant on the target group ancestry." "Java 21; Reactor Mono"
        currentGroupPermissionQueryPort = component "Current Group Permission Query Port" "Finds the deepest current positive permission grant at a target group or ancestor." "Java interface; Reactor Mono"
        repositoryGovernanceQuery = component "Repository Governance Query" "Joins catalog metadata with the authoritative profile binding for governance queries." "Java 21; Reactor Mono"
        governanceAuthorityPorts = component "Installed Profile and Binding Authority Ports" "Resolves installed profiles and creates or reads immutable repository bindings." "Java interfaces; Reactor Mono"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "Defines hierarchy, repository, current positive group grants, and governed-pending writes." "Java interface; Reactor Mono"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "Defines repository listing, canonical route resolution, current inherited read-scope lookup by stable identity, and governed metadata queries." "Java interface; Reactor Flux/Mono"
        catalogInspectionCommand = component "Packaged Catalog Inspection Command" "Admits the installation owner through the stopped-service lock and renders the bounded report." "Java 21 CLI adapter"
        sqliteSiblingReservationInspection = component "SQLite Sibling Reservation Inspection" "Implements the Catalog inspection query contract over one read-only snapshot and returns exact unmatched compatibility keys." "Xerial SQLite JDBC on a bounded scheduler"
        catalogReservationReleaseCommand = component "Packaged Catalog Reservation Release Command" "Admits the installation owner through the stopped-service lock, submits one exact compatibility key, and renders the result." "Java 21 CLI adapter"
        sqliteSiblingReservationRelease = component "SQLite Sibling Reservation Release" "Checks ownership and retained recovery evidence and deletes at most one unclaimed exact compatibility key in a writer transaction." "Xerial SQLite JDBC on a bounded scheduler"
        catalogGroupGrantMigrationCommand = component "Packaged Group Grant Migration Command" "Checks the owner-only installation under the stopped-service lock and renders the migration outcome." "Java 21 CLI adapter"
        sqliteGroupGrantMigration = component "SQLite Group Grant Migration" "Rebuilds the existing path-keyed permission table from exact stable GroupId mappings in one transaction." "Xerial SQLite JDBC on a bounded scheduler"
        catalogLegacyGroupMigrationCommand = component "Packaged Legacy Group Migration Command" "Opens the stopped installation under its owner-only lock and reports identity and grant migration results." "Java 21 CLI adapter"
        sqliteLegacyGroupMigration = component "SQLite Legacy Group Migration" "Admits stable Group identities and parent links, protects sibling names and converts existing grants in a single transaction." "Xerial SQLite JDBC on a bounded scheduler"
        catalogLegacyRepositoryAdmissionCommand = component "Packaged Historical Repository Admission" "Selects a canonical Repository UUID and holds the stopped owner-only installation lock." "Java 21 CLI adapter"
        admitVerifiedLegacyRepository = component "Admit Verified Legacy Repository" "Resolves historical kind evidence and coordinates read-only hosted and private authority verification before current-state admission." "Java 21; Reactor Mono"
        catalogLegacyRepositoryInventoryCommand = component "Packaged Historical Repository Inventory" "Requests and renders a bounded legacy UUID page under the stopped owner-only installation lock." "Java 21 CLI adapter"
        inventoryLegacyRepositories = component "Inventory Legacy Repositories" "Projects per-UUID eligibility from the Catalog, native hosted Git and private policy evidence." "Java 21; Reactor Mono/Flux"
        sqliteLegacyRepositoryMigration = component "SQLite Historical Repository Migration" "Reads bounded UUID windows and admission evidence. Commits exact READY state, stable reservation and immutable historical readiness evidence together." "Xerial SQLite JDBC on a bounded scheduler"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "Persists catalog metadata and grants. Online VANILLA creation records an immutable instant on the repository row. Older rows retain an unknown date. Reserves new subgroup names by stable parent GroupId and exact name in the group transaction. An exactly provisioned legacy repository awaiting its stable Group emits no web detail or inherited grant. Legacy offline provisioning checks the same reservation after resolving the parent route. Resolves inherited access and fresh direct stable-UUID push authority with prepared queries. Legacy VANILLA admission requires an unambiguous stable parent." "Xerial SQLite JDBC; bounded Reactor scheduler"
        governedRepositoryWriteAdmission = component "Governed Repository Write Admission" "Reserves current READ, direct PUSH and ready GOVERNED state for the exact branch or tag command." "Reactor Mono and SQLite reservation"
        vanillaRepositoryWriteAdmission = component "VANILLA Repository Write Admission" "Reserves current READ, direct PUSH and ready VANILLA state for a bounded write under stable repository identity." "Reactor Mono and SQLite reservation"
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

      repositoryAnalytics = container "Repository Analytics" "Projects default-branch languages and selected-revision commit authors and weekly activity from authorized Git data." "Java 21, Reactor" "Bounded Context" {
        commitAuthorAnalytics = component "Repository Commit Author Analytics" "Dates the bounded Git author window and projects twelve UTC weeks of activity by author." "Java 21, Reactor Mono"
        languageAnalytics = component "Repository Language Analytics" "Classifies committed blob bytes and refreshes changed default selections for recently read repositories. Every response still admits and captures the authorized Git source. A required object failure from Git withholds a report." "Java 21, bounded Reactor scheduler"
        languageObservations = component "Repository Language Observations" "Retains bounded, expiring, rebuildable measurements and rotates up to four recent sources per cycle." "In-process Java 21 projection"
      }

      gitRepository = container "Git Repository Service" "Owns hosted Git objects, refs, UUID-only repository provisioning, policy bootstrap, exact-commit reads, and conditional ref mutations." "Java 21; Reactor; JGit 7.3.0.202506031305-r" "Bounded Context" {
        gitImportSourceCaptureCommand = component "Packaged Git Source Capture Command" "Selects the source repository, new bundle path and verification scratch, and displays the capture receipt." "Java 21 CLI adapter"
        nativeGitBundleSourceCapture = component "Native Git Bundle Source Capture" "Observes native source refs and HEAD, stages a standalone bundle and publishes the verified artifact." "GitBundleSourceCapture application port; Reactor Mono; bounded native Git"
        gitImportInventoryCommand = component "Packaged Git Import Inventory Command" "Accepts one staged bundle file selected by the OS-local operator and renders its native header inventory." "Java 21 CLI adapter"
        gitImportBundleVerificationCommand = component "Packaged Git Bundle Verification Command" "Selects the staged bundle and the scratch filesystem and reports verified payload evidence." "Java 21 CLI adapter"
        gitImportTransferPlanCommand = component "Packaged Git Bundle Transfer Plan Command" "Reads the selected bundle digest and captured native destination advertisement and renders the transfer plan." "Java 21 CLI adapter"
        gitBundleTransferPlanning = component "Git Bundle Transfer Planning" "Compares exact direct source and observed destination refs and returns the pending writes or blocking conflicts." "Git Repository application query; Reactor Mono"
        nativeGitBundleInspection = component "Native Git Bundle Inspection" "Reads advertised refs, verifies the header and verifies a standalone payload with native Git in a private scratch repository." "GitBundleInspection application query; Reactor Mono; bounded native Git"
        createRepositoryCollaborationUseCase = component "Create Repository Collaboration Use Case" "Sequences governed pending creation before stable-ID hosted storage and returns git@configured-host[:port]:<canonical-namespace-path>.git as typed data." "Java 21; Reactor Mono"
        hostedRepositoryProvisioningPort = component "Hosted Repository Provisioning Port" "Provisions or verifies empty hosted Git storage from a stable repository UUID." "Java interface; Reactor Mono"
        localBareHostedRepositoryProvisioningAdapter = component "Local Bare Hosted Repository Provisioning Adapter" "Idempotently creates bare repository-format-v1 reftable storage, with Git discovery markers and a reftable-backed symbolic HEAD to main." "JGit 7.3.0.202506031305-r; filesystem; bounded Reactor scheduler"
        // The retained compatibility core has historical route-based evidence.
        // Production web reads use the stable-ID service and its current authorization contracts.
        repositoryPushActivity = component "Recorded SSH Push Activity" "Stores the sixty-four latest verified ref completion observations per repository, with exact UUID cursors and bounded read pages." "SQLite projection; bounded Reactor reads"
        stableRepositoryBrowsingUseCases = component "Stable Repository Browsing Use Cases" "Resolves authorized catalog context and fresh UUID read permission; bounded reads verify repository and selected commit identity, including directory path, immediate children, window bounds, scoped directory cursors, optional last changes on displayed entries, file path and size for previews, raw text and attachments, the source archive commit, directory and format, commit-detail parents, changed-file filter and page, copy source mode, whitespace mode, displayed context, exact ref targets, complete parent-relative attachment and single-commit mailbox attachment, the inspected commit and requested branch or tag containment position, the inspected commit for combined merge inspection, both endpoints, method, rename mode, copy source, whitespace, displayed context, optional Git patch-equivalence marks and both page positions for revision comparison, and the pinned file history, blame including ignore mode, optional movement tracing and traversal, filename search with bounded ranked pages and code search, both with an optional literal scope, and commit search with its optional literal path, commit type and optional excluded commit and full literal path history and changed-text filter, plus the requested branch for RSS. Canonical paths are projections only." "Java 21; Reactor Mono"
        governedTagAdmission = component "Governed Tag Admission ACL" "Obtains the exact Governance decision and reserves its verified profile and current Catalog grants during Git publication." "Bootstrap translation and bounded worker"
        developmentBranchAdmission = component "Development Branch Admission ACL" "Translates current Catalog grants and exact Governance decisions for branch and web file changes." "Bootstrap translation and bounded worker"
        recordBranchMutation = component "Record Branch Mutation" "Commits a pending exact branch attempt before Git publication and records the observed outcome." "Java 21 on the admitted bounded worker"
        sqliteRepositoryBranchAudit = component "SQLite Web Branch Mutation Audit" "Preserves exact commands, optional policy provenance and one terminal observation in an owner-only audit file." "Xerial SQLite JDBC"
        recoverBranchAudit = component "Recover Branch Audit" "Reconciles bounded branch and file audit windows from exact native Git witnesses." "Java 21 on one bounded worker per audit store"
        branchPublicationEvidence = component "Branch Publication Evidence" "Reads the exact attempt UUID and ref transition from the hosted reftable reflog." "Read-only JGit"
        repositoryDefaultBranch = component "Repository Default Branch" "Requests an exact symbolic default redirect under current VANILLA admission. An unborn default can adopt an existing branch or take a new unborn name." "Java 21 and Reactor Mono"
        localBareDefaultBranch = component "Hosted Default Branch Adapter" "Checks each exact branch condition, either a direct commit tip or expected absence, and retargets symbolic HEAD in one native Git transaction." "JGit on an admitted bounded worker"
        repositoryFileEdit = component "Repository File Changes" "Admits a file change or bounded upload batch on the chosen branch, passes all affected paths to governed admission and projects the confirmed Git identity." "Java 21 and Reactor Mono"
        recordFileMutation = component "Record File Mutation" "Records the prepared native ref transition and confirms its outcome under the current admission reservation." "Java 21 on the admitted bounded worker"
        sqliteRepositoryFileAudit = component "SQLite Web File Mutation Audit" "Retains exact file attempts, move and copy paths, ordered upload manifests, and terminal observations in an owner-only audit file." "Xerial SQLite JDBC"
        localBareWebFileEdit = component "Hosted File Change Adapter" "Rewrites literal tree entries, preserves the blob and mode for a move or copy, and publishes a guarded root or single-parent commit." "JGit on an admitted bounded worker"
        repositoryBranchCreation = component "Repository Branch Creation" "Resolves and publishes one expected-absent Git branch under current repository admission." "Java 21 and Reactor Mono"
        localBareHostedBranchCreation = component "Hosted Branch Creation Adapter" "Resolves exact native starts and peels annotated tags within hosted limits." "JGit on an admitted bounded worker"
        repositoryBranchDeletion = component "Repository Merged Branch Deletion" "Admits a confirmed branch and default selection under current Catalog access." "Java 21 and Reactor Mono"
        localBareHostedBranchDeletion = component "Hosted Merged Branch Deletion Adapter" "Proves Git ancestry and compares both observed tips and symbolic HEAD during deletion." "JGit on an admitted bounded worker"
        hostedReftableWriter = component "Hosted Reftable Writer" "Checks owner-only hosted storage and publishes exact guarded transactions with atomic branch publication witnesses." "JGit atomic reftable transactions"
        repositoryTagMutations = component "Repository Tag Mutations" "Validates the exact selection and annotation before expected-absent lightweight or annotated creation or expected-old deletion under current repository write admission. Commits exact audit intent before publishing and records the observed outcome." "Java 21 and Reactor Mono"
        readRepositoryTagAudit = component "Read Repository Tag Audit" "Reuses current development repository admission for one bounded SQLite audit window." "Java 21 and Reactor Mono"
        sqliteRepositoryTagAudit = component "SQLite Web Tag Mutation Audit" "Commits pending attempts and terminal observations. Reads one bounded repository-owned cursor window on the admitted worker." "Xerial SQLite JDBC"
        localBareHostedTagMutationAdapter = component "Hosted Tag Mutation Adapter" "Verifies the exact commit or direct tag identity, stores an immutable tag object for annotated creation, and writes one conditional atomic reftable update." "JGit under a bounded write reservation"
        stableRepositoryRefDiscovery = component "Stable Repository Ref Discovery" "Resolves current stable-ID READ, then captures bounded Git refs. Branch pages carry verified tip activity and one current policy observation for the captured refs. Tag inventory checks the requested order, exact reachability commit and matching ref window. Tag windows verify exact-object and reachability criteria with the current Git generation." "Java 21; Reactor Mono"
        repositoryBrowsingUseCases = component "Compatibility Repository Browsing Core" "Retained route-based application API under its original tests; not composed by the production HTTP boundary. Reauthorizes before bounded UUID-only hosted Git." "Java 21; Reactor Mono"
        repositoryReadAuthorizationPort = component "Repository Read Authorization Port" "Defines per-request canonical-route resolution and current REPOSITORY_READ admission, returning only stable UUID or denial." "Java interface; Reactor Mono"
        hostedRepositoryReadPort = component "Hosted Repository Read Port" "Defines UUID-only Git reads, including bounded tree and history at the captured Git HEAD and history at an exact branch or commit. Supports bounded trees, exact-commit files, attachment and source archive byte windows, typed ref discovery and dedicated branch and tag inventories with bounded name filtering and generation-bound continuation. Tag observations record signature data presence on the direct annotation. Bounded commit metadata records signature presence for the exact Git commit object. Commit details include bounded branches and peeled tags at the selected OID after a stable reftable observation. Independent reads observe branches containing the selected OID and the combined diff of an exact merge. Bounded history can include current tags peeled to displayed commit OIDs. Commit-pinned continuation replays a deterministic all-parent window under fixed Git work limits. It retains the commit window if tag evidence is unavailable. The bounded tree comparison projects exact line counts for the displayed text paths and reports coverage for the selected parent. The same formatter supplies bounded numbered hunks for commit detail and each standalone Compare file page. Commit inspection pairs exact or similar old and new paths after capturing a complete bounded window. Applicable committed attributes mark generated files in the selected comparison under separate path-context and attribute budgets. A separate read supplies a complete Git diff up to 128 KiB for an exact direct parent or root after fresh read admission. A separate read supplies an exact root or single-parent mailbox patch with current READ. Also supports comparison, file history and blame. Branch distances share the Compare parent traversal and cap work per tip and page. Branch activity reads the exact tip committer dates and pins filtered continuations to the initial UTC activity date. Commit search and recent branch feeds share a bounded all-parent walk. Results expose explicit limits and completeness. Native ancestry path binds the excluded commit, pinned tip, and history cursor." "Java interface; Reactor Mono"
        localBareHostedRepositoryReadAdapter = component "Local Bare Hosted Repository Read Adapter" "Captures one reftable generation for ref and history counts. Independently measures the regular file lengths beneath the hosted repository with a bounded descriptor-relative scan. Reads optional native Git last changes for the displayed directory window at its captured commit under a shared deadline. Runs bounded native Git shortlog and commit date reads with the captured mailmap. An unreadable required history commit stops Statistics. The default language inventory stops on required commit, tree, blob or committed attribute failures. The author read verifies its selected tree and checks native diagnostics before publishing counts. A capped date read preserves the shortlog report. Filters branch and tag names before forming typed ref windows and recaptures their reftable proof. Unavailable required branch, default or tag objects stop the selected window. Activity filters require the matched commit inputs before ordering the inventory. Tag creator-date order admits matching direct objects and checks the bounded native ref order. Tag reachability selects peeled commit targets at the exact authorized Git commit and verifies native diagnostics. Measures complete bounded attachments for exact commit parents, including text, binary data and recorded submodule changes. Formats exact single-commit mailbox patches with bounded native Git and the selected tree attributes. Uses native Git to classify admitted binary diff paths under the captured head tree’s attributes. Scopes Compare by an optional literal Git path before optional rename grouping, file pagination and complete patch serialization. The optional whitespace comparator changes displayed text edits and counts, while the patch uses exact text. Optional native copy detection reads the admitted trees with bounded Git subprocess isolation. The all-source mode preflights the scoped base candidates and verifies unchanged origins against both captured trees. The reversible regular download represents the full change set. Optional native Git patch equivalence marks the selected comparison page and withholds marks if the graph or historical object read is incomplete. Captures symbolic or detached HEAD, exact refs and objects. Rejects unsafe Git paths and non-blobs and closes resources after immutable materialization and ref proof. Distinguishes unavailable required snapshot objects from absent paths in tree, file preview, Raw and file attachment reads. Unqualified tree and history reads use the commit captured from Git HEAD. Ref discovery projects a symbolic default branch or a detached commit. At most four file attachment streams read bounded byte windows. ZIP and TAR.GZ honor the captured native Git export attributes with a bounded isolated process, verify emitted paths and modes against the Git tree, share two staging slots and compute digests of compressed bytes. Source archive failures can report a required unavailable Git object after corroborating the native diagnostic. The stage checks successful exports for missing committed attributes in the selected Git scope before publishing the archive. Included Git submodules export as empty directories at their captured gitlink paths. Temporary files supply the requested byte windows. Pinned blame runs native Git with an admitted object directory, private temporary repository and Linux process limits. It withholds partial attribution when a recognized required-object diagnostic confirms incomplete history. Bounded File history and Commits return the existing typed failure before publishing rows when an admitted history object is unavailable. First-parent File history follows only the first recorded parent at each merge and binds the choice to its continuation. Compare, Commit and its patch similarly require all objects used by the selected diff. Binary classification corroborates recognized native failures against the authorized object reader. Filename and code search share a bounded tree walk. Scoped code search skips unrelated subtrees and preserves literal file and directory paths. Optional whole-word matching follows fixed-string native Git boundaries in the C locale. Required search input failures withhold matches, and only code search opens the source blobs. Optional movement tracing attributes lines moved within a file or copied across files. Optional blame whitespace matching uses native Git and preserves the captured line text. Native first-parent blame identifies where a line entered the selected integration history. Commit search with a literal path, a commit type and optional excluded commit and full literal path history, changed text, a changed-lines pattern or an exact object ID selects ordered candidates through bounded native Git and checks for required object failures before projection. Metadata search and branch feeds report unavailable required graph commits before publishing their window. Commit containment binds each page to the repository, selected commit, ref namespace and snapshot generation. It runs native Git on bounded direct refs, then checks the same names, direct objects and update indices. Tag results preserve both the directly recorded object and recursively peeled commit. Combined merge inspection runs bounded native Git with the captured commit and ordered parents. It verifies applicable committed attributes using the raw combined candidate paths and withholds output when a required object is unavailable. Captures the exact Git blob ID from the committed file entry for bounded previews and typed preview-limit outcomes." "JGit 7.3.0.202506031305-r; filesystem; dedicated bounded Reactor scheduler"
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
        governedBranchPolicy = component "Governed Branch Policy" "Projects source changes and possible copy destinations from one verified profile. Evaluates the exact branch and every affected write path at publication." "Java 21; Governance application contract"
        governedTagPolicy = component "Governed Tag Policy" "Verifies the immutable published profile and evaluates the exact tag ref's direct-push rule." "Java 21; Governance application contract"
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
        readRefProtection = component "Read Ref Protection" "Resolves the current authorized policy mode for an exact branch or tag window, verifies one binding and its profile source, applies the shared receive-pack evaluator and projects declared merge rules for branches." "Java 21; Reactor Mono"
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

      sshTransport = container "SSH Transport" "Restricts public-key SSH to exact Git services and runs one-command receive-pack through fresh per-attempt object quarantine." "Java 21; Apache MINA SSHD; Reactor; JGit; native Git" "Bounded Context" {
        productionSshGitServer = component "Production SSH Git Server" "Starts the configured restricted listener and projects the authorized clone URI from the exact catalog route. Checks the installation tree incrementally at startup and after Git requests and repairs drifted Unix modes. Reports the persistent host key fingerprint in startup output." "Spring lifecycle; Apache MINA SSHD"
        publicKeySshSessionAuthentication = component "Public-Key SSH Session Authentication" "Accepts only the fixed username git, resolves active public keys to immutable principals, and maps LOCAL keys to the sole administrator UUID." "Java 21; Apache MINA SSHD; Reactor Mono"
        sshPushActivityRecorder = component "SSH Push Activity Recorder" "Translates a successful ref completion witness to a redacted activity entry after Git publication." "Bootstrap ACL; receive-pack worker"
        restrictedSshGitCommandBoundary = component "Restricted SSH Git Command Boundary" "Accepts exact single-quoted git-upload-pack and git-receive-pack requests and removes one optional Git transport suffix from the command argument. Rejects shell, PTY, unsafe paths, and arbitrary commands generically." "Java 21; Apache MINA SSHD command factory"
        authorizeSshGitServiceUseCase = component "Authorize SSH Git Service Use Case" "Resolves the canonical namespace path before authorizing the principal and operation against the stable repository identity." "Java 21; Reactor Mono"
        localBareSshGitProtocolAdapter = component "Local Bare SSH Git Protocol Adapter" "Runs JGit upload-pack with bounded protocol-v2 discovery of unborn HEAD and requested symbolic targets, or one-command receive-pack with fresh bare quarantine, accepted promotion, target-owned refs, and typed policy and terminal hooks. Verified protocol-v2 reads include absolute shallow depth and unshallow fetch for the authorized stable repository." "JGit; filesystem; bounded Reactor scheduler"
        nativeUploadPack = component "Native Upload-Pack" "Serves an admitted shallow hosted repository from the initial advertisement in protocol v0 or v2. Continues the original protocol-v2 conversation for a relative fetch on a complete hosted repository. Reads Git's stored boundary and closes with the bounded upload channel." "Native git upload-pack; bounded SSH upload capacity"
        quarantinedReceivePackRepository = component "Quarantined Receive-Pack Repository" "Combines isolated per-attempt objects with read-only target-object alternates and JGit target-ref authority; suppresses client atomic advertising." "JGit Repository wrapper; bare filesystem quarantine"
        sshReceivePackPolicyPort = component "Receive-Pack Policy Port" "Defines typed admission before JGit ref mutation and distinct accepted or stale terminal callbacks after verified results and post-state." "Java interface"
        governedPushAttemptPort = component "Governed Push Attempt Port" "Hands one stable-ID receive-pack attempt to application orchestration and returns its result without updating accepted refs." "Java interface; Git smart protocol streams" "Component,Planned"
      }

      codeReview = container "Code Review" "Owns pull requests, review state, mergeability, policy orchestration, and merge audit." "Java 21 bounded context; Spring Boot 4 integration" "Bounded Context" {
        pullRequestReadService = component "Pull Request Read Service" "Resolves the current authorized repository context, checks the list or individual view grant and verifies repository, commit capture and review identity. Projects viewable terminal reviews and exact title search pages." "Java 21 and Reactor Mono"
        pullRequestAggregate = component "Pull Request" "Repository-scoped review identity, supplied creation time, lifecycle transitions and eligibility for comments." "Java 21 final aggregate root"
        openPullRequestUseCase = component "Open Pull Request Use Case" "Opens a review using the exact source and target branch commits observed together, or returns a previous admitted opening." "Java 21 and Reactor Mono"
        closePullRequestUseCase = component "Close Pull Request Use Case" "Closes an exact review or confirms its existing closed state under current access." "Java 21; Reactor Mono"
        manageReviewerAccess = component "Manage Reviewer Access" "Enables or withdraws a direct catalog read grant and an individual PR assignment for an externally bound principal." "Code Review application service"
        reviewers = component "Reviewers" "Reads assignment pages and finds eligible external identities under current catalog and review management admission. Reports temporary read unavailability and applies assignment changes." "Code Review application service"
        assignedPullRequestReview = component "Assigned Pull Request Review" "Inspects the current diff and records an authenticated approval of the exact reviewed pair under live resource admission." "Code Review application service"
        manageLocalMergePermission = component "Manage Local Merge Permission" "Enables or revokes the active operator's merge permission for one repository." "Java 21 application service"
        sqlitePullRequestMergeStore = component "SQLite Pull Request Merge Store" "Owns the scoped merge grant, publication journal and merge audit in Code Review storage. Writes the recorded completion time with terminal review state, the publication completion and audit." "SQLite and bounded JDBC"
        enableLocalReviewAccess = component "Enable Local Review Access" "Grants repository review access to the current local operator on an explicit stopped-service invocation." "Java 21 and Reactor Mono"
        reviewRequirements = component "Read Review Requirements" "Resolves required evidence from the catalog kind and verified target declaration under the current review grants." "Code Review application query"
        reviewEvidence = component "Review Evidence" "Reads approval and check observations, including the viewer's current or stale approval of an exact pair. Projects the required checks the current grant admits for local reporting. Admits local reports and exact-pair approvals." "Code Review application contract"
        reviewThreads = component "Review Discussions" "Reads one rooted discussion and admits replies or resolution changes at an observed version." "Code Review application contract"
        reviewFiles = component "Recorded Review Files" "Reads numbered opening-diff windows for Unified and Split with the exact entry on each available side, locates inline comments and admits the complete recorded patch and its line totals under the current review grant." "Code Review application contract"
        relatedFileReviews = component "Related File Reviews" "Checks the selected file and local target branch, then matches bounded, viewable open review candidates against the recorded Git comparison." "Java 21; Reactor Mono"
        reviewCommits = component "Recorded Review Commits" "Reads the source-only commit window for a viewable pull request's stored opening pair." "Code Review application contract"
        submitReviewComment = component "Submit Review Comment" "Admits a keyed development browser submission under a current catalog grant and returns its recorded comment." "Java 21 and Reactor Mono"
        addCommentUseCase = component "Add Comment Use Case" "Requests one transaction that authorizes and appends the comment, and emits the receipt after commit." "Java 21 and Reactor Mono"
        executePullRequestMergeUseCase = component "Execute Pull Request Merge Use Case" "Revalidates current source/target tips, authorization, and mergeability before executing merge commit and expected-ID target CAS." "Java 21; Reactor Mono"
        finishFeatureUseCase = component "Finish Feature Use Case" "Revalidates authorization and executes merge for feature-finish workflows with configurable merge topology strategy." "Java 21; Reactor Mono" "Component,Planned"
        pullRequestRepositoryPort = component "Pull Request Repository Port" "Groups ports for bounded open, closed, merged and title search pages, viewable pages at an exact branch or commit capture, review detail, lifecycle and review-scoped comment pages." "Java interfaces and Reactor Mono"
        pullRequestReadAuthorizationPort = component "Pull Request Read Authorization Port" "Groups repository list and individual PR view, comment and close permission queries." "Java interfaces and Reactor Mono"
        reviewActivityPagePort = component "Review Activity Page Port" "Projects a bounded page of recorded openings, comments, closures and merge completions under current collection and individual review grants." "Java interface and Reactor Mono"
        sqlitePullRequestRepositoryAdapter = component "SQLite Pull Request Repository Adapter" "Stores current review rows, comments and grants. Reads terminal collection and title search cursors, matching rows and current grants in one snapshot ordered by creation time and review ID. Exact commit pages use matching recorded sources, completed merge audit and individual view grants. Records the closure time with the first closed status. Review activity combines recorded opening, comment and terminal times under the current grants in a bounded read snapshot." "Xerial SQLite JDBC on a bounded Reactor scheduler"
      }

      integrationHub = container "Integration Hub" "Owns configuration, secret references, ACL translation, signed delivery, exact result correlation, recovery, degraded-state disclosure, audit and lifecycle." "Provider-neutral bounded context" "Bounded Context,Planned,Trust Boundary"

      browserFrontend = container "Browser Frontend" "Provides a same-origin graphical SPA for namespace management, canonical repository deep links, bounded repository workspaces, and policy workflows." "React/TypeScript policy scaffold; vanilla ES modules; Vite; static assets served by Web Experience API" {
        frontendShell = component "Application Shell and Routes" "Preserves group and repository context across original application routes." "React 19.2.7; React Router 7.18.1; TypeScript 6.0.2"
        localFirstUi = component "Namespace and Repository UI" "Uses LOCAL bearer or explicit open transport; renders namespace context, bounded branch/tag selection, fixed-commit Code/history/file links, ZIP and TAR.GZ actions, and escaped README text." "Vanilla JavaScript ES modules; Vite; accessible HTML"
        branchRulesSettings = component "Repository Branch Rules Settings" "Renders exact verified branch rules and observed merged deletion availability from the admitted policy and Git inventory." "Vanilla ES modules; accessible HTML"
        localFirstBrowserPorts = component "Local-First Browser Ports" "Defines HAL discovery, LOCAL login, group and VANILLA creation, bounded navigation, and exact-commit repository-page boundaries." "TypeScript interfaces" "Component,Planned"
        repositoryPolicyUi = component "Repository Policy UI" "Renders profile identity, policy previews, and explicit loading, empty, and error states." "React 19.2.7; accessible TypeScript components"
        repositoryPolicyState = component "Repository Policy State and Contracts" "Defines immutable policy identity, selection, preview, and staleness contracts." "TypeScript 6.0.2 immutable contracts and pure functions"
        repositoryPolicyPorts = component "Repository Policy Browser Ports" "Defines injectable catalog, preview, command, and history boundaries for browser adapters." "TypeScript interfaces"
        vanillaShell = component "Vanilla SPA Shell and Bootstrap" "Bootstraps the same-origin static shell, binds canonical catalog navigation, composes routes and views, and invokes the isolated preview seam." "HTML; vanilla ES modules"
        localSignInView = component "LOCAL Browser Sign-In" "Offers the sign-in form from the same-origin HAL relation and starts the protected browser at its retained URL after exchange." "Vanilla ES module; accessible HTML"
        inMemoryBearerState = component "Process-Memory Bearer State" "Holds a caller-supplied bearer only in module memory; reload or close clears it, while server-side admission remains authoritative." "Vanilla ES module; process-memory credential state"
        // This bundled test seam is not a production authentication mechanism.
        ephemeralTestBearerBootstrap = component "Ephemeral Test-Bearer Bootstrap" "Consumes one explicitly injected test bearer before startup and scrubs the global; this seam does not authenticate users or configure LOCAL/OIDC." "Vanilla ES module; test harness boundary" "Component,Test Boundary"
        halClient = component "Vanilla HAL Client" "Uses caller-owned memory bearer by default or credential-free transport when the server shell selects explicit open access; follows same-origin HAL mutations and reads, including exact file links and the authorized file template for direct navigation." "Vanilla ES modules; browser fetch"
        routeState = component "Canonical Route Codec and Browser History" "Validates canonical hash routes including commit-pinned directory paths and commit graphs, default and pinned Analytics, cursors, the file tree, file search, raw files and selections within files, de-duplicates history events, and restores direct, reload, back, and forward destinations." "Vanilla ES modules; History API"
        router = component "Canonical Navigation Router" "Coordinates canonical group and repository navigation and checks repository identity when loading the workspace. A logged opening error can repeat the exact catalog detail at the current location. The workspace waits for current admission. Initial Code recovery uses one authorized ref snapshot commit for the files and history when the default was unavailable. The linked history and return Code routes carry the recovered commit. If ref discovery is retryable and the root is readable, Code uses its authorized tree commit for history. Standalone Commits supersedes a pending unselected Code root, and returning to Code captures a fresh default. Code document heading addresses select a source line at a captured commit through the existing document read. Markdown file outlines translate heading offsets into existing pinned Git source line links. Statistics and Languages repeat their own report relation at the selected Code location. Analytics resolves default activity through authorized refs when its location has no captured commit. Its two report relations settle and retry independently. A timed Languages read refreshes the displayed default measurement and aborts on navigation. A current read denial conceals both panels. Raw retries the exact commit and path and presents inert text. Commit diff downloads retry the active relation and verify the exact commit and parent at delivery even when the same view redraws. An explicit retry repeats a failed Code read, commit history, search, inspection or revision comparison at the current location. Comparison commit and changed-file pages keep both captured commits, the selected method, the other window and the literal path. Commit and Compare validate advertised entry links against each exact diff side and link numbered lines to ordinary files. The canonical Compare route also restores the Split layout. A settled first-page review collection failure remains available for explicit retry of the advertised relation. A denial from the current recorded review files read clears the mounted review projection. Ref search follows authorized HAL pages and validates the response before offering a captured commit. An explicit retry repeats the selected query and cursor after a typed storage or validated internal error. A stale cursor requires a fresh query. A denial clears earlier suggestions from the same source. Initial revision discovery can repeat its advertised window while keeping the captured Code tree or directory. A full hash opens the existing commit-pinned Code root route. Branches and Tags follow their authorized relations and offer Code at captured commits. After a typed storage failure or a validated internal error, an explicit retry repeats the requested inventory window with its original name filter, cursor and branch activity scope. An unexpected failure provides a copyable operator reference in that window. Branches combines name and tip-activity filters, shows bounded graph distances and offers Compare and review links for the captured commits. Tags uses the source archive relations for the captured commit and discards downloads from replaced inventory windows. Superseded results are discarded." "Vanilla ES modules"
        repositoryLoadCoordinator = component "Repository Workspace Load Coordinator" "Resolves and retries bounded namespace context by stable GroupId. Loads tree, history and current reviews for Code and retries About at its captured commit and path. An individual PR requests its detail and header refs independently. Discards superseded results." "Vanilla ES modules; Promise-based orchestration"
        repositoryOnboarding = component "Repository Onboarding Projection" "Projects an authorized SSH clone link and Git-authoritative empty state into quoted first-push commands without persistence or HTTP requests to SSH." "Vanilla ES module; pure functions"
        repositoryWidgetProjection = component "Repository Widget Projection" "Builds deeply immutable current, derived, and roadmap widgets from explicit async envelopes; rejects mismatched facts and derives only complete bounded values." "Vanilla ES module; pure functions"
        vanillaViews = component "Vanilla Group and Repository Workspace Views" "Composes group and repository pages and displays unavailable or inert planned capabilities. Code, commit history, file tree, search and file inspection show read outcomes and keyboard recovery. Analytics shows the default-branch language source beside activity at an exact commit and preserves interaction in a settled panel when the other retries. The commit graph draws bounded lanes from the authorized history window and preserves semantic parent links. A denied file-tree read clears the tree and cancels pending child reads. Review detail, the open collection, conversation, related review lists, reviewer panel, review evidence, line discussion, changed files, revision comparison, commit inspection, Code root, directory, commit history, selected file, expandable file tree, file history, blame, file search and commit search display a validated internal error reference for log correlation." "Vanilla ES modules; accessible DOM"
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
        pushActivityHandler = component "Repository Push Activity REST Handler" "Extracts repository UUID and optional cursor and presents the authorized recorded pushes." "Spring WebFlux"
        commitAuthorsHandler = component "Repository Commit Authors REST Handler" "Delegates one exact captured commit and principal to Repository Analytics." "Spring WebFlux"
        languagesHandler = component "Repository Languages REST Handler" "Extracts the principal and repository UUID and presents the dated measurement or its unavailability." "Spring WebFlux"
        reviewersHttp = component "Reviewers HTTP" "Exposes assigned reviewers, exact candidate lookup and assignment changes to the development operator." "Spring WebFlux"
        assignedReviewHttp = component "Assigned Review HTTP" "Serves the assigned review and translates the explicitly submitted revision into an approval command." "Spring WebFlux"
        pullRequestRestHandler = component "Pull Request REST Handler" "Delegates review reads and the optional development submission to Code Review. Presents scoped links and comment receipts." "Spring WebFlux"
        fileReviewRestHandler = component "File Review REST Handler" "Delegates the pinned file, target branch and continuation to Code Review and presents matches and coverage." "Spring WebFlux"
        repositoryBrowsingRestHandler = component "Repository Browsing REST Handler" "Thin WebFlux adapter for repository code-view REST routes for trees, file previews, file and archive attachments with authorized HEAD and single-range GET, commits and on-demand ref counts, reachable history and hosted file bytes. Delegates to browsing use cases and maps failures to RFC 9457 problems. Attachment HEAD failures publish the problem type and internal log reference as headers." "Java 21; Spring WebFlux functional routing"
        repositoryDefaultBranchRestHandler = component "Repository Default Branch REST Handler" "Delegates the confirmed Settings selection and projects the native Git result." "Spring WebFlux functional routing"
        repositoryFileEditRestHandler = component "Repository File Change REST Handler" "Delegates the captured first-file, create, edit, move, copy or delete command and presents the commit receipt or a typed rejection." "Spring WebFlux functional routing"
        repositoryFileUploadRestHandler = component "Repository File Upload REST Handler" "Decodes bounded binary file commands and delegates exact upload and replacement to the Git Repository application." "Spring WebFlux functional routing"
        repositoryBranchCreationRestHandler = component "Repository Branch Creation REST Handler" "Receives branch creation or a confirmed merged-branch selection and projects the Git result." "Spring WebFlux functional routing"
        repositoryRefRestHandler = component "Repository Ref REST Handler" "Delegates authorized ref and inventory reads. Maps bounded rows, continuations and available branch policy to HAL." "Spring WebFlux functional routing"
        repositoryTagAuditRestHandler = component "Repository Tag Audit REST Handler" "Extracts the stable repository ID and optional audit cursor and presents the scoped evidence." "Spring WebFlux functional routing"
        repositoryTagMutationRestHandler = component "Repository Tag Mutation REST Handler" "Extracts the tag selection and optional annotation and presents the receipt or typed failure in the development web." "Spring WebFlux functional routing"
        namespaceCatalogRestHandler = component "Namespace Catalog REST Handler" "Maps authorized repository details to Git browsing links, current review links, the browser shell and the running SSH endpoint." "Java 21; Spring WebFlux functional routing"
        readRepositoryWebDetail = component "Read Repository Web Detail" "Obtains authorized catalog detail and asks Code Review about the collection affordance for the same principal and admitted repository UUID." "Java 21; Reactor Mono"
        localAuthenticationConfiguration = component "Local Authentication Configuration" "Wires LOCAL credential exchange and stateless bearer admission." "Spring Boot configuration; Java 21"
        localCatalogConfiguration = component "Shared Local Catalog Configuration" "Shares identity custody, installation lock, Git adapters and REST handlers between LOCAL bearer and explicit open web access. Uses the exact current GroupId creation grant for HAL projection and command admission." "Spring Boot configuration; Java 21"
        languageRefreshLifecycle = component "Repository Language Refresh Lifecycle" "Owns one serial delayed refresh subscription for the LOCAL or open installation and disposes it on shutdown." "Spring Boot lifecycle; Reactor"
        openAccessConfiguration = component "Explicit Open Web Configuration" "Requires enablement and single-operator acknowledgement; resolves the current administrator without credentials and confines requests to the configured origin." "Spring Security WebFlux; bounded SQLite principal resolution"
      }

      metadataStore = container "SQLite Metadata Database" "Stores catalog, access, sibling reservations, creation WAL/idempotency, collaboration, governance audit, lifecycle, quarantine, and recovery metadata." "SQLite via synchronous Xerial JDBC; WAL-backed durable volume" "Database"

      installationKeyStore = container "Installation Signing-Key Store" "Stores one owner-only installation P-256 private and public signing-key pair for local ES256 access tokens." "Owner-only local filesystem; atomic no-symlink binary key material" "Database"

      installationLockStore = container "Installation Lock State" "Stores the owner-only lock file and live-process marker shared by LOCAL runtime and offline recovery." "Owner-only POSIX filesystem coordination files" "Database"

      oidcTrustStore = container "OIDC Issuer Trust Store" "Stores owner-only trust anchors used exclusively to authenticate the configured issuer's HTTPS discovery and JWKS endpoints." "Owner-only PKCS12 file; no-symlink validation" "Database,Owner-Only Trust Boundary"

      governanceGitStore = container "Private Governance Git Store" "Authoritative private Git store for immutable profiles, semantic hashes, and binding revisions. It has no hosted RepositoryId, catalog entry, or tenant clone endpoint." "Private local bare Git repository; JGit 7.3.0.202506031305-r; filesystem" "Database"

      repositoryTagAuditStore = container "Web Tag Mutation Audit" "Owner-only evidence for exact admitted web tag attempts and their observed outcomes. Pending entries preserve uncertainty across restart." "Local SQLite database" "Database"

      bareRepositoryStore = container "Hosted Bare-Repository Storage" "Durable stable-UUID reftable targets plus transient per-attempt bare receive-pack quarantines; target objects and refs remain JGit-owned." "Local filesystem; JGit reftable-backed bare repository" "Database"
    }

    collaborator -> magrathea.browserFrontend.frontendShell "Navigates the application shell and repository Policy experience" "Browser interaction"
    collaborator -> magrathea.webExperience "Submits browser requests through the backend presentation context" "HTTPS"
    collaborator -> gitClient "Runs clone, fetch, and push commands"
    installationOperator -> gitClient "Runs native Git for development checks, conflict resolution and verified external bundle transfers"
    installationOperator -> gitTransferRunner "Selects verified bundles, advertised SSH destinations and optional source captures"
    gitTransferRunner -> gitClient "Runs native Git to publish and verify exact remote refs" "Local process"
    gitTransferRunner -> magrathea.webExperience "Follows admitted VANILLA default branch settings for the selected stable repository" "HAL and JSON over HTTPS or development loopback HTTP"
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
    installationOperator -> magrathea.namespaceCatalog.governedRepositoryCreation "Creates the sample under the operator's current group grant" "Stopped-service sample command"
    installationOperator -> magrathea.repositoryGovernance "Publishes and verifies the sample policy and bootstrap receipt" "Stopped-service application boundary"
    installationOperator -> magrathea.gitRepository "Prepares a real contribution under the verified sample policy" "Stopped-service application boundary"
    installationOperator -> magrathea.namespaceCatalog.verifiedGovernedAdmission "Requests admission after verifying the binding and bootstrap refs" "Stopped-service sample command"
    magrathea.namespaceCatalog.verifiedGovernedAdmission -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Commits the ready repository and stable sibling reservation" "SQLite transaction"
    installationOperator -> magrathea.codeReview.manageReviewerAccess "Grants repository read or manages an individual assignment" "OS-local CLI under the installation lock"
    magrathea.codeReview.manageReviewerAccess -> magrathea.identityAccess.sqliteExternalPrincipalBindingRepository "Requires an active external principal on grant"
    magrathea.codeReview.manageReviewerAccess -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Changes a direct grant or reserves repository read before assignment"
    magrathea.codeReview.manageReviewerAccess -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Grants or withdraws an individual assignment"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.reviewersHttp "Follows the admitted reviewers resource and submits the selected principal"
    magrathea.webExperience.pullRequestRestHandler -> magrathea.codeReview.reviewers "Checks whether to advertise the Reviewers panel on this open PR"
    magrathea.webExperience.reviewersHttp -> magrathea.codeReview.reviewers "Delegates exact lookup, assignment pages and mutations under the current operator principal"
    magrathea.codeReview.reviewers -> magrathea.identityAccess.externalReviewerDirectory "Looks up labels and current external bindings"
    magrathea.codeReview.reviewers -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Holds current repository read for the operator and checks each candidate under the same admission"
    magrathea.codeReview.reviewers -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Checks the operator on the open review and reads or changes its current assignments"
    magrathea.identityAccess.externalReviewerDirectory -> magrathea.metadataStore "Reads the existing private OIDC binding store"
    apiClient -> magrathea.webExperience.assignedReviewHttp "Inspects an assigned review and approves the inspected revision" "Bearer token on the reviewer listener"
    magrathea.webExperience.assignedReviewHttp -> magrathea.codeReview.assignedPullRequestReview "Delegates the bound principal and stable review coordinates"
    magrathea.codeReview.assignedPullRequestReview -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Reserves current repository read"
    magrathea.codeReview.assignedPullRequestReview -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Requires current assignment and records an approval in the same review transaction"
    magrathea.codeReview.assignedPullRequestReview -> magrathea.gitRepository.localBareHostedRepositoryReadAdapter "Reads the current branches and compares immutable objects through Git translation"
    installationOperator -> magrathea.codeReview.manageLocalMergePermission "Requests a local merge permission change" "Stopped-service CLI"
    magrathea.codeReview.manageLocalMergePermission -> magrathea.identityAccess "Resolves the active installation operator" "Application contract"
    magrathea.codeReview.manageLocalMergePermission -> magrathea.namespaceCatalog "Holds current read access to the ready governed repository for grant" "GovernedRepositoryAdmission"
    magrathea.codeReview.manageLocalMergePermission -> magrathea.codeReview.sqlitePullRequestMergeStore "Grants or revokes one current merge permission" "Code Review permission store"
    magrathea.codeReview.sqlitePullRequestMergeStore -> magrathea.metadataStore "Updates the repository and principal permission row" "SQLite on a bounded worker"
    installationOperator -> magrathea.codeReview.enableLocalReviewAccess "Selects one repository before starting the development service" "OS-local CLI under the installation lock"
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
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.localSignInView "Offers the LOCAL form before protected routing when discovery advertises it" "In-process module call"
    magrathea.browserFrontend.localSignInView -> magrathea.webExperience.restApiRootHandler "Discovers the LOCAL credential exchange" "Same-origin HAL"
    magrathea.browserFrontend.localSignInView -> magrathea.webExperience.localCredentialExchangeHttpAdapter "Submits the entered credentials to the advertised same-origin exchange" "JSON credential exchange"
    magrathea.browserFrontend.localSignInView -> magrathea.browserFrontend.inMemoryBearerState "Keeps the issued bearer in memory and clears it on sign-out" "In-process module call"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.router "Starts canonical routing and supplies the composed render boundary" "In-process module call"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.ephemeralTestBearerBootstrap "Invokes the optional test seam before router and HAL startup" "In-process module call" {
      tags "Test Boundary"
    }
    magrathea.browserFrontend.ephemeralTestBearerBootstrap -> magrathea.browserFrontend.inMemoryBearerState "Moves one injected test bearer into memory and scrubs the global" "In-process module call" {
      tags "Test Boundary"
    }
    magrathea.browserFrontend.halClient -> magrathea.browserFrontend.inMemoryBearerState "In authenticated postures, reads the caller-owned bearer immediately before each request" "In-process module call"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.routeState "Parses, publishes, and restores canonical locations including commit, directory or file path, and line selection" "In-process module call"
    magrathea.browserFrontend.routeState -> magrathea.browserFrontend.router "Notifies one de-duplicated back, forward, or hash destination" "History events"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.repositoryLoadCoordinator "Uses repository-load sequencing and stale-result gates" "In-process module call"
    magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.halClient "Starts independent tree, history, and PR reads; then loads the project file" "In-process module call"
    magrathea.browserFrontend.repositoryLoadCoordinator -> magrathea.browserFrontend.vanillaViews "Clears old values and publishes only current envelopes as each request settles" "In-process render call"
    magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.repositoryWidgetProjection "Builds immutable widgets from current explicit result envelopes" "In-process pure function call"
    magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.iconRegistry "Creates accessible imagery for labelled controls and status widgets" "In-process DOM composition"
    magrathea.browserFrontend.iconRegistry -> magrathea.browserFrontend.iconAssetCatalog "Resolves closed semantic IDs to deployment-local assets" "Local asset URL"
    magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.iconAssetCatalog "References local brand imagery and provenance metadata" "Static asset URL"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "Follows the advertised reads for repository workspaces and submits advertised create-* actions" "In-process module call"
    magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "Dispatches canonical group, section, detail, and loading state" "In-process module call"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.sameOriginApplicationHttpAdapter "Requests same-origin HAL listings and submits create-* affordances" "HTTPS; HAL+JSON; Authorization: Bearer"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryBrowsingRestHandler "Requests repository code-view tree, commits, and file representations" "HTTPS; HAL+JSON; Authorization: Bearer"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.namespaceCatalogRestHandler "Requests group and repository listing and detail representations, including the authorized browser shell for share links" "HTTPS; HAL+JSON; Authorization: Bearer"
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
    magrathea.webExperience -> magrathea.repositoryAnalytics "Requests the current default-branch distribution" "In-process application contract"
    magrathea.repositoryAnalytics -> magrathea.gitRepository "Reads a bounded inventory after current repository authorization" "In-process application contract"
    magrathea.webExperience -> magrathea.namespaceCatalog "Uses hierarchy, canonical repository routes, and catalog lifecycle use cases" "In-process application port"
    magrathea.webExperience -> magrathea.repositoryGovernance "For governed repositories, lists profiles, previews policy, and inspects history" "In-process application port"
    magrathea.webExperience -> magrathea.codeReview "Uses pull request, discussion, review, and merge use cases" "In-process application port"
    magrathea.webExperience -> magrathea.codeReview.openPullRequestUseCase "Submits a keyed review opening in the development web" "In-process application port"
    magrathea.webExperience.pullRequestRestHandler -> magrathea.codeReview.openPullRequestUseCase "Delegates opening under the authenticated principal" "Reactor Mono"
    magrathea.webExperience -> magrathea.codeReview.closePullRequestUseCase "Offers and submits the scoped close action in the development web" "In-process application port"
    magrathea.webExperience.pullRequestRestHandler -> magrathea.codeReview.closePullRequestUseCase "Delegates close availability and command under the authenticated principal" "Reactor Mono"
    magrathea.codeReview.enableLocalReviewAccess -> magrathea.identityAccess "Resolves the active operator from the installation" "Local administrator resolution"
    magrathea.codeReview.enableLocalReviewAccess -> magrathea.namespaceCatalog "Reserves current repository access for the operator" "RepositoryReadAdmission"
    magrathea.codeReview.enableLocalReviewAccess -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Enables the existing grant for this repository and operator" "Bounded storage call"
    magrathea.codeReview.reviewEvidence -> magrathea.codeReview.reviewRequirements "Requests the applicable target requirements"
    magrathea.codeReview.reviewRequirements -> magrathea.codeReview.pullRequestReadService "Checks current individual review access and repository kind"
    magrathea.codeReview.reviewRequirements -> magrathea.repositoryGovernance "Reads one verified binding and profile only for a governed repository" "Read-only application contract"
    magrathea.codeReview.reviewRequirements -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads the current merge grant, matching approvals and required check outcomes in one review snapshot"
    magrathea.codeReview.reviewRequirements -> magrathea.gitRepository "Previews a merge commit for the observed pair on the Git worker after repository admission releases" "Read-only application contract"
    magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Reads evidence, retries the selected evidence cursor after temporary contention or approves the displayed commits" "Reactor Mono"
    installationOperator -> magrathea.codeReview.reviewEvidence "Reports a named result for a tested commit" "OS-local CLI under the installation lock"
    magrathea.codeReview.reviewEvidence -> magrathea.namespaceCatalog "Reserves current repository read access" "RepositoryReadAdmission"
    magrathea.codeReview.reviewEvidence -> magrathea.gitRepository "Observes the review source and target together" "Hosted branch pair"
    magrathea.codeReview.reviewEvidence -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads or updates repository-scoped approval and check rows under the review grants" "Bounded SQLite transaction"
    magrathea.webExperience -> magrathea.codeReview.reviewThreads "Reads or updates a recorded line discussion and retries its exact reply cursor after temporary contention" "Reactor Mono"
    magrathea.codeReview.reviewThreads -> magrathea.namespaceCatalog "Reserves repository read access for the current operator" "RepositoryReadAdmission"
    magrathea.codeReview.reviewThreads -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Loads the scoped root and commits the admitted version and exact result" "Bounded SQLite transaction"
    magrathea.webExperience -> magrathea.codeReview.reviewFiles "Reads a selected file page, locates an admitted recorded comment or reads the recorded patch or its line totals" "Reactor Mono"
    magrathea.codeReview.reviewFiles -> magrathea.namespaceCatalog "Reserves the current repository-read grant" "RepositoryReadAdmission"
    magrathea.webExperience.fileReviewRestHandler -> magrathea.codeReview.relatedFileReviews "Delegates an authorized file review query" "Reactor Mono"
    magrathea.codeReview.relatedFileReviews -> magrathea.namespaceCatalog "Reserves the current catalog READ grant" "RepositoryReadAdmission"
    magrathea.codeReview.relatedFileReviews -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads open target-branch candidates, grants and cursor anchor in one SQLite snapshot" "Bounded local storage call"
    magrathea.codeReview.relatedFileReviews -> magrathea.gitRepository.localBareHostedRepositoryReadAdapter "Checks exact Git paths on the recorded comparison through the bootstrap translation" "HostedFileReviewChanges"
    magrathea.codeReview.reviewFiles -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads the admitted review and the opening commits or comments scoped to the selected files" "Bounded local storage call"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Checks the recorded merge-base comparison through the review diff translator" "HostedCommitComparison"
    magrathea.webExperience -> magrathea.codeReview.reviewCommits "Reads one authorized opening commit window" "Reactor Mono"
    magrathea.codeReview.reviewCommits -> magrathea.namespaceCatalog "Reserves current repository read access" "RepositoryReadAdmission"
    magrathea.codeReview.reviewCommits -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads the individual view grant and stored opening pair" "Bounded SQLite read"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Reads the bounded source-only reachability window through the review commit translator" "HostedCommitRange"
    magrathea.webExperience -> magrathea.codeReview.submitReviewComment "Submits a comment for the current development operator" "In-process application port"
    magrathea.codeReview.submitReviewComment -> magrathea.namespaceCatalog "Reserves the current repository-read grant through the local write" "RepositoryReadAdmission"
    magrathea.codeReview.submitReviewComment -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Appends or replays the keyed comment under the catalog reservation" "Bounded local storage call"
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
    magrathea.browserFrontend.halClient -> magrathea.webExperience.languagesHandler "Follows the advertised repository languages relation" "Same-origin HTTP, JSON"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.pushActivityHandler "Follows the advertised recorded push activity and its current page" "Same-origin HTTP, JSON"
    magrathea.webExperience.pushActivityHandler -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Delegates the principal, repository and cursor for current READ admission" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.gitRepository.repositoryPushActivity "Reads a bounded UUID-scoped activity page" "Reactor Mono"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.sshPushActivityRecorder "Supplies the verified accepted one-ref completion" "Completion port"
    magrathea.sshTransport.sshPushActivityRecorder -> magrathea.gitRepository.repositoryPushActivity "Records the branch or tag and exact previous and resulting objects" "SQLite projection insert"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.commitAuthorsHandler "Reads the authorized author report and weekly activity at one exact commit" "Same-origin HTTP, JSON"
    magrathea.webExperience.commitAuthorsHandler -> magrathea.repositoryAnalytics.commitAuthorAnalytics "Requests the dated author window" "Reactor Mono"
    magrathea.repositoryAnalytics.commitAuthorAnalytics -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Requests native shortlog and committer dates at one authorized commit" "Reactor Mono"
    magrathea.webExperience.languagesHandler -> magrathea.repositoryAnalytics.languageAnalytics "Requests a dated measurement" "Reactor Mono"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.webExperience.languageRefreshLifecycle "Installs the serial background cycle" "Spring Boot composition"
    magrathea.webExperience.languageRefreshLifecycle -> magrathea.repositoryAnalytics.languageAnalytics "Refreshes recently read language measurements" "Reactor Mono"
    magrathea.repositoryAnalytics.languageAnalytics -> magrathea.repositoryAnalytics.languageObservations "Rotates watched sources and matches authorized measurements" "In-process Java"
    magrathea.repositoryAnalytics.languageAnalytics -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Reads authorized default selections and bounded captured inventories" "Reactor Mono"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.pullRequestRestHandler "Follows authorized review activity, review and conversation links and retries the selected cursor on a typed temporary failure" "HAL and Problem JSON"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.webExperience.pullRequestRestHandler "Wires review activity, collection, branch, commit, detail and conversation routes to Code Review" "Spring Boot configuration"
    magrathea.webExperience.pullRequestRestHandler -> magrathea.codeReview.submitReviewComment "Submits the authenticated command and presents the receipt" "Reactor Mono"
    magrathea.webExperience.pullRequestRestHandler -> magrathea.codeReview.pullRequestReadService "Delegates the principal, stable repository UUID and applicable branch capture, commit OID, cursor or review ID. Maps temporary failures of open, closed and related review collections." "Reactor Mono"
    magrathea.codeReview.pullRequestReadService -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves the authorized repository context through the bootstrap translation" "Reactor Mono"
    magrathea.codeReview.pullRequestReadService -> magrathea.codeReview.pullRequestRepositoryPort "Loads bounded open or viewable terminal reviews, matching titles under the selected lifecycle, viewable branch or exact commit associations, exact review details or comments after admission" "Reactor Mono"
    magrathea.codeReview.pullRequestReadService -> magrathea.codeReview.pullRequestReadAuthorizationPort "Checks the current list or individual view grant" "Reactor Mono"
    magrathea.codeReview.pullRequestReadService -> magrathea.codeReview.reviewActivityPagePort "Reads activity after current repository and collection admission" "Reactor Mono"
    magrathea.codeReview.reviewActivityPagePort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Checks the anchor and reads recorded review activity under current collection and individual grants in one bounded snapshot" "SQLite read"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Production LOCAL/open read delegation by principal and stable UUID, including abbreviated commit lookup and exact commit attachments" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves current authorized context through the existing context ACL" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.namespaceCatalog "Rechecks current stable-ID read permission before every hosted operation" "Reactor Mono; current-read ACL"
    magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.gitRepository.hostedRepositoryReadPort "Reads bounded Git data only after current allowance" "Reactor Mono"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryRefRestHandler "Follows the advertised ref, branch and tag inventory relations" "Same-origin HTTP, HAL JSON"
    magrathea.browserFrontend.branchRulesSettings -> magrathea.browserFrontend.router "Uses the current repository and bounded branch window" "View projection"
    magrathea.webExperience.repositoryRefRestHandler -> magrathea.gitRepository.stableRepositoryRefDiscovery "Delegates the principal, UUID, ref window, branch integration and tag order" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryRefDiscovery -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves admitted UUID and response path through the catalog ACL" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryRefDiscovery -> magrathea.gitRepository.hostedRepositoryReadPort "Captures the authorized bounded local branch and tag inventory" "Reactor Mono"
    magrathea.gitRepository.stableRepositoryRefDiscovery -> magrathea.repositoryGovernance.readRefProtection "Requests rules for the admitted principal, stable UUID and exact branch or tag window through the bootstrap ACL" "Reactor Mono"
    magrathea.repositoryGovernance.readRefProtection -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves the current read-authorized policy mode through its catalog ACL" "Reactor Mono"
    magrathea.repositoryGovernance.readRefProtection -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Reads one pinned current binding and profile" "Reactive port"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Wires production stable-ID browsing with existing context and read ACLs" "Spring Boot configuration"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.sshTransport.productionSshGitServer "Supplies running listener clone URI projection to authorized detail rendering" "In-process URI mapping"
    magrathea.browserFrontend.vanillaViews -> magrathea.browserFrontend.repositoryOnboarding "Renders Code and first-push instructions from current authorized facts" "In-process pure function call"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.webExperience.problemBuilder "Maps typed browsing failures to RFC 9457 problems" "In-process Java call"
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.webExperience.localBearerAdmissionBoundary "Routes the three browsing routes through authenticated() LOCAL admission" "Spring Security WebFlux"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.namespaceCatalog.namespaceCatalogService "Delegates group and repository catalog requests with bounded group-scoped continuation" "Reactor Mono"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.webExperience.readRepositoryWebDetail "Delegates repository detail and renders the returned navigation affordances" "Reactor Mono"
    magrathea.webExperience.readRepositoryWebDetail -> magrathea.namespaceCatalog.namespaceCatalogService "Resolves the stable ID and obtains current authorized detail" "Reactor Mono"
    magrathea.webExperience.readRepositoryWebDetail -> magrathea.codeReview.pullRequestReadService "Checks current review collection navigation after catalog admission" "Reactor Mono"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.webExperience.repositoryBrowsingRestHandler "Advertises authorized code-tree and commits relations" "HAL link templates"
    magrathea.webExperience.namespaceCatalogRestHandler -> magrathea.webExperience.localBearerAdmissionBoundary "Routes catalog listing and mutations through authenticated() LOCAL admission" "Spring Security WebFlux"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.webExperience.repositoryBrowsingRestHandler "Wires the REST browsing routes and their authenticated() admission" "Spring Boot configuration"
    magrathea.webExperience.localCatalogConfiguration -> magrathea.webExperience.namespaceCatalogRestHandler "Wires the namespace-catalog REST routes and their authenticated() admission" "Spring Boot configuration"
    magrathea.webExperience.openAccessConfiguration -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "Resolves the current singleton administrator without credentials" "Bounded Reactor Mono"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryDefaultBranchRestHandler "Confirms the exact admitted default branch selection" "JSON over HTTP"
    magrathea.webExperience.repositoryDefaultBranchRestHandler -> magrathea.gitRepository.repositoryDefaultBranch "Delegates the captured current and target ref conditions" "Reactor Mono"
    magrathea.webExperience.repositoryRefRestHandler -> magrathea.gitRepository.repositoryDefaultBranch "Checks current VANILLA default branch availability" "Reactor Mono"
    magrathea.gitRepository.repositoryDefaultBranch -> magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission "Reserves current VANILLA access through the Bootstrap translation" "Application contract"
    magrathea.gitRepository.repositoryDefaultBranch -> magrathea.gitRepository.localBareDefaultBranch "Redirects the symbolic default for the exact selection" "Hosted Git port"
    magrathea.gitRepository.localBareDefaultBranch -> magrathea.gitRepository.hostedReftableWriter "Compares both ref conditions and symbolic HEAD in one batch" "JGit"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryBranchCreationRestHandler "Follows the admitted Branches command" "JSON over HTTP"
    magrathea.webExperience.repositoryRefRestHandler -> magrathea.gitRepository.repositoryBranchCreation "Projects admitted branch command controls" "Application contract"
    magrathea.webExperience.repositoryBranchCreationRestHandler -> magrathea.gitRepository.repositoryBranchCreation "Delegates an exact branch start selection" "Reactor Mono"
    magrathea.webExperience.repositoryBranchCreationRestHandler -> magrathea.gitRepository.repositoryBranchDeletion "Delegates a confirmed branch tip and default selection" "Reactor Mono"
    magrathea.gitRepository.repositoryBranchDeletion -> magrathea.gitRepository.developmentBranchAdmission "Admits the exact merged-branch deletion" "Application contract"
    magrathea.gitRepository.developmentBranchAdmission -> magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission "Holds current VANILLA READ and direct PUSH through publication" "Application contract"
    magrathea.gitRepository.developmentBranchAdmission -> magrathea.namespaceCatalog.governedRepositoryWriteAdmission "Reserves current access and governed readiness" "Application contract"
    magrathea.gitRepository.developmentBranchAdmission -> magrathea.repositoryGovernance.governedBranchPolicy "Evaluates the exact destination and every affected path against one verified profile" "Application contract"
    magrathea.repositoryGovernance.governedBranchPolicy -> magrathea.governanceGitStore "Reads the verified binding and immutable published profile" "Private Git"
    magrathea.gitRepository.developmentBranchAdmission -> magrathea.governanceGitStore "Holds the current binding and profile through Git publication" "Private Git authority guard"
    magrathea.gitRepository.repositoryBranchDeletion -> magrathea.gitRepository.localBareHostedBranchDeletion "Deletes the exact branch after proving current integration" "Hosted Git port"
    magrathea.gitRepository.localBareHostedBranchDeletion -> magrathea.gitRepository.hostedReftableWriter "Atomically compares both tips and symbolic HEAD while deleting the branch" "JGit"
    magrathea.gitRepository.repositoryBranchCreation -> magrathea.gitRepository.developmentBranchAdmission "Reads admitted names and admits the exact creation" "Application contract"
    magrathea.gitRepository.repositoryBranchCreation -> magrathea.gitRepository.recordBranchMutation "Records the planned exact creation and observed outcome" "Application collaboration"
    magrathea.gitRepository.repositoryBranchDeletion -> magrathea.gitRepository.recordBranchMutation "Records the confirmed selection and observed outcome" "Application collaboration"
    magrathea.gitRepository.recordBranchMutation -> magrathea.gitRepository.sqliteRepositoryBranchAudit "Commits the attempt and later observation" "Audit-evidence port"
    magrathea.gitRepository.recoverBranchAudit -> magrathea.gitRepository.sqliteRepositoryBranchAudit "Reads pending windows and compares the exact row before confirming" "Audit-evidence port"
    magrathea.gitRepository.recoverBranchAudit -> magrathea.gitRepository.branchPublicationEvidence "Proves the exact historical ref effect" "Publication evidence port"
    magrathea.gitRepository.repositoryBranchCreation -> magrathea.gitRepository.localBareHostedBranchCreation "Creates an absent branch at the selected commit" "Hosted Git port"
    magrathea.gitRepository.localBareHostedBranchCreation -> magrathea.gitRepository.hostedReftableWriter "Publishes one expected-absent branch" "JGit"
    magrathea.gitRepository.localBareHostedTagMutationAdapter -> magrathea.gitRepository.hostedReftableWriter "Publishes an expected-absent or expected-old tag update" "JGit"
    magrathea.gitRepository.hostedReftableWriter -> magrathea.bareRepositoryStore "Opens authorized managed storage and conditionally updates one ref" "JGit/filesystem on bounded scheduler"
    magrathea.gitRepository.branchPublicationEvidence -> magrathea.bareRepositoryStore "Reads the hosted ref's reflog without mutating Git" "Read-only JGit"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryTagMutationRestHandler "Follows the advertised same-origin tag mutation" "JSON over HTTP"
    magrathea.webExperience.repositoryTagMutationRestHandler -> magrathea.gitRepository.repositoryTagMutations "Delegates the stable repository, requesting principal and exact selection" "Reactor Mono"
    magrathea.webExperience.repositoryRefRestHandler -> magrathea.gitRepository.repositoryTagMutations "Checks whether to advertise the development command" "Reactor Mono"
    magrathea.gitRepository.repositoryTagMutations -> magrathea.gitRepository.governedTagAdmission "Admits an exact governed ref mutation" "Application contract"
    magrathea.gitRepository.governedTagAdmission -> magrathea.namespaceCatalog.governedRepositoryWriteAdmission "Reserves current access and governed readiness" "Application contract"
    magrathea.namespaceCatalog.governedRepositoryWriteAdmission -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Reserves current catalog grants and state" "SQLite"
    magrathea.gitRepository.governedTagAdmission -> magrathea.repositoryGovernance.governedTagPolicy "Evaluates the exact tag against the verified current profile" "Application contract"
    magrathea.repositoryGovernance.governedTagPolicy -> magrathea.governanceGitStore "Reads the verified binding and immutable published profile" "Private Git"
    magrathea.gitRepository.governedTagAdmission -> magrathea.governanceGitStore "Holds the current binding and profile through Git publication" "Private Git authority guard"
    magrathea.gitRepository.repositoryTagMutations -> magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission "Holds current authorization through the Bootstrap translation" "Application contract"
    magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Keeps repository state and grants reserved through the admitted effect" "SQLite"
    magrathea.gitRepository.repositoryTagMutations -> magrathea.gitRepository.localBareHostedTagMutationAdapter "Publishes a single expected-absent creation or expected-old deletion" "JGit atomic reftable update"
    magrathea.gitRepository.repositoryTagMutations -> magrathea.gitRepository.sqliteRepositoryTagAudit "Records the exact intent before publication and the observed outcome after" "Audit evidence port"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryTagAuditRestHandler "Follows the admitted same-origin tag audit template" "JSON over HTTP"
    magrathea.webExperience.repositoryTagAuditRestHandler -> magrathea.gitRepository.readRepositoryTagAudit "Delegates the stable repository, principal and optional attempt cursor" "Reactor Mono"
    magrathea.gitRepository.readRepositoryTagAudit -> magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission "Reserves current repository access on the bounded worker" "Application contract"
    magrathea.gitRepository.readRepositoryTagAudit -> magrathea.gitRepository.sqliteRepositoryTagAudit "Reads only the exact repository window from the audit evidence" "Audit read port"
    magrathea.gitRepository.sqliteRepositoryTagAudit -> magrathea.repositoryTagAuditStore "Commits attempt and optional binding provenance, then terminal evidence, and reads one audit window from a snapshot" "SQLite"
    magrathea.gitRepository.localBareHostedTagMutationAdapter -> magrathea.bareRepositoryStore "Checks the exact object selection, stores an annotation when requested, and conditionally changes one Git tag ref" "JGit/filesystem on bounded scheduler"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.openAccessConfiguration "Uses credential-free same-origin requests only when the served shell selects open access" "HTTP on loopback; no browser credential storage"
    magrathea.webExperience.localAuthenticationConfiguration -> magrathea.webExperience.localBearerAdmissionBoundary "Wires the stateless LOCAL resource-server filter chain" "Spring Security WebFlux"

    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.publicKeySshSessionAuthentication "Requires the accepted public-key principal from the SSH session" "Apache MINA SSHD session attribute"
    magrathea.sshTransport.publicKeySshSessionAuthentication -> magrathea.identityAccess "Resolves an accepted non-revoked key to a principal" "Reactive identity repository port"
    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.authorizeSshGitServiceUseCase "Delegates a strictly parsed canonical service request" "Reactor Mono"
    magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.namespaceCatalog "Resolves canonical namespace path to stable repository identity" "Reactive resolver port"
    magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.identityAccess "Authorizes principal and operation using stable repository identity" "Reactive authorization port"
    magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.localBareSshGitProtocolAdapter "Runs only the authorized service with principal and stable identity" "Reactive protocol port and SSH streams"
    magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.nativeUploadPack "Serves an admitted shallow repository or resumes an admitted relative fetch" "Git protocol v0 or v2"
    magrathea.sshTransport.nativeUploadPack -> magrathea.bareRepositoryStore "Reads the admitted repository graph and any stored shallow boundary" "Native git upload-pack"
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
    installationOperator -> magrathea.identityAccess.localSshKeyEnrollment "Enrolls an OpenSSH public key while the service is stopped, directly or through the explicit loopback development launcher" "Packaged CLI"
    magrathea.identityAccess.localSshKeyEnrollment -> magrathea.identityAccess.sqliteLocalCredentialExchangeRepository "Resolves the current singleton LOCAL administrator UUID" "Identity application port"
    magrathea.identityAccess.localSshKeyEnrollment -> magrathea.metadataStore "Commits an exact current SSH key binding or replays the existing one" "SQLite"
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
    installationOperator -> magrathea.identityAccess.manageExternalPrincipalBinding "Manages an exact external identity" "OS-local CLI"
    magrathea.identityAccess.manageExternalPrincipalBinding -> magrathea.identityAccess.sqliteExternalBindingAdministration "Enables or disables one binding through the write port"
    magrathea.identityAccess.sqliteExternalBindingAdministration -> magrathea.identityAccess.ownerOnlyInstallationLock "Requires the held installation lock"
    magrathea.identityAccess.sqliteExternalBindingAdministration -> magrathea.metadataStore "Maintains current OIDC binding state" "Owner-only SQLite"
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
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.securityModeValidator "Validates exact mode and the supplied inactive-mode configuration indicator before web listener start" "In-process Java call"
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.listenerTransportValidator "Validates listener address, TLS protocol, and TLS file material before web listener start" "In-process Java call"
    magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.oidcPreBindValidator "Checks OIDC URI, audience, and host configuration when enabled; no metadata/JWKS fetch" "In-process Java call"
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
    installationOperator -> magrathea.namespaceCatalog.catalogInspectionCommand "Inspects historical sibling reservations before starting the service" "OS-local CLI"
    magrathea.namespaceCatalog.catalogInspectionCommand -> magrathea.namespaceCatalog.sqliteSiblingReservationInspection "Requests one bounded report under the installation lock" "SiblingReservationInspection application contract"
    magrathea.namespaceCatalog.sqliteSiblingReservationInspection -> magrathea.metadataStore "Reads matching catalog records and reservation keys within one snapshot" "Read-only SQLite URI"
    installationOperator -> magrathea.namespaceCatalog.catalogReservationReleaseCommand "Selects one historical compatibility reservation while the runtime is stopped" "OS-local CLI"
    magrathea.namespaceCatalog.catalogReservationReleaseCommand -> magrathea.namespaceCatalog.sqliteSiblingReservationRelease "Submits the exact compatibility key under the installation lock" "SiblingReservationRelease application contract"
    magrathea.namespaceCatalog.sqliteSiblingReservationRelease -> magrathea.metadataStore "Checks current claims and commits at most one deletion in one transaction" "SQLite immediate writer transaction"
    installationOperator -> magrathea.namespaceCatalog.catalogGroupGrantMigrationCommand "Converts admitted Group grants on a stopped installation copy" "OS-local CLI"
    magrathea.namespaceCatalog.catalogGroupGrantMigrationCommand -> magrathea.namespaceCatalog.sqliteGroupGrantMigration "Runs the existing authority migration under the installation lock" "CurrentGroupPermissionGrantMigration application contract"
    magrathea.namespaceCatalog.sqliteGroupGrantMigration -> magrathea.metadataStore "Preserves exact permission tuples under their previously allocated stable GroupId" "SQLite transaction"
    installationOperator -> magrathea.namespaceCatalog.catalogLegacyGroupMigrationCommand "Runs the path-only Group migration against the stopped installation copy" "OS-local CLI"
    magrathea.namespaceCatalog.catalogLegacyGroupMigrationCommand -> magrathea.namespaceCatalog.sqliteLegacyGroupMigration "Delegates the migration under the installation lock" "LegacyGroupMigration application contract"
    magrathea.namespaceCatalog.sqliteLegacyGroupMigration -> magrathea.metadataStore "Assigns exact Group identities and preserves their grants and sibling ownership" "SQLite transaction"
    installationOperator -> magrathea.namespaceCatalog.catalogLegacyRepositoryAdmissionCommand "Selects one known historical UUID on the stopped copy" "OS-local CLI"
    magrathea.namespaceCatalog.catalogLegacyRepositoryAdmissionCommand -> magrathea.namespaceCatalog.admitVerifiedLegacyRepository "Delegates verification and admission under the installation lock" "Reactive application contract"
    magrathea.namespaceCatalog.admitVerifiedLegacyRepository -> magrathea.namespaceCatalog.sqliteLegacyRepositoryMigration "Inspects retained kind evidence and commits the exact verified candidate" "Reactor Mono"
    magrathea.namespaceCatalog.admitVerifiedLegacyRepository -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "Verifies native hosted Git by UUID through the stopped admission translation" "Bounded native Git"
    magrathea.namespaceCatalog.admitVerifiedLegacyRepository -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Verifies the pinned private policy or confirms absence of a contradictory binding" "Private authority contracts"
    magrathea.namespaceCatalog.sqliteLegacyRepositoryMigration -> magrathea.metadataStore "Stores independent historical readiness and stable sibling ownership" "SQLite transaction"
    installationOperator -> magrathea.namespaceCatalog.catalogLegacyRepositoryInventoryCommand "Inspects a bounded page of historical UUIDs on the stopped copy" "OS-local CLI"
    installationOperator -> magrathea.gitRepository.gitImportInventoryCommand "Inspects one explicitly staged Git bundle before import" "OS-local CLI"
    installationOperator -> magrathea.gitRepository.gitImportSourceCaptureCommand "Captures one explicitly selected local Git repository into a new verified bundle" "OS-local CLI"
    magrathea.gitRepository.gitImportSourceCaptureCommand -> magrathea.gitRepository.nativeGitBundleSourceCapture "Submits the exact source and chosen output paths" "GitBundleSourceCapture application port"
    magrathea.gitRepository.nativeGitBundleSourceCapture -> magrathea.gitRepository.nativeGitBundleInspection "Verifies the private staged bundle before publication" "Bounded native Git"
    magrathea.gitRepository.gitImportInventoryCommand -> magrathea.gitRepository.nativeGitBundleInspection "Projects the exact native bundle inventory" "Reactive application query"
    installationOperator -> magrathea.gitRepository.gitImportBundleVerificationCommand "Verifies a staged bundle on the selected scratch filesystem" "OS-local CLI"
    magrathea.gitRepository.gitImportBundleVerificationCommand -> magrathea.gitRepository.nativeGitBundleInspection "Requests complete native Git payload checks and exact source digest" "Reactive application query"
    installationOperator -> magrathea.gitRepository.gitImportTransferPlanCommand "Plans missing VANILLA refs from an explicit native destination capture" "OS-local CLI"
    magrathea.gitRepository.gitImportTransferPlanCommand -> magrathea.gitRepository.gitBundleTransferPlanning "Submits the selected digest, bundle and bounded native destination rows" "Reactive application query"
    magrathea.gitRepository.gitBundleTransferPlanning -> magrathea.gitRepository.nativeGitBundleInspection "Verifies the exact staged data before comparing refs" "GitBundleInspection application query"
    magrathea.namespaceCatalog.catalogLegacyRepositoryInventoryCommand -> magrathea.namespaceCatalog.inventoryLegacyRepositories "Delegates one page under the installation lock" "Reactive application contract"
    magrathea.namespaceCatalog.inventoryLegacyRepositories -> magrathea.namespaceCatalog.sqliteLegacyRepositoryMigration "Lists legacy UUIDs and validates retained admission evidence" "Read-only SQLite URI"
    magrathea.namespaceCatalog.inventoryLegacyRepositories -> magrathea.gitRepository.localBareHostedRepositoryProvisioningAdapter "Verifies native hosted Git by UUID through the stopped admission translation" "Bounded native Git"
    magrathea.namespaceCatalog.inventoryLegacyRepositories -> magrathea.repositoryGovernance.localGitGovernanceStoreAdapter "Verifies the pinned binding or its required absence" "Private authority contracts"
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
    magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.gitRepository.repositoryFileEdit "Projects admitted file actions from an exact directory or file read" "Reactor Mono"
    magrathea.webExperience.repositoryRefRestHandler -> magrathea.gitRepository.repositoryFileEdit "Projects the first-file relation from complete authorized ref discovery" "Reactor Mono"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryFileEditRestHandler "Submits one captured file change" "JSON over HTTP"
    magrathea.webExperience.repositoryFileEditRestHandler -> magrathea.gitRepository.repositoryFileEdit "Delegates the captured repository, branch, commit and literal paths" "Reactor Mono"
    magrathea.webExperience.repositoryFileUploadRestHandler -> magrathea.gitRepository.repositoryFileEdit "Delegates the exact path, bounded bytes and captured native branch selection" "Reactor Mono"
    magrathea.browserFrontend.halClient -> magrathea.webExperience.repositoryFileUploadRestHandler "Submits one local file under the advertised upload or replacement relation" "Bounded JSON over HTTP"
    magrathea.gitRepository.repositoryFileEdit -> magrathea.gitRepository.developmentBranchAdmission "Reserves Catalog access and one verified decision for every affected GOVERNED path through publication" "Application contract"
    magrathea.gitRepository.repositoryFileEdit -> magrathea.gitRepository.localBareHostedRepositoryReadAdapter "Observes bounded live branch tips at the selected commit and symbolic default" "Bounded hosted read"
    magrathea.gitRepository.repositoryFileEdit -> magrathea.gitRepository.localBareWebFileEdit "Creates and conditionally publishes the root or single-parent file commit" "Hosted Git port"
    magrathea.gitRepository.repositoryFileEdit -> magrathea.gitRepository.recordFileMutation "Records the prepared paths, ref transition and reserved policy" "Application service"
    magrathea.gitRepository.recordFileMutation -> magrathea.gitRepository.sqliteRepositoryFileAudit "Persists the attempt before the ref write and the outcome after it" "Audit-evidence port"
    magrathea.gitRepository.recoverBranchAudit -> magrathea.gitRepository.sqliteRepositoryFileAudit "Reconciles bounded pending file observations" "Audit-evidence port"
    magrathea.gitRepository.localBareWebFileEdit -> magrathea.gitRepository.hostedReftableWriter "Compares the exact destination tip or ref absence and the applicable default or source guard" "JGit"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.namespaceCatalog.governanceAuthorityPorts "Implements installed-profile and binding-revision authority" "Reactive port; JGit on bounded scheduler"
    magrathea.codeReview -> magrathea.metadataStore "Uses behavior-focused pull-request command and query adapters" "SQLite/JDBC on bounded scheduler"
    magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Requests an admitted opening or exact replay" "Reactor Mono"
    magrathea.codeReview.openPullRequestUseCase -> magrathea.namespaceCatalog "Reserves current access to the selected repository" "RepositoryReadAdmission"
    magrathea.codeReview.openPullRequestUseCase -> magrathea.gitRepository "Observes two direct branch commit IDs from one reftable generation" "HostedBranchObservation"
    magrathea.codeReview.closePullRequestUseCase -> magrathea.namespaceCatalog "Reserves current repository access through the bootstrap translation" "RepositoryReadAdmission"
    magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Requests an authorized close or confirms the same closed state" "Reactor Mono"
    magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Checks availability for the review detail affordance" "Reactor Mono"
    magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestAggregate "Opens the identified review at the supplied time" "Java"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestAggregate "Restores current lifecycle and applies the dated closure or checks comment eligibility under the write reservation" "Java"
    magrathea.codeReview.addCommentUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Requests one authorized comment append" "Reactor Mono"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Reads current PR, approval, check, and permission state" "Reactor Mono"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Reauthorizes merge permission at execution" "Reactor Mono"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.namespaceCatalog "Resolves stable source and target repository identities" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "Reads current source/target tips and requests expected-ID ref update" "In-process application port"
    magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance "Requests mutation decision from current review, actor, binding, and ref facts" "In-process application port"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestRepositoryPort "Implements current lifecycle storage, open pages, individual VIEW filtering on branch pages and exact review reads" "Reactive port"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestReadAuthorizationPort "Implements repository list and individual view and close permission queries" "Reactive port"
    magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "Stores review state, comments and operation-specific list, view and close grants" "SQLite/JDBC on bounded scheduler"
    magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Loads current review rows and bounded review pages with their source or merge evidence" "Reactive port"
    magrathea.codeReview.pullRequestReadAuthorizationPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Reads the stored operation-specific grant" "Reactive port"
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
          liveRepositoryAnalytics = containerInstance magrathea.repositoryAnalytics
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
      include magrathea.repositoryAnalytics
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

    component magrathea.browserFrontend "RepositoryAnalyticsWorkspace" {
      title "C3 Browser workspace for Repository Analytics"
      include magrathea.browserFrontend.routeState
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.vanillaViews
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.languagesHandler
      include magrathea.webExperience.commitAuthorsHandler
      autoLayout lr
    }

    component magrathea.repositoryAnalytics "RepositoryCommitAuthors" {
      title "C3 Repository Analytics for commit authors and weekly activity"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.commitAuthorsHandler
      include magrathea.repositoryAnalytics.commitAuthorAnalytics
      include magrathea.gitRepository.stableRepositoryBrowsingUseCases
      autoLayout lr
    }

    component magrathea.repositoryAnalytics "RepositoryLanguageAnalytics" {
      title "C3 Repository Analytics: Default branch languages"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.languageRefreshLifecycle
      include magrathea.repositoryAnalytics.languageObservations
      include magrathea.webExperience.languagesHandler
      include magrathea.repositoryAnalytics.languageAnalytics
      include magrathea.gitRepository.stableRepositoryBrowsingUseCases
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
      include installationOperator
      include magrathea.identityAccess.manageExternalPrincipalBinding
      include magrathea.identityAccess.sqliteExternalBindingAdministration
      include magrathea.identityAccess.ownerOnlyInstallationLock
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
      include magrathea.webExperience.pullRequestRestHandler
      include magrathea.codeReview.pullRequestReadService
      include magrathea.webExperience.repositoryBrowsingRestHandler
      include magrathea.webExperience.namespaceCatalogRestHandler
      include magrathea.webExperience.readRepositoryWebDetail
      include magrathea.webExperience.localAuthenticationConfiguration
      include magrathea.webExperience.localCatalogConfiguration
      include magrathea.webExperience.openAccessConfiguration
      include magrathea.webExperience.oidcBearerAdmissionBoundary
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator
      include magrathea.gitRepository.repositoryBrowsingUseCases
      include magrathea.gitRepository.stableRepositoryBrowsingUseCases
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
      include installationOperator
      include magrathea.namespaceCatalog.catalogInspectionCommand
      include magrathea.namespaceCatalog.sqliteSiblingReservationInspection
      include magrathea.namespaceCatalog.catalogReservationReleaseCommand
      include magrathea.namespaceCatalog.sqliteSiblingReservationRelease
      include magrathea.namespaceCatalog.catalogGroupGrantMigrationCommand
      include magrathea.namespaceCatalog.sqliteGroupGrantMigration
      include magrathea.namespaceCatalog.catalogLegacyGroupMigrationCommand
      include magrathea.namespaceCatalog.sqliteLegacyGroupMigration
      include magrathea.namespaceCatalog.catalogLegacyRepositoryAdmissionCommand
      include magrathea.namespaceCatalog.admitVerifiedLegacyRepository
      include magrathea.namespaceCatalog.sqliteLegacyRepositoryMigration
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
      description "Shows strict service admission, the native relative fetch handoff, and one-command JGit receive-pack with fresh bare quarantine."
      include gitClient
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.sshTransport.publicKeySshSessionAuthentication
      include magrathea.sshTransport.productionSshGitServer
      include magrathea.sshTransport.restrictedSshGitCommandBoundary
      include magrathea.sshTransport.authorizeSshGitServiceUseCase
      include magrathea.sshTransport.localBareSshGitProtocolAdapter
      include magrathea.sshTransport.nativeUploadPack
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
      include magrathea.browserFrontend.localSignInView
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
      include magrathea.browserFrontend.localSignInView
      include magrathea.browserFrontend.inMemoryBearerState
      include magrathea.browserFrontend.routeState
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.repositoryLoadCoordinator
      include magrathea.browserFrontend.halClient
      include magrathea.browserFrontend.repositoryWidgetProjection
      include magrathea.browserFrontend.repositoryOnboarding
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
      include magrathea.gitRepository.stableRepositoryBrowsingUseCases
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

    component magrathea.browserFrontend "SettingsBranchRules" {
      title "C3 Read-only branch rules in repository Settings"
      include magrathea.browserFrontend.branchRulesSettings
      include magrathea.browserFrontend.router
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.repositoryRefRestHandler
      include magrathea.gitRepository.stableRepositoryRefDiscovery
      include magrathea.repositoryGovernance.readRefProtection
      autoLayout lr
    }

    component magrathea.gitRepository "ChangeDefaultBranch" {
      title "C3 Default branch Settings in LOCAL and acknowledged development"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.repositoryRefRestHandler
      include magrathea.webExperience.repositoryDefaultBranchRestHandler
      include magrathea.gitRepository.repositoryDefaultBranch
      include magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission
      include magrathea.gitRepository.localBareDefaultBranch
      include magrathea.gitRepository.hostedReftableWriter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "DeleteMergedBranch" {
      title "C3 Conditional deletion of a merged branch in the development web"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.repositoryRefRestHandler
      include magrathea.webExperience.repositoryBranchCreationRestHandler
      include magrathea.gitRepository.repositoryBranchDeletion
      include magrathea.gitRepository.developmentBranchAdmission
      include magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission
      include magrathea.namespaceCatalog.governedRepositoryWriteAdmission
      include magrathea.repositoryGovernance.governedBranchPolicy
      include magrathea.governanceGitStore
      include magrathea.gitRepository.localBareHostedBranchDeletion
      include magrathea.gitRepository.recordBranchMutation
      include magrathea.gitRepository.sqliteRepositoryBranchAudit
      include magrathea.gitRepository.recoverBranchAudit
      include magrathea.gitRepository.branchPublicationEvidence
      include magrathea.gitRepository.hostedReftableWriter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "CreateBranch" {
      title "C3 Conditional branch creation in the development web"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.repositoryRefRestHandler
      include magrathea.webExperience.repositoryBranchCreationRestHandler
      include magrathea.gitRepository.repositoryBranchCreation
      include magrathea.gitRepository.developmentBranchAdmission
      include magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission
      include magrathea.namespaceCatalog.governedRepositoryWriteAdmission
      include magrathea.repositoryGovernance.governedBranchPolicy
      include magrathea.governanceGitStore
      include magrathea.gitRepository.localBareHostedBranchCreation
      include magrathea.gitRepository.recordBranchMutation
      include magrathea.gitRepository.sqliteRepositoryBranchAudit
      include magrathea.gitRepository.recoverBranchAudit
      include magrathea.gitRepository.branchPublicationEvidence
      include magrathea.gitRepository.hostedReftableWriter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "WebFileMutationAudit" {
      title "C3 Exact web file publication and audit recovery"
      include magrathea.webExperience.repositoryFileEditRestHandler
      include magrathea.webExperience.repositoryFileUploadRestHandler
      include magrathea.gitRepository.repositoryFileEdit
      include magrathea.gitRepository.developmentBranchAdmission
      include magrathea.gitRepository.localBareWebFileEdit
      include magrathea.gitRepository.recordFileMutation
      include magrathea.gitRepository.sqliteRepositoryFileAudit
      include magrathea.gitRepository.recoverBranchAudit
      include magrathea.gitRepository.branchPublicationEvidence
      include magrathea.gitRepository.hostedReftableWriter
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "CreateLightweightTag" {
      title "C3 Conditional tag mutations in the development web"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.repositoryRefRestHandler
      include magrathea.webExperience.repositoryTagMutationRestHandler
      include magrathea.gitRepository.repositoryTagMutations
      include magrathea.namespaceCatalog.vanillaRepositoryWriteAdmission
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.gitRepository.localBareHostedTagMutationAdapter
      include magrathea.webExperience.repositoryTagAuditRestHandler
      include magrathea.gitRepository.governedTagAdmission
      include magrathea.namespaceCatalog.governedRepositoryWriteAdmission
      include magrathea.repositoryGovernance.governedTagPolicy
      include magrathea.governanceGitStore
      include magrathea.gitRepository.readRepositoryTagAudit
      include magrathea.gitRepository.sqliteRepositoryTagAudit
      include magrathea.repositoryTagAuditStore
      include magrathea.bareRepositoryStore
      autoLayout lr
    }

    component magrathea.gitRepository "RecordedSshPushActivity" {
      title "C3 Recorded SSH push activity"
      include magrathea.sshTransport.localBareSshGitProtocolAdapter
      include magrathea.sshTransport.sshPushActivityRecorder
      include magrathea.gitRepository.repositoryPushActivity
      include magrathea.gitRepository.stableRepositoryBrowsingUseCases
      include magrathea.webExperience.pushActivityHandler
      include magrathea.browserFrontend.halClient
      autoLayout lr
    }

    component magrathea.codeReview "RecordedReviewActivity" {
      title "C3 Recorded review activity"
      include magrathea.browserFrontend.halClient
      include magrathea.webExperience.pullRequestRestHandler
      include magrathea.codeReview.pullRequestReadService
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.codeReview.pullRequestReadAuthorizationPort
      include magrathea.codeReview.reviewActivityPagePort
      include magrathea.codeReview.sqlitePullRequestRepositoryAdapter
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
      include magrathea.codeReview.pullRequestReadService
      include magrathea.webExperience.pullRequestRestHandler
      include magrathea.namespaceCatalog.namespaceCatalogService
      include installationOperator
      include magrathea.codeReview.manageLocalMergePermission
      include magrathea.codeReview.sqlitePullRequestMergeStore
      include magrathea.codeReview.enableLocalReviewAccess
      include magrathea.codeReview.openPullRequestUseCase
      include magrathea.codeReview.closePullRequestUseCase
      include magrathea.codeReview.addCommentUseCase
      include magrathea.codeReview.reviewRequirements
      include magrathea.codeReview.reviewEvidence
      include magrathea.codeReview.reviewThreads
      include magrathea.codeReview.reviewFiles
      include magrathea.codeReview.submitReviewComment
      include magrathea.codeReview.pullRequestAggregate
      include magrathea.codeReview.executePullRequestMergeUseCase
      include magrathea.codeReview.pullRequestRepositoryPort
      include magrathea.codeReview.pullRequestReadAuthorizationPort
      include magrathea.codeReview.reviewActivityPagePort
      include apiClient
      include magrathea.webExperience.assignedReviewHttp
      include magrathea.webExperience.reviewersHttp
      include magrathea.codeReview.reviewers
      include magrathea.identityAccess.externalReviewerDirectory
      include magrathea.codeReview.manageReviewerAccess
      include magrathea.codeReview.assignedPullRequestReview
      include magrathea.identityAccess.sqliteExternalPrincipalBindingRepository
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.gitRepository.localBareHostedRepositoryReadAdapter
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

    dynamic magrathea "HistoricalGraphicalCutover" {
      title "Runtime: Historical Graphical Cutover on a Restored Installation"
      description "A stopped restored copy moves through catalog migration, no-login development browsing and the authenticated LOCAL runtime. The rootless image runs the stopped commands and live replacements, with trusted HTTPS and a pinned SSH host key. External Git checks the stable repositories across restart."
      installationOperator -> magrathea.namespaceCatalog "Migrate path-keyed Groups, inventory both historical kinds and admit their exact UUIDs"
      magrathea.namespaceCatalog -> magrathea.metadataStore "Preserve stable catalog identities, converted grants and historical readiness"
      magrathea.namespaceCatalog -> magrathea.gitRepository "Verify existing Git objects and refs by UUID"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "Obtain exact binding evidence for each historical kind"
      administrator -> magrathea.browserFrontend "Follow the migrated hierarchy in the no-login development shell"
      magrathea.browserFrontend -> magrathea.webExperience "Read the original commit from the packaged same-origin API"
      gitClient -> magrathea.sshTransport "Clone and advance the historical repository using the enrolled key"
      administrator -> magrathea.browserFrontend "After the LOCAL process begins, reload and sign in at the original pinned URL"
      magrathea.browserFrontend -> magrathea.webExperience "Use the memory-held bearer for pinned browsing and creation of a VANILLA sibling"
      magrathea.webExperience -> magrathea.namespaceCatalog "Delegate current Group-authorized creation and exact replay"
      gitClient -> magrathea.sshTransport "Publish to the sibling and clone both retained histories after another restart"
      autoLayout lr
    }

    dynamic magrathea.namespaceCatalog "VanillaRepositoryCreation" {
      title "Runtime: Recoverable Online VANILLA Repository Creation"
      description "Two short SQLite transitions surround RepositoryId-only bare storage verification. The packaged LOCAL recovery test retains the first transition through JVM replacement, completes at startup and verifies exact browser replay."
      administrator -> magrathea.browserFrontend.router "1. Open the same-origin vanilla SPA"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "2. Choose group and VANILLA creation through its advertised affordance"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "3. Render the current repository-listing surface"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.localBearerAdmissionBoundary "4. Present the memory-held bearer on a protected same-origin request"
      magrathea.webExperience.localBearerAdmissionBoundary -> magrathea.webExperience.sameOriginApplicationHttpAdapter "5. Revalidate the current administrator UUID"
      magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator "6. Delegate stable-parent and canonical idempotency facts"
      magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase "7. Begin or replay the exact durable creation"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.identityAccess "8. Reauthorize current CREATE_REPOSITORY authority on the stable parent"
      magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase -> magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter "9. Commit or replay the exact RECOVERY_REQUIRED intent"
      magrathea.namespaceCatalog.sqliteOnlineVanillaCreationStateAdapter -> magrathea.metadataStore "10. Reserve the SQLite writer before reading sibling ownership, then persist the aggregate, reservation, grants and intent"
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

    dynamic magrathea.browserFrontend "NestedRepositoryCreationRetry" {
      title "Runtime: Retry Unconfirmed Repository Creation in Development"
      description "The no-login browser keeps the POST path, name and key in tab storage until a matching READY receipt. Reload restores the unconfirmed form from the current affordance. The operator submits the exact retry after JVM restart."
      administrator -> magrathea.browserFrontend.router "Submit again from the same nested group"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "Resolve the advertised create relation and reuse the pending key"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.openAccessConfiguration "Use credential-free admission in the acknowledged development installation"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.sameOriginApplicationHttpAdapter "POST the identical name-only request and key"
      magrathea.webExperience.sameOriginApplicationHttpAdapter -> magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator "Delegate the stable parent, current principal and exact key"
      magrathea.namespaceCatalog.onlineVanillaRepositoryReadyCreationCoordinator -> magrathea.namespaceCatalog.onlineVanillaRepositoryCreationUseCase "Reauthorize and replay the completed repository result"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "Refresh the current nested group after confirming the exact READY receipt"
      autoLayout lr
    }

    dynamic magrathea.browserFrontend "BrowserRepositoryWorkspaceRestoration" {
      title "Runtime: Canonical Repository Workspace Restoration and Load"
      description "Direct open, reload, and browser traversal restore stable repository section and detail destinations. Superseded values are cleared, independent reads settle separately, and only current facts are projected."
      administrator -> magrathea.browserFrontend.vanillaShell "1. Opens, reloads, or traverses a canonical repository location"
      magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.router "2. Starts routing against the current browser location"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.routeState "3. Parses the canonical destination and suppresses duplicate history signals"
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

    dynamic magrathea.browserFrontend "ReviewWorkspaceNavigation" {
      title "Navigate the views of the current authorized pull request"
      administrator -> magrathea.browserFrontend.vanillaShell "Open one review view or restore its canonical browser location"
      magrathea.browserFrontend.vanillaShell -> magrathea.browserFrontend.router "Handle the selected overview, conversation, commit, check or file page"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.routeState "Decode the stable repository ID, review ID and position"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "Refresh the individual review before following its advertised child relation"
      magrathea.browserFrontend.halClient -> magrathea.webExperience.pullRequestRestHandler "Read the individually authorized detail and selected child"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.halClient "Refresh the detail after a missing conversation to check admission again"
      magrathea.browserFrontend.router -> magrathea.browserFrontend.vanillaViews "Render the matching identity and mark the current view, or conceal the workspace after a current denial"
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

    dynamic magrathea.gitRepository "NativeGitBundleSourceCapture" {
      title "Runtime: Capture an Exact Native Git Source"
      description "Native Git establishes the exact source refs and immediate symbolic HEAD. Capture compares a verified private bundle with both source observations and publishes only to a new output path."
      installationOperator -> magrathea.gitRepository.gitImportSourceCaptureCommand "Submits the local source, new output and verification scratch"
      magrathea.gitRepository.gitImportSourceCaptureCommand -> magrathea.gitRepository.nativeGitBundleSourceCapture "Resolve native source and capture the direct refs and exact HEAD posture"
      magrathea.gitRepository.nativeGitBundleSourceCapture -> magrathea.gitRepository.nativeGitBundleInspection "Check the standalone payload and SHA-256 before the second native source observation"
      autoLayout lr
    }

    dynamic magrathea.gitRepository "StagedGitBundleInventory" {
      title "Runtime: Staged Git Bundle Inventory"
      description "The installation operator selects one local Git transfer file. Native Git provides exact advertised entries and checks the header against an empty scratch repository."
      installationOperator -> magrathea.gitRepository.gitImportInventoryCommand "Requests the inventory of a staged bundle"
      magrathea.gitRepository.gitImportInventoryCommand -> magrathea.gitRepository.nativeGitBundleInspection "Checks the native header and projects bounded ref and transfer-size evidence"
      autoLayout lr
    }

    dynamic magrathea.gitRepository "StagedGitBundlePayloadVerification" {
      title "Runtime: Staged Git Bundle Payload Verification"
      description "Native Git indexes a standalone bundle in a fresh private scratch repository, checks all advertised objects and prepares and aborts a ref transaction. Strict fsck verifies the complete stored graph. The UTF-8 report identifies the exact bundle bytes."
      installationOperator -> magrathea.gitRepository.gitImportBundleVerificationCommand "Requests complete payload verification on a chosen scratch filesystem"
      magrathea.gitRepository.gitImportBundleVerificationCommand -> magrathea.gitRepository.nativeGitBundleInspection "Checks the standalone header, advertised objects, native ref transaction and SHA-256 before reporting success"
      autoLayout lr
    }

    dynamic magrathea "VerifiedExternalBundleTransfer" {
      title "Runtime: Transfer a Verified External Git Bundle"
      description "Native Git supplies each exact source OID to the existing one-ref SSH boundary. The rootless destination publishes trusted HTTPS and SSH through a private bridge. Namespace Catalog owns the destination UUID, and the authenticated SSH key and current grants govern each transfer."
      installationOperator -> magrathea.gitRepository "Verifies a staged bundle and retains its digest and original symbolic target"
      administrator -> magrathea.browserFrontend "Creates the empty VANILLA destination in the acknowledged development posture"
      magrathea.browserFrontend -> magrathea.webExperience "Uses the catalog and the advertised repository capabilities"
      magrathea.webExperience -> magrathea.namespaceCatalog "Creates the ready UUID-backed repository"
      installationOperator -> gitTransferRunner "Runs the operator transfer with the capture receipt and advertised addresses"
      installationOperator -> magrathea.gitRepository "Plans missing refs from a successful native SSH advertisement and a verified source digest"
      gitTransferRunner -> magrathea.webExperience "Verifies the stable repository ID, SSH destination and default branch settings"
      gitTransferRunner -> gitClient "Delegates publishing and verification to native Git"
      gitClient -> magrathea.sshTransport "Pushes one exact ref per command, resuming missing refs after a restart"
      gitClient -> magrathea.sshTransport "Reads the observed direct ref set again before completion"
      gitTransferRunner -> magrathea.webExperience "Submits the exact current and desired branch conditions after the direct refs match"
      magrathea.webExperience -> magrathea.gitRepository "Delegates the exact symbolic default selection"
      gitClient -> magrathea.sshTransport "Verifies the captured default and rechecks direct refs over native SSH"
      administrator -> magrathea.browserFrontend "Opens the exact imported snapshot"
      gitClient -> magrathea.sshTransport "Clones the final refs and checks the source's reachable objects"
      autoLayout lr
    }

    dynamic magrathea "VerifiedBundleTransferManifest" {
      title "Runtime: Preflight and Resume a Bundle Transfer Manifest"
      description "The workstation uses immutable bundle digests and observed Git refs to preflight an ordered manifest. In LOCAL, the selected HTTP origin receives an in-memory bearer for the settings requests. Read-only inspection stops after preflight. Apply checks each repository again. The rootless destination preserves native completion evidence across container replacement."
      installationOperator -> gitTransferRunner "Selects an ordered manifest of verified bundles and advertised destinations"
      gitTransferRunner -> gitClient "Requests native ref observations and publications"
      gitClient -> magrathea.sshTransport "Captures each destination's direct refs"
      installationOperator -> magrathea.gitRepository "Requests the verified comparison for every manifest entry before writes"
      gitTransferRunner -> magrathea.webExperience "Verifies settings for each elected restoration during preflight"
      installationOperator -> gitTransferRunner "Reads the ordered observations when running preflight only"
      gitClient -> magrathea.sshTransport "Rechecks each repository and publishes only missing refs with expected-absent leases"
      gitTransferRunner -> magrathea.webExperience "Restores a selected default after the entry's direct refs match"
      gitClient -> magrathea.sshTransport "Confirms the restored symbolic HEAD and direct refs before completing the entry"
      gitClient -> magrathea.sshTransport "On replay reads the durable direct refs and resumes the remaining repository transfers"
      autoLayout lr
    }

    dynamic magrathea.gitRepository "StableRepositoryBrowsing" {
      title "Runtime: Stable-ID Browsing After Online Creation"
      description "Production LOCAL/open reads retain RepositoryId from admission through current authorization and bounded Git access."
      apiClient -> magrathea.webExperience.repositoryBrowsingRestHandler "GET tree/file/submodule/symlink/file-search/code-search/commits/commit-search or statistics by stable RepositoryId"
      magrathea.webExperience.repositoryBrowsingRestHandler -> magrathea.gitRepository.stableRepositoryBrowsingUseCases "Delegate principal, UUID and read parameters"
      magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.namespaceCatalog "Resolve authorized context and canonical response path"
      magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.namespaceCatalog "Require fresh current UUID read permission"
      magrathea.gitRepository.stableRepositoryBrowsingUseCases -> magrathea.gitRepository.hostedRepositoryReadPort "Read bounded trees, source matches, .gitmodules, symbolic links, commit-side windows and exact comparison patches with text totals from a verified ancestor for the same UUID"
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
      description "Authenticates the fixed SSH user, strictly parses git-upload-pack, and authorizes by stable repository identity. For an authoritative online VANILLA repository, Catalog corroborates READY with the completed creation result before upload opens existing storage."
      collaborator -> gitClient "1. List remote refs, clone or fetch"
      gitClient -> magrathea.sshTransport.restrictedSshGitCommandBoundary "2. Connect as git with an accepted key and request exact git-upload-pack"
      magrathea.sshTransport.publicKeySshSessionAuthentication -> magrathea.identityAccess "3. Resolve the active accepted key to its principal"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.publicKeySshSessionAuthentication "4. Read the accepted public-key principal from the SSH session"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.authorizeSshGitServiceUseCase "5. Delegate the strictly parsed canonical request"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.namespaceCatalog "6. Resolve canonical namespace path to stable repository ID"
      magrathea.sshTransport.authorizeSshGitServiceUseCase -> magrathea.identityAccess "7. Authorize read against principal and stable repository ID"
      magrathea.sshTransport.restrictedSshGitCommandBoundary -> magrathea.sshTransport.localBareSshGitProtocolAdapter "8. Run upload-pack with principal and stable repository ID"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.bareRepositoryStore "9. Open existing storage by stable ID, advertise the server's unborn default in an empty clone, and serve published refs and objects when requested" "JGit/filesystem on bounded scheduler"
      magrathea.sshTransport.localBareSshGitProtocolAdapter -> magrathea.sshTransport.nativeUploadPack "10. Serve a shallow repository from the initial advertisement or resume a relative fetch" "Git protocol v0 or v2"
      magrathea.sshTransport.nativeUploadPack -> magrathea.bareRepositoryStore "11. Read the admitted graph and return the native shallow boundary and pack" "Native git upload-pack"
      autoLayout lr
    }

    dynamic magrathea.sshTransport "SshPush" {
      title "Runtime: SSH Push"
      description "Target SSH route only. Focused push views show the one-command production-adapter evidence without packaged-listener or network E2E claims."
      collaborator -> gitClient "Run push using a configured remote or the advertised SSH URL"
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

    dynamic magrathea.codeReview "ReviewMergeRequirements" {
      title "Show the evidence required for a governed review"
      magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Read the visible review summary"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.reviewRequirements "Request applicable requirements"
      magrathea.codeReview.reviewRequirements -> magrathea.codeReview.pullRequestReadService "Resolve the repository kind and admit the individual review"
      magrathea.codeReview.reviewRequirements -> magrathea.repositoryGovernance "Read the verified declaration for this governed target from one pinned revision"
      magrathea.codeReview.reviewEvidence -> magrathea.namespaceCatalog "Recheck the current repository grant"
      magrathea.codeReview.reviewEvidence -> magrathea.gitRepository "Observe the current source and target commits"
      magrathea.codeReview.reviewRequirements -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Read the authorized review snapshot and all its required evidence"
      magrathea.codeReview.reviewRequirements -> magrathea.gitRepository "For a permitted merge commit, assess the observed pair and list bounded conflict paths using transient Git objects"
      installationOperator -> gitClient "For a conflict, run the copied commands and resolve the exact pair in a local linked worktree"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RevisionReviewEvidence" {
      title "Approve an observed revision and report a check on its source"
      magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Submit the source and target displayed in Review status"
      magrathea.codeReview.reviewEvidence -> magrathea.namespaceCatalog "Reserve the current operator's repository access"
      magrathea.codeReview.reviewEvidence -> magrathea.gitRepository "Read both hosted branch commits"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Store the approval after checking the review, grant and pair"
      magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Read the observed pair and the viewer’s own stale approval independently of the evidence page"
      magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Read the reportable required checks and current source for the local launcher"
      installationOperator -> gitClient "Run the copied worktree command for the observed source before testing"
      installationOperator -> magrathea.codeReview.reviewEvidence "Report the selected check and tested source while the installation is stopped"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Record the outcome and reporter after fresh admission"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Use current approvals and successful checks for the proposed commits"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RecordedReviewChecks" {
      title "Read one authorized page of recorded pull request checks"
      magrathea.webExperience -> magrathea.codeReview.reviewEvidence "Follow the admitted review's Checks relation with its optional check name cursor"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.reviewRequirements "Request a check-only page with applicable target requirements"
      magrathea.codeReview.reviewRequirements -> magrathea.codeReview.pullRequestReadService "Resolve the repository kind and admit the individual review"
      magrathea.codeReview.reviewRequirements -> magrathea.repositoryGovernance "For a governed target, read its verified requirement declaration"
      magrathea.codeReview.reviewEvidence -> magrathea.namespaceCatalog "Reserve the current repository READ grant"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Open the evidence snapshot and check the individual review grant"
      magrathea.codeReview.reviewEvidence -> magrathea.gitRepository "Observe the current source and target commits by stable repository ID"
      magrathea.codeReview.reviewEvidence -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Project a bounded check-only window with tested source validity"
      autoLayout lr
    }

    dynamic magrathea.codeReview "ReviewDiscussion" {
      title "Reply to or resolve one review discussion"
      magrathea.webExperience -> magrathea.codeReview.reviewThreads "Open the advertised discussion"
      magrathea.codeReview.reviewThreads -> magrathea.namespaceCatalog "Reserve current repository access"
      magrathea.codeReview.reviewThreads -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Read the viewable root, current version and reply page"
      magrathea.webExperience -> magrathea.codeReview.reviewThreads "Submit the observed version and action with its key"
      magrathea.codeReview.reviewThreads -> magrathea.namespaceCatalog "Recheck the current repository grant"
      magrathea.codeReview.reviewThreads -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Verify the root and grant, replay an exact result or apply the permitted transition atomically"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RecordedReviewFiles" {
      title "Read and annotate a changed line on the recorded diff"
      magrathea.webExperience -> magrathea.codeReview.reviewFiles "Expand Files changed or open a selected file page"
      magrathea.codeReview.reviewFiles -> magrathea.namespaceCatalog "Reserve current repository access"
      magrathea.codeReview.reviewFiles -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Check the review grant and load its opening commits"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Read the bounded file window from the merge base to the recorded head"
      magrathea.webExperience -> magrathea.codeReview.submitReviewComment "Submit the body, coordinate, file page and key"
      magrathea.codeReview.submitReviewComment -> magrathea.namespaceCatalog "Reserve current repository access for the write"
      magrathea.codeReview.submitReviewComment -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Check the current grant, key and open lifecycle"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Verify the fresh coordinate in the selected file window before committing the comment and keyed result"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RecordedReviewPatch" {
      title "Download the complete recorded pull request diff"
      magrathea.webExperience -> magrathea.codeReview.reviewFiles "Follow the review patch relation from any populated file window"
      magrathea.codeReview.reviewFiles -> magrathea.namespaceCatalog "Reserve current repository READ"
      magrathea.codeReview.reviewFiles -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Check individual VIEW and restore the opening commits"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Request a complete bounded diff from the recorded merge base to the opening source"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RecordedReviewCommentLocation" {
      title "Open a conversation comment on its originally recorded changed line"
      magrathea.webExperience -> magrathea.codeReview.reviewFiles "Follow the individual review's recorded comment relation"
      magrathea.codeReview.reviewFiles -> magrathea.namespaceCatalog "Reserve current repository READ"
      magrathea.codeReview.reviewFiles -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Verify current view and load the exact opening comment and its anchor"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Find the containing file window in bounded changed-path order and read the anchored change"
      autoLayout lr
    }

    dynamic magrathea.codeReview "CurrentReviewLine" {
      title "Assess the recorded line against the current comparison"
      magrathea.webExperience -> magrathea.codeReview.reviewFiles "Follow the assessment relation of the selected discussion"
      magrathea.codeReview.reviewFiles -> magrathea.namespaceCatalog "Reserve current repository READ"
      magrathea.codeReview.reviewFiles -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Verify current view and load the original comment and anchor"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Observe both branch tips, map the exact side and locate its changed row in the grouped Compare window"
      autoLayout lr
    }

    dynamic magrathea.codeReview "RecordedReviewCommits" {
      title "Inspect the recorded source commits within the pull request"
      magrathea.webExperience -> magrathea.codeReview.reviewCommits "Open or retry the selected page of the authorized review"
      magrathea.codeReview.reviewCommits -> magrathea.namespaceCatalog "Reserve current repository READ"
      magrathea.codeReview.reviewCommits -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "Verify the individual view grant and read the opening pair"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.gitRepository "Read the exact head-only commit window without reading the diff"
      autoLayout lr
    }

    dynamic magrathea.namespaceCatalog "DevelopmentReviewSample" {
      title "Prepare a protected repository in a fresh development installation"
      installationOperator -> magrathea.namespaceCatalog.governedRepositoryCreation "Create the pending repository and bind the selected published policy"
      installationOperator -> magrathea.repositoryGovernance "Initialize protected main and verify the durable bootstrap result"
      installationOperator -> magrathea.gitRepository "Create a direct descendant and publish the permitted contribution branch"
      installationOperator -> magrathea.namespaceCatalog.verifiedGovernedAdmission "Present the same verified identity under the current group grant"
      magrathea.namespaceCatalog.verifiedGovernedAdmission -> magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter "Reserve the stable name and persist the ready catalog identity"
      autoLayout lr
    }

    dynamic magrathea.codeReview "DevelopmentMergePermission" {
      title "Manage the development operator's repository merge permission"
      installationOperator -> magrathea.codeReview.manageLocalMergePermission "Select the repository and request the change under the installation lock"
      magrathea.codeReview.manageLocalMergePermission -> magrathea.identityAccess "Resolve the current local operator"
      magrathea.codeReview.manageLocalMergePermission -> magrathea.namespaceCatalog "For a grant, reserve the ready governed repository and effective read permission"
      magrathea.codeReview.manageLocalMergePermission -> magrathea.codeReview.sqlitePullRequestMergeStore "Change the permission for exactly this operator and repository"
      magrathea.codeReview.sqlitePullRequestMergeStore -> magrathea.metadataStore "Persist the current decision and report whether it changed"
      autoLayout lr
    }

    dynamic magrathea.codeReview "LocalReviewEnablement" {
      title "Enable Code Review for one development repository"
      installationOperator -> magrathea.codeReview.enableLocalReviewAccess "1. Select one repository UUID under the stopped-service installation lock"
      magrathea.codeReview.enableLocalReviewAccess -> magrathea.identityAccess "2. Resolve the active local operator"
      magrathea.codeReview.enableLocalReviewAccess -> magrathea.namespaceCatalog "3. Reserve current read access for this repository"
      magrathea.codeReview.enableLocalReviewAccess -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "4. Set the scoped review permission and report whether it changed"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestOpen" {
      title "Runtime: PR-001 — Open Pull Request"
      description "The local operator opens a review from two branches of one repository. Replays use the stored opening facts."
      collaborator -> magrathea.webExperience "1. Submit title, branches and optional plain-text description with an opening key" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.openPullRequestUseCase "2. Submit the authenticated request" "In-process application port"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.namespaceCatalog "3. Resolve the repository and reserve its current grant" "RepositoryReadAdmission"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "4. Check the Code Review grant and look up the key" "Reactor Mono"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.gitRepository "5. Read the two branch commits for a new opening" "HostedBranchObservation"
      magrathea.codeReview.openPullRequestUseCase -> magrathea.codeReview.pullRequestAggregate "6. Create the review at the supplied instant" "Java"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "7. Commit review, creator view grant and opening key" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestComment" {
      title "Runtime: PR-002 — Add Comment"
      description "The development browser posts under the current operator. Namespace Catalog reserves repository access through the Code Review commit."
      collaborator -> magrathea.webExperience "1. Submit the comment or retry the same intent" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.submitReviewComment "2. Supply the operator, stable repository, review, key and body" "In-process application port"
      magrathea.codeReview.submitReviewComment -> magrathea.namespaceCatalog "3. Hold the current repository grant" "RepositoryReadAdmission"
      magrathea.codeReview.submitReviewComment -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "4. Read the actor grant and check for a previous submission" "Bounded local storage call"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestAggregate "5. Check eligibility for a new comment" "Java"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "6. Commit the new comment and key together or read the original receipt" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestClose" {
      title "Close a pull request in the development web"
      description "The confirmed command uses current catalog and review grants. A pending merge retains its reservation and an authorized retry can confirm the existing closure."
      collaborator -> magrathea.webExperience "1. Confirm close on the selected review through the same origin" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview.closePullRequestUseCase "2. Delegate the repository, review and local principal" "In-process application port"
      magrathea.codeReview.closePullRequestUseCase -> magrathea.namespaceCatalog "3. Reserve current repository READ" "RepositoryReadAdmission"
      magrathea.codeReview.closePullRequestUseCase -> magrathea.codeReview.pullRequestRepositoryPort "4. Request the scoped transition" "Reactor Mono"
      magrathea.codeReview.pullRequestRepositoryPort -> magrathea.codeReview.sqlitePullRequestRepositoryAdapter "5. Reserve the review writer and check current individual grants and pending publication" "Reactive port"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.codeReview.pullRequestAggregate "6. Transition the restored open review" "Java"
      magrathea.codeReview.sqlitePullRequestRepositoryAdapter -> magrathea.metadataStore "7. Commit CLOSED or confirm the existing closed row" "SQLite/JDBC on bounded scheduler"
      autoLayout lr
    }

    dynamic magrathea.codeReview "PullRequestMerge" {
      title "Confirm and recover a protected merge in the development web"
      description "REQ-WEB-058, REQ-WEB-059 and REQ-PR-013 extend the PR-011 and PR-012 command and recovery flow."
      collaborator -> magrathea.webExperience "Confirm the displayed branches and reviewed commits"
      magrathea.webExperience -> magrathea.codeReview.executePullRequestMergeUseCase "Submit the revision pair, strategy and accepted binding for the current actor"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Load the admitted review, submitted pair and matching evidence"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestReadAuthorizationPort "Read the current repository merge permission"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance "Apply the pinned target policy to the submitted facts"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "Prepare the two-parent commit"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Reserve the attempt and admitted evidence before publication"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.namespaceCatalog "Hold the ready governed repository and current actor read grant"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Hold the review and individual merge grants, evidence and reserved attempt"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.repositoryGovernance "Hold the active binding and semantic hash through the hosted ref update"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "Check both refs and record the target update and attempt ID"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.gitRepository "On retry inspect the historical target update and ordered parents"
      magrathea.codeReview.executePullRequestMergeUseCase -> magrathea.codeReview.pullRequestRepositoryPort "Commit lifecycle, audit and exact result together"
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
      description "During Spring WebServerApplicationContext initialization, SecurityValidationConfiguration invokes the existing mode, transport, and OIDC configuration validators before the HTTP listener starts. The production acceptance scenario proves NONE mode plus cleartext 0.0.0.0 aborts refresh and leaves the port unbound. OidcPreBindValidator checks URI/audience/host configuration only; it does not fetch metadata or JWKS."
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.securityModeValidator "Validate exact mode and supplied inactive-mode configuration"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.listenerTransportValidator "Validate listener address, TLS protocol, and TLS file material"
      magrathea.identityAccess.securityValidationConfiguration -> magrathea.identityAccess.oidcPreBindValidator "Validate OIDC URI, audience, and host consistency when enabled"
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
      description "Co-deploys the application contexts and their durable stores. The rootless bridge publishes trusted HTTPS and SSH on loopback and retains the owner-only installation volume across container replacement. Each container records JGit filesystem attributes in private container-local storage. Isolated homelab Docker Engine rehearsals verified loopback HTTPS and SSH on a historical copy and startup reconciliation after abrupt container replacement. Live deployment qualification remains open."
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
