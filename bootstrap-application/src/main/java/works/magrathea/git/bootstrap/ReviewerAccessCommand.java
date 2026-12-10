package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ManageReviewerAccess;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteExternalPrincipalBindingRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** OS-owner administration of an existing external principal's catalog read and individual review assignment. */
final class ReviewerAccessCommand {
    static int execute(String[] args, PrintStream out, PrintStream error) {
        ManageReviewerAccess.Change change;
        Path directory;
        UUID repository, reviewer;
        String review;
        try {
            if (args.length < 8 || !"--data-dir".equals(args[2]) || !"--repository".equals(args[4])
                    || !"--principal".equals(args[6])) throw new IllegalArgumentException();
            change = switch (args[1]) {
                case "allow-read" -> ManageReviewerAccess.Change.ALLOW_READ;
                case "remove-read" -> ManageReviewerAccess.Change.REMOVE_READ;
                case "assign" -> ManageReviewerAccess.Change.ASSIGN;
                case "unassign" -> ManageReviewerAccess.Change.UNASSIGN;
                default -> throw new IllegalArgumentException();
            };
            boolean individual = change == ManageReviewerAccess.Change.ASSIGN || change == ManageReviewerAccess.Change.UNASSIGN;
            if (args.length != (individual ? 10 : 8) || (individual && (!"--review".equals(args[8]) || args[9].isBlank()))) {
                throw new IllegalArgumentException();
            }
            review = individual ? args[9] : null;
            directory = Path.of(args[3]);
            repository = UUID.fromString(args[5]);
            reviewer = UUID.fromString(args[7]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)
                    || !repository.toString().equals(args[5]) || !reviewer.toString().equals(args[7])) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: reviewer-access {allow-read|remove-read|assign|unassign} --data-dir ABSOLUTE_PATH --repository UUID --principal UUID [--review PR_ID]");
            return 2;
        }
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            boolean changed = apply(lock.dataDirectory(), change, repository, reviewer, review);
            out.println(changed ? "Reviewer access updated." : "Reviewer access already in the requested state.");
            return 0;
        } catch (RuntimeException | IOException unavailable) {
            error.println("Reviewer access unavailable. Check the installation lock, principal, repository and review.");
            return 4;
        }
    }

    private static boolean apply(Path data, ManageReviewerAccess.Change change, UUID repository, UUID reviewer, String review) throws IOException {
        LocalAdministratorRecoveryState.requireCompleteForRuntime(data);
        var catalogFile = data.resolve("namespace-catalog.sqlite");
        var reviewsFile = data.resolve("pull-requests.sqlite");
        if (change == ManageReviewerAccess.Change.ALLOW_READ || change == ManageReviewerAccess.Change.ASSIGN) {
            LocalReviewAccessCommand.verifyDatabase(data.resolve("oidc-bindings.sqlite"), true);
        }
        if (change != ManageReviewerAccess.Change.UNASSIGN) LocalReviewAccessCommand.verifyDatabase(catalogFile, true);
        if (review != null) LocalReviewAccessCommand.verifyDatabase(reviewsFile, true);
        try (var identity = new SqliteLocalCredentialExchangeRepository(data, 1, 8);
                var catalog = new SqliteNamespaceCatalogAdapter(OwnerOnlyProvisioningDataLayout.existingSqliteUrl(catalogFile), 1, 8);
                var store = new SqlitePullRequestRepositoryAdapter(OwnerOnlyProvisioningDataLayout.existingSqliteUrl(reviewsFile), 1, 8)) {
            var owner = new LocalAdministratorPrincipalResolutionService(identity);
            var command = new ManageReviewerAccess(owner::resolve, id -> Mono.using(
                    () -> new SqliteExternalPrincipalBindingRepository(data.resolve("oidc-bindings.sqlite"),1,8),
                    bindings -> bindings.hasActiveBinding(id), SqliteExternalPrincipalBindingRepository::close),
                    new ManageReviewerAccess.Permissions() {
                        public Mono<Boolean> repositoryRead(UUID ownerId, UUID principal, UUID repo, boolean enable) {
                            return catalog.changeDirectReviewerRead(ownerId, principal, repo, enable);
                        }
                        public Mono<Boolean> assign(UUID ownerId, ReviewEvidence.Scope scope) {
                            return catalog.whileReadable(scope.actor(), scope.repository(), () -> store.assignReviewerUnderAdmission(ownerId, scope));
                        }
                        public Mono<Boolean> unassign(ReviewEvidence.Scope scope) { return store.unassignReviewer(scope); }
                    });
            return command.change(change, reviewer, repository, review).toFuture().join();
        }
    }
}
