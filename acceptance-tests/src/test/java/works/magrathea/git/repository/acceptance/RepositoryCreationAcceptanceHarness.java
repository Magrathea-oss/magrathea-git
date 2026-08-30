package works.magrathea.git.repository.acceptance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.git.repository.application.CreateRepositoryCollaborationCommand;
import works.magrathea.git.git.repository.application.CreateRepositoryCollaborationUseCase;
import works.magrathea.git.git.repository.application.GovernedCatalogCreation;
import works.magrathea.git.git.repository.application.RepositoryCollaborationCreation;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.governance.application.CreateGovernedRepositoryCommand;
import works.magrathea.git.governance.application.CreateGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.ExactRepositoryBinding;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.acceptance.StableNamespaceGroupFixture;
import works.magrathea.git.namespace.catalog.application.CurrentGroupRepositoryCreationAuthorization;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

final class RepositoryCreationAcceptanceHarness {

    private static final String SSH_HOST = "git.magrathea.test";
    private static final int SSH_PORT = 2222;

    private Path database;
    private SqliteNamespaceCatalogAdapter catalogSqlite;
    private NamespaceCatalogService catalog;
    private LocalBareGovernanceGitStore governanceGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private CreateRepositoryCollaborationUseCase createRepository;
    private PublishedProfileVersion selectedProfile;
    private RepositoryCollaborationCreation creation;
    private String authorizedPrincipal;
    private NamespacePath authorizedGroup;

    void start() throws IOException {
        database = Files.createTempFile("req-repo-001-", ".sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        catalogSqlite.initialize().block();
        catalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);

        Path scenario = Path.of("target", "req-repo-001", UUID.randomUUID().toString());
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                scenario.resolve("hosted"), 1, 16);

