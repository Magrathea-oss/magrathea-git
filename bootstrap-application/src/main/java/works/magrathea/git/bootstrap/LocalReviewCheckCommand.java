package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import works.magrathea.git.code.review.application.RecordLocalReviewCheck;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** Accepts a local operator's check result for the supplied source commit while the installation is stopped. */
final class LocalReviewCheckCommand {
    private LocalReviewCheckCommand() {}

    static int execute(String[] args, PrintStream out, PrintStream error) {
        Path directory;
        UUID repository;
        String review;
        ReviewEvidence.CheckReport report;
        try {
            if (args.length != 14 || !args[1].equals("record") || !args[2].equals("--data-dir") || !args[4].equals("--repository")
                    || !args[6].equals("--review") || !args[8].equals("--source") || !args[10].equals("--name") || !args[12].equals("--status")) {
                throw new IllegalArgumentException();
            }
            directory = Path.of(args[3]);
            repository = UUID.fromString(args[5]);
            review = args[7];
            if (!directory.isAbsolute() || !directory.normalize().equals(directory) || !repository.toString().equals(args[5]) || review.isBlank()) {
                throw new IllegalArgumentException();
            }
            report = new ReviewEvidence.CheckReport(args[9],args[11],ReviewEvidence.CheckStatus.valueOf(args[13]));
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: review-check record --data-dir ABSOLUTE_PATH --repository UUID --review PR_ID --source COMMIT --name CHECK --status PENDING|SUCCESS|FAILURE");
            return 2;
        }
        try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
            record(lock.dataDirectory(), repository, review, report);
            out.println("Recorded " + report.name() + " " + report.status() + " for " + report.source());
            return 0;
        } catch (CompletionException failure) {
            if (failure.getCause() instanceof ReviewEvidence.Changed) {
                error.println("The tested commit does not match the current review source.");
                return 3;
            }
        } catch (RuntimeException | IOException unavailable) {
            // The terminal receives no database or filesystem details.
        }
        error.println("Check recording unavailable. Stop the service and verify the installation and review grants.");
        return 1;
    }

    private static void record(Path data, UUID repository, String review, ReviewEvidence.CheckReport report) throws IOException {
        LocalAdministratorRecoveryState.requireCompleteForRuntime(data);
        var catalogFile = data.resolve("namespace-catalog.sqlite");
        var reviewFile = data.resolve("pull-requests.sqlite");
        LocalReviewAccessCommand.verifyDatabase(catalogFile, true);
        LocalReviewAccessCommand.verifyDatabase(reviewFile, true);
        try (var identity = new SqliteLocalCredentialExchangeRepository(data,1,8);
                var catalog = SqliteNamespaceCatalogAdapter.forFile(catalogFile,1,8);
                var store = new SqlitePullRequestRepositoryAdapter(OwnerOnlyProvisioningDataLayout.sqliteUrl(reviewFile),1,8);
                var git = new LocalBareHostedRepositoryReadAdapter(data.resolve(OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY),1,8)) {
            var branches = new HostedReviewBranches(git);
            var operator = new LocalAdministratorPrincipalResolutionService(identity);
            var command = new RecordLocalReviewCheck(operator::resolve, (scope, result) ->
                    catalog.whileReadable(scope.actor(), scope.repository(), () -> {
                        store.reportUnderAdmission(scope, result, branches);
                        return true;
                    }).then());
            command.execute(repository,review,report).toFuture().join();
        }
    }
}
