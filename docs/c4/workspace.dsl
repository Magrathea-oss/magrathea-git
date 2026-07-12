workspace "Magrathea Git" "Phase 1 EARLY architecture model for the planned self-hosted Git collaboration server, using pragmatic command/query separation over one local SQLite metadata database." {

  !identifiers hierarchical

  model {
    collaborator = person "Collaborator" "Develops software, works with repositories and nested groups, and collaborates through pull requests."
    administrator = person "Administrator" "Operates the self-hosted server and administers principals, SSH keys, memberships, groups, and repositories."
    gitClient = softwareSystem "Git Client" "External Git command-line client or compatible developer tool that speaks the Git smart protocol over SSH." "External"

    magrathea = softwareSystem "Magrathea Git" "PLANNED: Self-hosted Git collaboration server with Git-over-SSH, arbitrary-depth groups, pull requests, and an original GitHub-familiar web experience." "Planned" {
      identityAccess = container "Identity and Access" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns principals, SSH public keys, memberships, grants, roles, and current authorization decisions. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. The fixed SSH username 'git' is transport routing data; the accepted public key identifies the principal." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      namespaceCatalog = container "Namespace Catalog" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns the arbitrary-depth group tree, stable group and repository identities, canonical routes, repository catalog metadata, visibility, and lifecycle. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. It does not own Git objects or refs." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      gitRepository = container "Git Repository Service" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns bare-repository provisioning and Git ref/object operations, including upload-pack, receive-pack, queries, diffs, and conditional merge operations. Blocking filesystem, pack, and JGit work is isolated behind bounded execution resources rather than run on reactive event loops. Optional per-repository Git Flow governance is deferred/needs-review and disabled by default; receive-pack retains a future policy-enforcement seam, not an implemented Git Flow component." "Java 21; JGit planned (compatibility/version to verify)" "Planned,Bounded Context"

      sshTransport = container "SSH Transport" "PLANNED EXTRACTABLE RUNTIME UNIT: embedded restricted SSH endpoint. Accepts public-key authentication for the fixed username 'git', permits only upload-pack and receive-pack exec requests, and delegates identity, canonical path resolution, authorization, and Git execution. Embedded SSH library and port topology remain to be selected." "Java 21 embedded SSH endpoint; library TBD" "Planned,Bounded Context"

      codeReview = container "Code Review" "PLANNED EXTRACTABLE BOUNDED CONTEXT: owns pull request identity and lifecycle, discussion/review state, observed source and target tips, mergeability, policy orchestration, and merge audit. Separates task-specific command handling from use-case query handling through behavior-focused persistence ports. Git remains authoritative for branches and commits." "Java 21 bounded context; Spring Boot 4 integration planned" "Planned,Bounded Context"

      webExperience = container "Web Experience" "PLANNED EXTRACTABLE PRESENTATION CONTEXT/BFF: reactive web orchestration for an original GitHub-familiar UI covering repositories, trees, commits, diffs, nested groups, SSH-key management, and pull requests. It delegates authorization to Identity and Access; UI implementation details are not yet selected." "Spring Boot 4 reactive web orchestration, Java 21; UI technology TBD" "Planned,Bounded Context"

      metadataStore = container "SQLite Metadata Database" "PLANNED: one local transactional metadata database on durable storage for principals, keys, memberships and grants, namespace/catalog metadata, pull requests, reviews, and audit records. Command and query adapters use the same database for immediate consistency; this is pragmatic CQRS, not event sourcing, messaging, a generic bus, or separate command/query stores. It is not authoritative for Git objects or refs." "SQLite with WAL; synchronous Xerial JDBC preferred pending Java 21/Spring Boot 4 compatibility verification" "Database,Planned"

      bareRepositoryStore = container "Durable Bare-Repository Storage" "PLANNED: dedicated durable local storage root containing bare Git repositories, objects, packs, and refs for the single-node MVP. Catalog identity and authorization are not derived solely from filesystem paths." "Local durable filesystem; layout TBD" "Database,Planned"
    }

    collaborator -> magrathea.webExperience "Browses code and collaborates through groups and pull requests" "HTTPS"
    collaborator -> gitClient "Runs clone, fetch, and push commands"
    gitClient -> magrathea.sshTransport "Clones, fetches, and pushes using the fixed SSH username 'git'" "Git smart protocol over SSH"
    administrator -> magrathea.webExperience "Administers identities, SSH keys, memberships, groups, and repositories" "HTTPS"

    magrathea.webExperience -> magrathea.identityAccess "Authenticates web sessions and requests authorization decisions" "In-process application port initially"
    magrathea.webExperience -> magrathea.namespaceCatalog "Uses group hierarchy, canonical repository routes, and catalog lifecycle use cases" "In-process application port initially"
    magrathea.webExperience -> magrathea.gitRepository "Queries refs, commits, trees, blobs, and diffs through bounded blocking adapters" "In-process application port initially"
    magrathea.webExperience -> magrathea.codeReview "Uses pull request, discussion, review, and merge use cases" "In-process application port initially"

    magrathea.sshTransport -> magrathea.identityAccess "Maps an accepted public key to a principal and requests current repository/ref authorization" "In-process application port initially"
    magrathea.sshTransport -> magrathea.namespaceCatalog "Resolves a validated canonical namespace/repository path to stable repository identity" "In-process application port initially"
    magrathea.sshTransport -> magrathea.gitRepository "Dispatches authorized upload-pack or receive-pack sessions without invoking a shell" "Git service application port and byte streams"
    magrathea.gitRepository -> magrathea.identityAccess "Reauthorizes current permission for each proposed ref mutation at execution time, and reports the outcome for audit" "In-process application port initially"

    magrathea.namespaceCatalog -> magrathea.gitRepository "Requests idempotent bare-repository provisioning and lifecycle operations" "In-process application port initially"
    magrathea.codeReview -> magrathea.identityAccess "Reauthorizes pull request and target-ref mutations at execution time" "In-process application port initially"
    magrathea.codeReview -> magrathea.namespaceCatalog "Resolves stable source and target repository identities and lifecycle state" "In-process application port initially"
    magrathea.codeReview -> magrathea.gitRepository "Reads tips and diffs and requests a conditional merge/ref update using expected object IDs" "In-process application port initially"

    magrathea.identityAccess -> magrathea.metadataStore "Uses replaceable command-repository and authorization-query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.namespaceCatalog -> magrathea.metadataStore "Uses replaceable catalog command and purpose-specific query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.codeReview -> magrathea.metadataStore "Uses replaceable pull-request command and purpose-specific query adapters behind behavior-focused ports; shared-store updates are immediately visible to queries" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
    magrathea.gitRepository -> magrathea.bareRepositoryStore "Provisions and accesses bare repositories, objects, packs, and refs using bounded blocking execution" "JGit/filesystem access"

    deploymentEnvironment "Production - Planned Single Node" {
      deploymentNode "Single Application Host" "PLANNED MVP: one operator-managed node. High availability, geo-replication, and externalized bounded contexts are deferred." "Server operating system TBD" "Planned" {
        deploymentNode "Magrathea Git Application Process" "PLANNED: one executable Spring Boot process co-deploys the six intentionally extractable contexts for the MVP. Co-deployment is an optimization, not a merger of context ownership. Synchronous metadata JDBC units are offloaded from reactive event loops to a database-specific bounded scheduler, isolated from JGit blocking work." "Java 21 JVM, Spring Boot 4; dedicated bounded database scheduler planned" "Planned" {
          containerInstance magrathea.identityAccess
          containerInstance magrathea.namespaceCatalog
          containerInstance magrathea.gitRepository
          containerInstance magrathea.sshTransport
          containerInstance magrathea.codeReview
          containerInstance magrathea.webExperience
        }

        deploymentNode "Durable Metadata Volume" "PLANNED: locally attached durable storage contains the single live SQLite database together with its WAL and shared-memory files. Backup, restore, checkpointing, capacity, and filesystem choices require operational verification." "Local durable filesystem/volume; SQLite database, WAL, and SHM files" "Planned" {
          containerInstance magrathea.metadataStore
        }

        deploymentNode "Durable Repository Volume" "PLANNED: locally attached durable storage dedicated to bare repositories. Backup, restore, capacity, and filesystem choices require operational decisions." "Durable filesystem/volume, technology TBD" "Planned" {
          containerInstance magrathea.bareRepositoryStore
        }
      }
    }
  }

  views {
    systemContext magrathea "SystemContext" {
      title "C1 System Context: Magrathea Git"
      description "Phase 1 planned context: collaborators and administrators use a self-hosted Git collaboration server through HTTPS and restricted Git-over-SSH. Internal containers are intentionally hidden."
      include collaborator
      include administrator
      include gitClient
      include magrathea
      autoLayout lr
    }

    container magrathea "Containers" {
      title "C2 Containers: Planned Extractable Contexts and Data Stores"
      description "The six application containers are intentionally extractable bounded contexts/runtime units. For the single-node MVP they are planned to be co-deployed in one Spring Boot 4/Java 21 process while retaining ownership boundaries. Commands and queries use separate behavior-focused ports and replaceable adapters over one local SQLite database with immediate consistency; no generic bus, messaging, event sourcing, or split stores are modeled. Durable bare-repository storage separately owns Git objects and refs. Optional per-repository Git Flow governance is deferred/needs-review and disabled by default."
      include collaborator
      include administrator
      include gitClient
      include magrathea.identityAccess
      include magrathea.namespaceCatalog
      include magrathea.gitRepository
      include magrathea.sshTransport
      include magrathea.codeReview
      include magrathea.webExperience
      include magrathea.metadataStore
      include magrathea.bareRepositoryStore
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
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and repository catalog data through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize repository discovery/read for the current principal" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start the authorized upload-pack session on bounded blocking resources" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "9. Read refs, objects, and packs from the bare repository" "JGit/filesystem access"
      autoLayout lr
    }

    dynamic magrathea "SshPush" {
      title "Runtime: SSH Push"
      description "PLANNED representative accepted path. SSH Transport validates the fixed username and strict receive-pack command without a shell. Starting receive-pack does not authorize a ref change: current permission and protected-ref policy are revalidated for each proposed update at execution time, expected-old-ID and force/delete constraints gate ref acceptance, and the decision and outcome are audited. A future policy seam may enforce optional per-repository Git Flow rules, but that mode is deferred/needs-review, disabled by default, and no Git Flow component is implemented or modeled."
      collaborator -> gitClient "1. Run push"
      gitClient -> magrathea.sshTransport "2. Connect as 'git' and request git-receive-pack for a repository path" "Git smart protocol over SSH"
      magrathea.sshTransport -> magrathea.identityAccess "3. Authenticate the public key and map it to a principal" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "4. Read active key and principal data through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.sshTransport -> magrathea.namespaceCatalog "5. Parse the allowlisted command and resolve a canonical path to repository identity" "In-process application port initially"
      magrathea.namespaceCatalog -> magrathea.metadataStore "6. Read canonical namespace and repository catalog data through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.sshTransport -> magrathea.identityAccess "7. Authorize starting receive-pack for the current principal and repository" "In-process application port initially"
      magrathea.sshTransport -> magrathea.gitRepository "8. Start receive-pack processing on bounded blocking resources; ref updates remain unauthorized" "Git service application port and byte streams"
      magrathea.gitRepository -> magrathea.identityAccess "9. Reauthorize current permission for each proposed ref mutation" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "10. Read current grants and authorization inputs through purpose-specific query ports" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "11. Validate objects, expected old IDs, force/delete constraints, and durably apply only accepted ref updates" "JGit/filesystem access"
      magrathea.gitRepository -> magrathea.identityAccess "12. Report the ref-policy decision and update outcome for audit" "In-process application port initially"
      magrathea.identityAccess -> magrathea.metadataStore "13. Record immutable push authorization and ref outcome audit data through a command repository port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      autoLayout lr
    }

    dynamic magrathea "PullRequestMerge" {
      title "Runtime: Pull Request Merge"
      description "PLANNED happy path for a safe merge strategy. Code Review reloads the pull request and observed tips, reauthorizes, resolves stable repository identities, and asks Git Repository Service for a conditional update using expected object IDs. SQLite metadata and Git storage cannot participate in one atomic transaction; failure recovery/reconciliation details remain to be designed."
      collaborator -> magrathea.webExperience "1. Request merge from the pull request page" "HTTPS"
      magrathea.webExperience -> magrathea.codeReview "2. Invoke the merge pull request use case for the authenticated principal" "In-process application port initially"
      magrathea.codeReview -> magrathea.metadataStore "3. Reload lifecycle state, policy state, and observed source/target tips through a purpose-specific query port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      magrathea.codeReview -> magrathea.identityAccess "4. Reauthorize pull request merge and target-ref mutation" "In-process application port initially"
      magrathea.codeReview -> magrathea.namespaceCatalog "5. Resolve stable source and target repository identities and current lifecycle state" "In-process application port initially"
      magrathea.codeReview -> magrathea.gitRepository "6. Re-read tips, evaluate mergeability, and request conditional merge/ref update" "In-process application port initially"
      magrathea.gitRepository -> magrathea.bareRepositoryStore "7. Read objects and atomically update the target ref only if expected IDs still match" "JGit/filesystem access"
      magrathea.codeReview -> magrathea.metadataStore "8. Record merged lifecycle state and immutable merge audit data through a command repository port" "Synchronous Xerial JDBC on dedicated bounded database scheduler (preferred/planned; compatibility to verify)"
      autoLayout lr
    }

    deployment magrathea "Production - Planned Single Node" "SingleNodeDeployment" {
      title "Deployment: Planned Single-Node MVP"
      description "The six extractable application contexts are co-deployed in one Java 21/Spring Boot 4 process on one host. One SQLite metadata database and its WAL/SHM files reside on local durable storage; preferred synchronous Xerial JDBC access runs behind a dedicated bounded database scheduler, pending Java 21/Spring Boot 4 compatibility verification. Bare Git repositories use separate durable local storage. This is a design target, not as-built infrastructure."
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