        var governedCreation = new CreateGovernedRepositoryUseCase(
                new CurrentGroupRepositoryCreationAuthorization(
                        catalogSqlite, catalogSqlite),
                catalog,
                (family, version) -> governanceGit.resolve(family, version)
                        .map(profile -> new ExactInstalledProfile(
                                profile.family(), profile.version(), profile.semanticHash())),
                binding -> governanceGit.create(toStoredBinding(binding))
                        .map(RepositoryCreationAcceptanceHarness::toExactBinding));
        createRepository = new CreateRepositoryCollaborationUseCase(
                command -> governedCreation.create(new CreateGovernedRepositoryCommand(
                                command.principalId(),
                                path(command.groupPath()),
                                command.repositoryName(),
                                command.profileFamily(),
                                command.profileVersion(),
                                command.semanticHash()))
                        .map(governed -> new GovernedCatalogCreation(
                                governed.repositoryId(),
                                governed.canonicalPath(),
                                governed.writeState())),
                hostedRepositories,
                SSH_HOST,
                SSH_PORT);
    }

    void stop() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedRepositories != null) hostedRepositories.close();
        if (governanceGit != null) governanceGit.close();
        if (catalogSqlite != null) catalogSqlite.close();
        if (database != null) Files.deleteIfExists(database);
    }

    void createGroup(String canonicalPath) {
        catalog.createHierarchy(path(canonicalPath)).block();
        StableNamespaceGroupFixture.ensure(catalogSqlite, path(canonicalPath));
    }

    void authorizeRepositoryCreation(String principalId, String canonicalGroupPath) {
        authorizedPrincipal = principalId;
        authorizedGroup = path(canonicalGroupPath);
        NamespacePath ancestor = new NamespacePath(List.of(
                authorizedGroup.segments().getFirst()));
        var ancestorGroupId = StableNamespaceGroupFixture.ensure(
                catalogSqlite, ancestor);
        var authorizedGroupId = StableNamespaceGroupFixture.ensure(
                catalogSqlite, authorizedGroup);
        catalogSqlite.saveCurrentGroupPermissionGrant(
                        new CurrentGroupPermissionGrantRow(
                                principalId,
                                ancestorGroupId,
                                RepositoryPermission.REPOSITORY_CREATE))
                .then(catalogSqlite.saveCurrentGroupPermissionGrant(
                        new CurrentGroupPermissionGrantRow(
                                principalId,
                                authorizedGroupId,
                                RepositoryPermission.REPOSITORY_CREATE)))
                .block();
        var selectedGroupId = catalogSqlite.findNearestCurrentGroupPermission(
                        principalId,
                        authorizedGroupId,
                        RepositoryPermission.REPOSITORY_CREATE)
                .block();
        requireEqual(authorizedGroupId, selectedGroupId,
                "deepest current positive creation grant");
    }

    void selectExactInstalledProfile(String principalId) {
        requireEqual(authorizedPrincipal, principalId,
                "authorized principal selecting governance profile");
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(profile -> profile.family().equals("magrathea:classic")
                        && profile.version().equals("1.0.0"))
                .single()
                .block();
        selectedProfile = new PublishProfileVersionUseCase(
                        new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer",
                        bundled.family(),
                        bundled.version(),
                        bundled.yaml()))
                .block();
    }

    void createRepository(String principalId, String repositoryName) {
        requireEqual(authorizedPrincipal, principalId, "authorized principal");
        if (authorizedGroup == null || selectedProfile == null || repositoryName.isBlank()) {
            throw new AssertionError("Repository creation prerequisites are incomplete");
        }
        creation = createRepository.create(new CreateRepositoryCollaborationCommand(
                        principalId,
                        authorizedGroup.canonicalPath(),
                        repositoryName,
                        selectedProfile.family(),
                        selectedProfile.version(),
                        selectedProfile.semanticHash()))
                .block();
        if (creation == null) {
            throw new AssertionError("Repository collaboration creation returned no result");
        }
    }

    void requireCatalogRepository(String canonicalPath) {
        var repository = catalogSqlite.findRepositoryByCanonicalPath(path(canonicalPath)).block();
        var metadata = catalogSqlite.findGovernanceByCanonicalPath(canonicalPath).block();
        if (repository == null || metadata == null) {
            throw new AssertionError("Durable catalog metadata is absent for " + canonicalPath);
        }
        requireEqual(creation.repositoryId(), repository.repositoryId(), "catalog repository UUID");
        requireEqual(creation.repositoryId(), metadata.repositoryId(), "governance metadata UUID");
        requireEqual(canonicalPath, repository.canonicalPath().canonicalPath(), "catalog path");
        requireEqual(canonicalPath, metadata.canonicalPath(), "governance metadata path");
        requireEqual(canonicalPath, creation.canonicalPath(), "creation result path");
        requireEqual(selectedProfile.family(), metadata.lifetimeGovernanceFamily(),
                "immutable lifetime profile family");

        RepositoryProfileBinding binding = governanceGit
                .resolve(creation.repositoryId().toString())
                .block();
        requireEqual(creation.repositoryId().toString(), binding.repositoryId(),
                "authoritative binding repository UUID");
        requireEqual(1L, binding.revision(), "authoritative binding revision");
        requireEqual(selectedProfile.family(), binding.family(), "exact binding family");
        requireEqual(selectedProfile.version(), binding.version(), "exact binding version");
        requireEqual(selectedProfile.semanticHash(), binding.semanticHash(),
                "exact binding semantic hash");
        requireEqual(2, governanceGit.commitCount().block(),
                "profile publication plus binding commit count");
    }

    void requireFixedTransportUsername(String username) {
        requireEqual("git", username, "scenario transport username");
        requireEqual(username, creation.sshCloneLocation().username(),
                "structured clone transport username");
        requireEqual(SSH_HOST, creation.sshCloneLocation().host(), "configured SSH host");
        requireEqual(SSH_PORT, creation.sshCloneLocation().port(), "configured SSH port");
        requireEqual(creation.canonicalPath() + ".git",
                creation.sshCloneLocation().repositoryPath(), "structured SSH repository path");
        requireEqual("ssh://git@" + SSH_HOST + ":" + SSH_PORT + "/"
                        + creation.canonicalPath() + ".git",
                creation.sshCloneLocation().uri(), "structured SSH clone URI");
    }

    void requirePendingBootstrapState() {
        requireEqual(CreateGovernedRepositoryUseCase.GOVERNANCE_BOOTSTRAP_PENDING,
                creation.writeState(), "creation result write state");
        var metadata = catalogSqlite
                .findGovernanceByCanonicalPath(creation.canonicalPath())
                .block();
        requireEqual(CreateGovernedRepositoryUseCase.GOVERNANCE_BOOTSTRAP_PENDING,
                metadata.writeState(), "authoritative catalog write state");

        var replay = hostedRepositories.provision(creation.repositoryId()).block();
        requireEqual(creation.repositoryId(), replay.repositoryId(),
                "idempotent stable-ID provisioning result");
        Path gitDirectory = hostedRepositories.repositoryDirectory(creation.repositoryId());
        String expectedDirectoryName = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(creation.repositoryId().toString()
                        .getBytes(StandardCharsets.UTF_8))
                + ".git";
        requireEqual(expectedDirectoryName, gitDirectory.getFileName().toString(),
                "stable UUID filesystem mapping");

        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build()) {
            require(repository.isBare(), "real bare hosted repository");
            requireEqual(1L, repository.getConfig().getLong(
                    "core", null, "repositoryFormatVersion", 0),
                    "repository format version");
            requireEqual("reftable", repository.getConfig().getString(
                    "extensions", null, "refStorage"), "ref storage");
            require(repository.getRefDatabase().performsAtomicTransactions(),
                    "reftable atomic ref capability");
            var head = repository.exactRef(Constants.HEAD);
            require(head != null && head.isSymbolic(), "symbolic unborn HEAD");
            requireEqual(Constants.R_HEADS + "main", head.getTarget().getName(),
                    "default HEAD target");
            require(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty(),
                    "uninitialized tenant refs");
            require(repository.getObjectDatabase().exists(), "real hosted object database");
            require(noTenantObjects(gitDirectory.resolve("objects")),
                    "uninitialized tenant objects");
        } catch (IOException failure) {
            throw new AssertionError("Cannot inspect provisioned hosted repository", failure);
        }
    }

    private static RepositoryProfileBinding toStoredBinding(ExactRepositoryBinding binding) {
        return new RepositoryProfileBinding(
                binding.repositoryId(),
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash());
    }

    private static ExactRepositoryBinding toExactBinding(RepositoryProfileBinding binding) {
        return new ExactRepositoryBinding(
                binding.repositoryId(),
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash());
    }

    private static boolean noTenantObjects(Path objectsDirectory) throws IOException {
        try (var entries = Files.walk(objectsDirectory)) {
            return entries.noneMatch(Files::isRegularFile);
        }
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
