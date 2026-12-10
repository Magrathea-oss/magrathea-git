package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import works.magrathea.git.code.review.application.EnableLocalReviewAccess;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;

/** Offline composition root for a new single-operator development review installation. */
final class LocalReviewSampleCommand {
    private static final Set<String> INITIAL_FILES = Set.of(".installation.lock", ".installation.lock.owner",
            SqliteLocalAdministratorRepository.DATABASE_FILENAME, InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME);

    private LocalReviewSampleCommand() {}

    static int execute(String[] args, PrintStream out, PrintStream error) {
        Path directory;
        try {
            if (args.length != 4 || !"prepare".equals(args[1]) || !"--data-dir".equals(args[2])) {
                throw new IllegalArgumentException();
            }
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: review-sample prepare --data-dir ABSOLUTE_PATH");
            return 2;
        }
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            Path root = lock.dataDirectory();
            try (var entries = Files.list(root)) {
                if (entries.anyMatch(path -> !INITIAL_FILES.contains(path.getFileName().toString())
                        || !Files.isRegularFile(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                        || !Files.isRegularFile(root.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME),
                                java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                    error.println("Preparing a review sample requires a fresh installation with a local administrator.");
                    return 3;
                }
            }
            LocalAdministratorRecoveryState.requireCompleteForRuntime(root);
            Path hosted = root.resolve("hosted-repositories");
            Path privateGit = root.resolve("governance.git");
            String catalogUrl = OwnerOnlyProvisioningDataLayout.sqliteUrl(root.resolve("namespace-catalog.sqlite"));
            try (var profile = LocalReviewSampleCommand.class.getResourceAsStream(
                         "/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml");
                    var identity = new SqliteLocalCredentialExchangeRepository(root, 1, 8);
                    var catalog = SqliteNamespaceCatalogAdapter.forFile(root.resolve("namespace-catalog.sqlite"), 1, 8);
                    var creationJournal = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(catalogUrl, 1, 8);
                    var governance = new LocalBareGovernanceGitStore(privateGit);
                    var provenance = new SqliteBootstrapProvenanceStore(catalogUrl, 1, 8);
                    var bootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hosted);
                    var git = new LocalBarePullRequestMergeAdapter(hosted);
                    var reviews = new SqlitePullRequestRepositoryAdapter(OwnerOnlyProvisioningDataLayout.sqliteUrl(root.resolve("pull-requests.sqlite")), 1, 8)) {
                if (profile == null) throw new IOException("Packaged review policy is missing");
                var operator = new LocalAdministratorPrincipalResolutionService(identity);
                var groups = new GroupCatalogService(catalog, catalog, new LocalGroupCatalogAuthorizationPort(identity),
                        catalog, catalog, catalog, catalog, catalog);
                var namespace = new DevelopmentReviewSample.Catalog(groups, new NamespaceCatalogService(catalog, catalog),
                        catalog, catalog, catalog);
                var access = new EnableLocalReviewAccess(operator::resolve, (actor, id) ->
                        catalog.whileGovernedAndReadable(actor.toString(), id, () -> reviews.enableReviewAccess(id, actor)));
                var sample = new DevelopmentReviewSample(namespace, governance, provenance, bootstrap, git, access);
                OwnerOnlyProvisioningDataLayout.ensureRegularFile(root.resolve("pull-requests.sqlite"));
                // The OS-local entry point holds the lock through the terminal application result.
                var repository = sample.prepare(operator, new String(profile.readAllBytes(), StandardCharsets.UTF_8))
                        .flatMap(id -> creationJournal.initialize().thenReturn(id))
                        .toFuture().join();
                OwnerOnlyProvisioningDataLayout.secureTree(hosted);
                OwnerOnlyProvisioningDataLayout.secureTree(privateGit);
                out.println("Prepared development/review-sample");
                out.println("Repository: " + repository);
                return 0;
            }
        } catch (IOException | RuntimeException failure) {
            error.println("Review sample preparation failed. Use a fresh, stopped development installation.");
            return 4;
        }
    }
}
