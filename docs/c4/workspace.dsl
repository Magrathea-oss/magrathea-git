workspace "Magrathea Git" "Phase 2 LATE architecture model: implementation-informed for the REQ-NS-001 Namespace Catalog slice, the implemented-and-validated REQ-GOV-025 unsafe-YAML rejection slice, partial pure-domain REQ-GOV-026 SemanticPolicyHash support, and an independently built browser frontend scaffold. The frontend evidence is component-level only; REQ-GOV-021 and every web Gherkin behavior remain not implemented." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software, works with repositories and nested groups, and collaborates through pull requests."
    administrator = person "Administrator" "Operates the self-hosted server and administers principals, SSH keys, memberships, groups, and repositories."
    gitClient = softwareSystem "Git Client" "External Git command-line client or compatible developer tool that speaks the Git smart protocol over SSH." "External"

    magrathea = softwareSystem "Magrathea Git" "PARTIAL: REQ-NS-001 has an implementation-informed Namespace Catalog slice. Repository Governance has an implemented-and-validated REQ-GOV-025 rejection slice plus javaspec-validated partial pure-domain ProfileSelection and REQ-GOV-026 SemanticPolicyHash support. A separately built React/TypeScript frontend has an implemented-and-validated original application shell and Policy-route component scaffold, but no browser adapter, backend API, authentication, end-to-end path, or Maven serving integration. REQ-GOV-021 and every web Gherkin behavior remain not implemented. Git-over-SSH, pull requests, accepted governance publication/binding, policy evaluation, and all other capabilities remain planned or not implemented." "Partial" {
      identityAccess = container "Identity and Access" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns principals, SSH public keys, memberships, grants, roles, and current authorization decisions. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. The fixed SSH username 'git' is transport routing data; the accepted public key identifies the principal." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      namespaceCatalog = container "Namespace Catalog" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001: creates arbitrary-depth group hierarchy rows, creates repository catalog entries with stable generated identities and canonical paths, and lists repositories directly in a group. NamespaceCatalogService separates group/repository commands from group repository queries through distinct persistence ports and models. SqliteNamespaceCatalogAdapter implements both ports over one SQLite database and isolates synchronous JDBC on a dedicated bounded-elastic scheduler. Authorization is supplied by the calling use case and is not implemented here; broader catalog lifecycle, visibility, route resolution, Git storage integration, and policy-profile selection during repository creation remain planned or not implemented. Declarative Repository Governance is accepted as a planned direction but is not implemented." "Java 21; Reactor; Xerial SQLite JDBC" "Partial,Bounded Context" {
        namespaceCatalogService = component "Namespace Catalog Service" "IMPLEMENTED FOR REQ-NS-001: NamespaceCatalogService implements GroupHierarchyCommands, RepositoryCommands, and GroupRepositoryQueries. It creates hierarchy prefixes sequentially, creates repository identities and canonical paths, and maps persisted rows to query results." "Java 21; Reactor Mono/Flux" "Implemented Slice"
        namespaceCatalogCommandPort = component "Catalog Command Repository Port" "IMPLEMENTED FOR REQ-NS-001: NamespaceCatalogCommandRepository defines group and repository writes using the distinct GroupRow and RepositoryRow persistence models." "Java interface; Reactor Mono" "Implemented Slice"
        namespaceCatalogQueryPort = component "Catalog Query Repository Port" "IMPLEMENTED FOR REQ-NS-001: NamespaceCatalogQueryRepository defines repository listing by NamespacePath using the RepositoryRow query model." "Java interface; Reactor Flux" "Implemented Slice"
        sqliteNamespaceCatalogAdapter = component "SQLite Namespace Catalog Adapter" "IMPLEMENTED FOR REQ-NS-001: SqliteNamespaceCatalogAdapter implements both command and query ports against one SQLite database. Every blocking JDBC unit is subscribed on a dedicated namespace-catalog bounded-elastic Scheduler, which is disposed when the adapter closes." "Xerial SQLite JDBC; Reactor bounded-elastic Scheduler" "Implemented Slice"
      }

      gitRepository = container "Git Repository Service" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns hosted bare-repository provisioning and Git ref/object operations, including upload-pack, receive-pack, queries, diffs, and conditional merge operations. Blocking filesystem, pack, and JGit work is isolated behind bounded execution resources rather than run on reactive event loops. It supplies exact ref/object facts and applies only Repository Governance decisions for Magrathea-mediated mutations; it does not own policy semantics." "Java 21; JGit planned (compatibility/version to verify)" "Planned,Bounded Context"

      repositoryGovernance = container "Repository Governance" "PARTIAL: the implemented-and-validated REQ-GOV-025 rejection slice strictly parses untrusted policy YAML with SnakeYAML Engine 3.0.1, rejects all eight specified unsafe construct classes with stable sanitized GOV-YAML-001 through GOV-YAML-008 diagnostics before publication, and isolates blocking validation on Reactor boundedElastic. Focused Cucumber evidence is 8 scenarios/40 steps passing, and full Maven verify passes. Rejection invokes neither profile publication nor active binding. ProfileSelection and SemanticPolicyHash separately provide javaspec-validated partial pure-domain support; SemanticPolicyHash contributes only deterministic hashing to REQ-GOV-026, whose Gherkin remains not implemented. No accepted-publication behavior, YAML normalization/shorthand expansion, compilation/evaluation decision/effect equivalence, Local Governance Git adapter, REQ-GOV-027, or other governance story is implemented." "Java 21; Reactor; SnakeYAML Engine 3.0.1" "Partial,Bounded Context,Accepted Direction" {
        profileSelection = component "Profile Selection" "IMPLEMENTED AND JAVASPEC-VALIDATED PURE-DOMAIN VALUE ONLY: immutable Java 21 record preserving the exact profile family, version, and semantic hash supplied at repository creation. This does not implement repository creation or accepted publication." "Java 21 record" "Partial Pure Domain Support"
        semanticPolicyHash = component "Semantic Policy Hash" "IMPLEMENTED AND JAVASPEC-VALIDATED PARTIAL PURE-DOMAIN SUPPORT FOR REQ-GOV-026: computes SHA-256 deterministically from already-normalized flat string fields in lexical key order, framing every UTF-8 key and value with a 4-byte big-endian byte length. It is JDK-only and does not parse or normalize YAML, expand shorthand, compile policies, evaluate decisions/effects, or establish REQ-GOV-026 behavior equivalence." "Java 21; JDK SHA-256, UTF-8, big-endian framing" "Partial Pure Domain Support"
        publicPolicyAuthoringService = component "Public Policy Authoring Service" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR THE REQ-GOV-025 REJECTION PATH ONLY: validates a candidate before sequencing profile publication and binding. A rejected candidate returns the validator's stable sanitized diagnostic and makes zero calls to both side-effect ports. The post-validation accepted path is present as orchestration code but is not behaviorally claimed or validated." "Java 21; Reactor Mono" "Implemented Slice"
        strictPolicyYamlValidator = component "Strict Policy YAML Validator" "IMPLEMENTED AND CUCUMBER-VALIDATED FOR REQ-GOV-025: uses SnakeYAML Engine 3.0.1 with strict settings and a closed vocabulary to reject duplicate keys, unknown fields, YAML references, custom tags, multiple documents, executable constructs, external access, and unbounded matchers. It emits stable sanitized GOV-YAML-001 through GOV-YAML-008 diagnostics and runs blocking parsing on Reactor boundedElastic. This is validation only, not policy compilation or evaluation." "SnakeYAML Engine 3.0.1; Reactor boundedElastic" "Implemented Slice"
        profileVersionPublicationPort = component "Profile Version Publication Port" "IMPLEMENTED INTERFACE USED AS A REJECTION-SAFETY BOUNDARY: publication can only be sequenced after validation passes; focused REQ-GOV-025 scenarios verify zero calls on rejection. No implementation or accepted-publication behavior is claimed." "Java interface; Reactor Mono" "Partial"
        activeProfileBindingPort = component "Active Profile Binding Port" "IMPLEMENTED INTERFACE USED AS A REJECTION-SAFETY BOUNDARY: binding can only follow successful validation and publication; focused REQ-GOV-025 scenarios verify zero calls on rejection. No adapter, activation implementation, or accepted-binding behavior is claimed." "Java interface; Reactor Mono" "Partial"
        policyCompilerEvaluator = component "Policy Compiler and Evaluator" "ABSENT: safe rejection validation does not compile, normalize, or evaluate policies. SemanticPolicyHash is only a deterministic hash primitive over already-normalized flat fields; the planned compiler/evaluator and its YAML normalization, shorthand expansion, decision/effect equivalence, and fail-closed behavior remain absent." "Pure Java 21 domain component planned" "Planned"
        workflowProfileRepositoryPort = component "Workflow Profile Repository Port" "ABSENT: planned broader semantic port for immutable profile identities, versions, normalized source facts, lineage, and opaque logical revisions without exposing Git storage mechanics. It is not the implemented rejection-safety Profile Version Publication Port." "Java interface planned" "Planned"
        workflowBindingRepositoryPort = component "Workflow Binding Repository Port" "ABSENT: planned broader semantic port for exact repository binding revisions and active semantic hashes using expected semantic revisions, without exposing internal Git refs or object IDs. It is not the implemented rejection-safety Active Profile Binding Port." "Java interface planned" "Planned"
        localGitGovernanceStoreAdapter = component "Local Git Governance Store Adapter" "ABSENT: JGit is wired as a dependency, but no adapter behavior exists. The planned adapter implements the broader semantic repository ports using one private local bare Git repository, adapter-internal CAS, locking, atomic ref transactions, integrity checks, backup/restore, and deterministic projection reconciliation." "JGit dependency wired only; filesystem and dedicated bounded blocking scheduler planned" "Planned"
        policyProjections = component "Compiled Policy Snapshots and Query Models" "ABSENT: planned verified compiled snapshots, catalog views, binding lookups, and indexes keyed by authoritative opaque revision/hash plus schema/compiler version. They remain discardable caches, never a second authority." "Immutable in-memory and persisted projections; technology TBD" "Planned"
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

      metadataStore = container "SQLite Metadata Database" "PARTIAL / IMPLEMENTATION-INFORMED FOR REQ-NS-001: one SQLite database stores namespace_group and catalog_repository rows used by the implemented Namespace Catalog command/query adapter with immediate consistency. Durable production storage, WAL configuration, and schemas for identities, permissions, pull requests, reviews, durable intents/outbox, and security/policy-decision audit remain planned or not implemented. It is not authoritative for policy profiles or bindings. This is pragmatic command/query separation, not event sourcing, messaging, a generic bus, or separate command/query stores; Git objects and refs remain outside this database." "SQLite via synchronous Xerial JDBC; production durability and WAL planned" "Database,Partial"

      governanceGitStore = container "Private Governance Git Store" "ACCEPTED DIRECTION / PLANNED / NOT IMPLEMENTED: one application-owned local bare Git repository stores authoritative immutable policy profile versions and repository binding revisions behind Repository Governance's semantic persistence ports. It is internal infrastructure, not HostedRepository, and has no Namespace Catalog identity, tenant listing, clone URL, SSH/HTTP route, pull request, webhook, import/mirror flow, or ordinary Git Repository Service reachability. Compiled snapshots and query models are rebuilt from this authority." "Private local bare Git repository on a dedicated durable volume; JGit/filesystem planned" "Database,Planned,Accepted Direction"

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
    magrathea.namespaceCatalog -> magrathea.repositoryGovernance "During planned repository creation, requests explicit exact-profile binding, evaluates the complete bootstrap snapshot, and activates only a verified conformant initialization" "In-process application port initially"
    magrathea.gitRepository -> magrathea.repositoryGovernance "Requests deterministic policy decisions for complete Magrathea-mediated ref command sets using an exact binding revision/hash and current ref/object facts" "In-process application port initially"
    magrathea.codeReview -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations at execution time" "In-process application port initially"
    magrathea.codeReview -> magrathea.namespaceCatalog "Resolves stable source and target repository identities and lifecycle state" "In-process application port initially"
    magrathea.codeReview -> magrathea.gitRepository "Reads tips and diffs and requests a conditional merge/ref update using expected object IDs" "In-process application port initially"
    magrathea.codeReview -> magrathea.repositoryGovernance "Requests an execution-time decision for an exact pull-request or lifecycle mutation using current approval, check, actor, binding, and ref facts" "In-process application port initially"
    magrathea.repositoryGovernance -> magrathea.identityAccess "Requests current authorization and platform capability facts for governance commands; policy YAML cannot invent principals or bypass authorization" "In-process application port initially"

    magrathea.identityAccess -> magrathea.metadataStore "Uses replaceable command-repository and authorization-query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Creates hierarchy groups and repository catalog rows through the command port" "Reactor Mono"
    magrathea.namespaceCatalog.namespaceCatalogService -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Lists repositories in a group through the query port" "Reactor Flux"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogCommandPort "Implements group and repository writes"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.namespaceCatalog.namespaceCatalogQueryPort "Implements group repository reads"
    magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter -> magrathea.metadataStore "Creates namespace/catalog tables and executes command/query JDBC statements with immediate consistency" "Synchronous Xerial SQLite JDBC on a dedicated bounded-elastic Scheduler"
    magrathea.codeReview -> magrathea.metadataStore "Uses replaceable pull-request command and purpose-specific query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.strictPolicyYamlValidator "Validates untrusted policy YAML before any publication or binding side effect" "Reactor Mono; blocking parse subscribed on boundedElastic"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.profileVersionPublicationPort "Invokes only after validation passes; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.publicPolicyAuthoringService -> magrathea.repositoryGovernance.activeProfileBindingPort "Invokes only after validation and publication pass; zero calls on the validated rejection path" "Reactor Mono"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "Implements immutable profile persistence without exposing Git mechanics"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "Implements binding persistence with adapter-internal CAS and locking"
    magrathea.repositoryGovernance.localGitGovernanceStoreAdapter -> magrathea.governanceGitStore "Reads and writes authoritative profile and binding records in the private local bare repository" "JGit/filesystem access on a dedicated bounded blocking scheduler"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.semanticPolicyHash "PLANNED: hashes already-normalized flat semantic fields after the absent normalization and compilation stages" "In-process Java call"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "Builds and verifies immutable compiled snapshots and query models by authoritative revision/hash and compiler/schema version"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowProfileRepositoryPort "PLANNED: resolves immutable profiles for compilation and evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.workflowBindingRepositoryPort "PLANNED: resolves exact active binding revisions for evaluation"
    magrathea.repositoryGovernance.policyCompilerEvaluator -> magrathea.repositoryGovernance.policyProjections "PLANNED: uses verified projections for bounded queries and evaluation; cache misses rebuild off the event loop or deny/retry"
    magrathea.repositoryGovernance -> magrathea.metadataStore "Records planned durable intent/outbox and security/policy-decision audit separately from authoritative profile and binding history" "Synchronous JDBC on a dedicated bounded database scheduler planned"
    magrathea.gitRepository -> magrathea.bareRepositoryStore "Provisions and accesses bare repositories, objects, packs, and refs using bounded blocking execution" "JGit/filesystem access"

    deploymentEnvironment "Production - Planned Single Node" {
      deploymentNode "Single Application Host" "PLANNED MVP: one operator-managed node. High availability, geo-replication, and externalized bounded contexts are deferred." "Server operating system TBD" "Planned" {
        deploymentNode "Magrathea Git Application Process" "DESIGN TARGET WITH PARTIAL IMPLEMENTATION EVIDENCE: one executable Spring Boot process is planned to co-deploy the seven backend contexts for the MVP. The independently built Browser Frontend is not served by Maven and has no deployment instance here. Repository Governance already isolates the implemented REQ-GOV-025 blocking YAML rejection validator on Reactor boundedElastic, but no production deployment or accepted publication is claimed. Co-deployment is an optimization, not a merger of context ownership. Synchronous metadata JDBC and future Git work require separately bounded resources." "Java 21 JVM; Spring Boot 4 target; Reactor boundedElastic used by the implemented validator" "Planned,Partial" {
          containerInstance magrathea.identityAccess
          containerInstance magrathea.namespaceCatalog
          containerInstance magrathea.gitRepository
          containerInstance magrathea.repositoryGovernance
          containerInstance magrathea.sshTransport
          containerInstance magrathea.codeReview
          containerInstance magrathea.webExperience
        }

        deploymentNode "Durable Metadata Volume" "PLANNED: locally attached durable storage contains the single live SQLite database together with its WAL and shared-memory files. Backup, restore, checkpointing, capacity, and filesystem choices require operational verification." "Local durable filesystem/volume; SQLite database, WAL, and SHM files" "Planned" {
          containerInstance magrathea.metadataStore
        }

        deploymentNode "Private Governance Volume" "ACCEPTED DIRECTION / PLANNED: locally attached private persistent storage for the application-owned Governance Git repository. It requires a dedicated service identity, restrictive ownership/mode/umask, canonical-path and symlink defenses, integrity checks, complete-store backup/restore, and single-writer operation unless explicit fencing is designed. It is never mounted or routed as tenant repository storage." "Private durable filesystem/volume; bare Git repository" "Planned,Accepted Direction" {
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
      description "Phase 2 LATE context. REQ-NS-001 has an implementation-informed Namespace Catalog slice; Repository Governance has an implemented-and-validated REQ-GOV-025 rejection slice plus partial pure-domain ProfileSelection and REQ-GOV-026 SemanticPolicyHash support; and an independently built frontend shell/Policy scaffold is component-level implemented and validated. REQ-GOV-026 Gherkin remains not implemented because YAML normalization/shorthand expansion and compiler/evaluator decision/effect equivalence are absent. The frontend does not implement REQ-GOV-021 or any web Gherkin behavior and has no browser adapter, backend API, authentication, E2E path, or Maven serving integration. External HTTPS and Git-over-SSH interactions and every other capability shown at this level remain planned or not implemented. Internal containers are intentionally hidden."
      include collaborator
      include administrator
      include gitClient
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Partial Backend Slices and Frontend Scaffold"
      description "IMPLEMENTATION-INFORMED for REQ-NS-001, the REQ-GOV-025 rejection path, partial pure-domain REQ-GOV-026 SemanticPolicyHash support, and the independently built Browser Frontend scaffold. Frontend evidence is component-level only: frozen pnpm install, formatting, lint, 19 tests, and production build pass for React 19.2.7, TypeScript 6.0.2, and Vite 8.1.4. REQ-GOV-021 and every web Gherkin remain not implemented; no browser adapter, backend API, authentication, E2E path, Maven serving integration, production data, or copied GitHub assets are claimed. REQ-GOV-026 Gherkin also remains not implemented: YAML normalization/shorthand expansion and compiler/evaluator decision/effect equivalence are absent. Accepted publication/binding, REQ-GOV-027, all other governance stories, and the Local Governance Git adapter remain not implemented."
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
      title "C3 Namespace Catalog: REQ-NS-001 Implementation-Informed Slice"
      description "IMPLEMENTATION-INFORMED FOR REQ-NS-001 only. NamespaceCatalogService implements hierarchy/repository command and group repository query use cases. Distinct command/query repository ports and row models are implemented by one SQLite adapter; its synchronous JDBC work runs on a dedicated bounded-elastic scheduler. Authorization, inbound adapters, broader lifecycle and route resolution, production database durability/WAL, Git storage integration, and accepted policy-profile selection during repository creation remain planned or not implemented."
      include magrathea.namespaceCatalog.namespaceCatalogService
      include magrathea.namespaceCatalog.namespaceCatalogCommandPort
      include magrathea.namespaceCatalog.namespaceCatalogQueryPort
      include magrathea.namespaceCatalog.sqliteNamespaceCatalogAdapter
      include magrathea.metadataStore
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
      title "C3 Repository Governance: Validated Rejection and Pure-Domain Slices"
      description "IMPLEMENTED AND VALIDATED for the REQ-GOV-025 rejection path, plus JAVASPEC-VALIDATED PARTIAL PURE-DOMAIN SUPPORT for ProfileSelection and REQ-GOV-026 SemanticPolicyHash. SemanticPolicyHash deterministically hashes lexical-key-ordered, 4-byte big-endian length-delimited UTF-8 keys and values that are already normalized. Focused hash evidence is 1/1, full domain evidence is 2/2, and the full Maven reactor passes. This does not implement REQ-GOV-026 Gherkin: YAML normalization/shorthand expansion and compiler/evaluator decision/effect equivalence are absent. Accepted publication/binding, REQ-GOV-027, every other governance story, projections, broader semantic persistence, and the Local Governance Git adapter remain not implemented. Dataset 0002 CURATED_SFT is provenance, not behavior evidence."
      include magrathea.repositoryGovernance.profileSelection
      include magrathea.repositoryGovernance.semanticPolicyHash
      include magrathea.repositoryGovernance.publicPolicyAuthoringService
      include magrathea.repositoryGovernance.strictPolicyYamlValidator
      include magrathea.repositoryGovernance.profileVersionPublicationPort
      include magrathea.repositoryGovernance.activeProfileBindingPort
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
      title "Runtime: Repository Creation and Policy Bootstrap"
      description "ACCEPTED DIRECTION / PLANNED / NOT IMPLEMENTED. Repository creation requires deliberate selection of an exact immutable profile family/version before writability. Bootstrap is a typed, one-time, idempotent server-mediated proposal bound to stable repository identity, exact binding revision/hash, actor, expected old object IDs, complete candidate ref state, and authorization. The hosted repository becomes active only after conformance and postcondition verification; no temporary policy bypass is used."
      collaborator -> magrathea.webExperience "1. Submit repository creation with an explicitly selected exact profile and seed/import choice" "HTTPS"
      magrathea.webExperience -> magrathea.identityAccess "2. Authenticate and authorize repository creation and profile selection" "In-process application port initially"
      magrathea.webExperience -> magrathea.namespaceCatalog "3. Reserve stable repository identity and enter non-writable provisioning" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "4. Resolve the exact immutable profile and persist the initial binding revision/hash using expected revision semantics" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.gitRepository "5. Provision hosted bare storage and stage the exact seed objects and candidate ref set without advertising writability" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "6. Write staged hosted objects on bounded blocking resources" "JGit/filesystem access"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "7. Evaluate the complete one-time initialization proposal against the pinned policy, exact IDs, actor facts, and current snapshot" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.gitRepository "8. Apply only the accepted exact ref set atomically with expected old IDs and verify the resulting hosted refs" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. Atomically publish and re-read the accepted hosted ref set" "JGit/filesystem access"
      magrathea.namespaceCatalog -> magrathea.repositoryGovernance "10. Record verified bootstrap outcome and activate the binding as a new authoritative revision; uncertainty remains non-writable for reconciliation" "In-process application port initially"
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
      description "The seven backend contexts are planned to be co-deployed in one Java 21/Spring Boot 4 process on one host. The independently built Browser Frontend is not served by Maven, has no browser adapter/API/authentication/E2E path, and therefore has no production deployment instance in this view. Repository Governance has implemented evidence for the REQ-GOV-025 rejection validator and javaspec-validated pure-domain ProfileSelection and SemanticPolicyHash primitives; this does not establish accepted publication, YAML normalization, compilation, evaluation, persistence, or complete REQ-GOV-026 behavior. SQLite, hosted repositories, and planned Governance Git retain separate volume boundaries. This remains a design target, not as-built infrastructure."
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
