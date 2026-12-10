package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.UUID;
import java.sql.SQLException;
import reactor.core.publisher.Mono;
import java.util.concurrent.CompletionException;
import works.magrathea.git.code.review.application.EnableLocalReviewAccess;
import works.magrathea.git.code.review.application.ManageLocalMergePermission;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** Stopped-service OS entry point. The installation owner supplies one repository, the identity store supplies the operator. */
final class LocalReviewAccessCommand {
    private LocalReviewAccessCommand() {}

    private enum Action { ENABLE_REVIEW, GRANT_MERGE, REVOKE_MERGE }

    static int execute(String[] args, PrintStream out, PrintStream error) {
        Path directory;
        UUID repository;
        Action action;
        try {
            if (args.length != 6 || !"--data-dir".equals(args[2])
                    || !"--repository".equals(args[4])) throw new IllegalArgumentException();
            action = switch (args[1]) {
                case "enable" -> Action.ENABLE_REVIEW;
                case "enable-merge" -> Action.GRANT_MERGE;
                case "disable-merge" -> Action.REVOKE_MERGE;
                default -> throw new IllegalArgumentException();
            };
            directory = Path.of(args[3]);
            repository = UUID.fromString(args[5]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory) || !repository.toString().equals(args[5])) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: review-access {enable|enable-merge|disable-merge} --data-dir ABSOLUTE_PATH --repository REPOSITORY_UUID");
            return 2;
        }
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            out.println(changePermission(lock.dataDirectory(), repository, action) + repository);
            return 0;
        } catch (CompletionException failure) {
            if (failure.getCause() instanceof GroupCatalogResourceNotFoundException) {
                error.println("Repository unavailable to the local operator.");
                return 3;
            }
        } catch (RuntimeException | IOException unavailable) {
            // Report the same operational failure without disclosing storage or identity details.
        }
        error.println("Review access unavailable. Stop the service and check the installation directory.");
        return 4;
    }

    private static String changePermission(Path directory, UUID repository, Action action) throws IOException {
        LocalAdministratorRecoveryState.requireCompleteForRuntime(directory);
        Path catalogFile = directory.resolve("namespace-catalog.sqlite");
        Path reviewFile = directory.resolve("pull-requests.sqlite");
        if (action != Action.REVOKE_MERGE) verifyDatabase(catalogFile, true);
        verifyDatabase(reviewFile, false);
        try (var identity = new SqliteLocalCredentialExchangeRepository(directory, 1, 8);
                var catalog = SqliteNamespaceCatalogAdapter.forFile(catalogFile, 1, 8)) {
            var operator = new LocalAdministratorPrincipalResolutionService(identity);
            if (action == Action.ENABLE_REVIEW) {
                try (var reviews = new SqlitePullRequestRepositoryAdapter(OwnerOnlyProvisioningDataLayout.sqliteUrl(reviewFile), 1, 8)) {
                    var command = new EnableLocalReviewAccess(operator::resolve, (actor, id) ->
                            catalog.whileReadable(actor.toString(), id, () -> {
                                OwnerOnlyProvisioningDataLayout.ensureRegularFile(reviewFile);
                                return reviews.enableReviewAccess(id, actor);
                            }));
                    var result = command.execute(repository).toFuture().join();
                    return result == EnableLocalReviewAccess.Result.ENABLED ? "Code Review enabled for " : "Code Review already enabled for ";
                }
            }
            try (var store = new SqlitePullRequestMergeStore(OwnerOnlyProvisioningDataLayout.sqliteUrl(reviewFile), 1, 8)) {
                var permissions = new ManageLocalMergePermission.Permissions() {
                    @Override public boolean grantUnderAdmission(UUID actor, UUID id) throws IOException, SQLException {
                        OwnerOnlyProvisioningDataLayout.ensureRegularFile(reviewFile);
                        return store.grantMergePermission(actor, id);
                    }

                    @Override public Mono<Boolean> revoke(UUID actor, UUID id) {
                        return Files.notExists(reviewFile, LinkOption.NOFOLLOW_LINKS) ? Mono.just(false) : store.revokeMergePermission(actor, id);
                    }
                };
                var command = new ManageLocalMergePermission(operator::resolve, (actor, id, effect) ->
                        catalog.whileGovernedAndReadable(actor.toString(), id, effect), permissions);
                boolean grant = action == Action.GRANT_MERGE;
                // This stopped-service CLI owns the calling thread and the lock through the terminal result.
                boolean changed = command.change(repository, grant).toFuture().join();
                return "Merge permission " + (changed ? "" : "already ") + (grant ? "enabled for " : "disabled for ");
            }
        }
    }

    static void verifyDatabase(Path database, boolean required) throws IOException {
        var owner = Files.getOwner(database.getParent(), LinkOption.NOFOLLOW_LINKS);
        var permissions = PosixFilePermissions.fromString("rw-------");
        for (var suffix : List.of("", "-journal", "-wal", "-shm")) {
            var path = database.resolveSibling(database.getFileName() + suffix);
            if ((!required || !suffix.isEmpty()) && Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) continue;
            var attributes = Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || !attributes.owner().equals(owner) || !attributes.permissions().equals(permissions)
                    || !Integer.valueOf(1).equals(Files.getAttribute(path, "unix:nlink", LinkOption.NOFOLLOW_LINKS))) {
                throw new IOException("Expected an owner-only SQLite file");
            }
        }
    }
}
