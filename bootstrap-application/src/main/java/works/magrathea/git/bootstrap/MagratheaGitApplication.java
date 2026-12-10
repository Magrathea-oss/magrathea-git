package works.magrathea.git.bootstrap;

import java.io.InputStream;
import java.io.PrintStream;
import java.util.Objects;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(scanBasePackages = "works.magrathea.git")
@ConfigurationPropertiesScan(basePackages = "works.magrathea.git.bootstrap")
public class MagratheaGitApplication {

    public static void main(String[] args) {
        LaunchResult result = launch(
                args,
                System.in,
                () -> System.console() == null ? null : System.console().readPassword(),
                System.out,
                System.err,
                () -> SpringApplication.run(MagratheaGitApplication.class, args));
        if (result.osLocalCommand()) {
            System.exit(result.exitCode());
        }
    }

    /** Routes OS-local commands before Spring can enter web-service startup. */
    public static LaunchResult launch(
            String[] args,
            InputStream standardInput,
            ConsoleSecretSource consoleSecretSource,
            PrintStream standardOutput,
            PrintStream standardError,
            Runnable webStartup) {
        Objects.requireNonNull(webStartup, "webStartup");
        LocalAdminCommand localAdmin = new LocalAdminCommand();
        if (localAdmin.accepts(args)) {
            return new LaunchResult(
                    true,
                    localAdmin.execute(
                            args,
                            standardInput,
                            consoleSecretSource,
                            standardOutput,
                            standardError));
        }
        if (args != null && args.length > 0 && "reviewer-access".equals(args[0])) {
            return new LaunchResult(true, ReviewerAccessCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "oidc-binding".equals(args[0])) {
            return new LaunchResult(true, ExternalBindingCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "review-check".equals(args[0])) {
            return new LaunchResult(true, LocalReviewCheckCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "review-access".equals(args[0])) {
            return new LaunchResult(true, LocalReviewAccessCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "review-sample".equals(args[0])) {
            return new LaunchResult(true, LocalReviewSampleCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "git-import".equals(args[0])) {
            if (args.length > 1 && "capture-source".equals(args[1])) {
                return new LaunchResult(true, GitImportSourceCaptureCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "verify-bundle".equals(args[1])) {
                return new LaunchResult(true, GitImportBundleVerificationCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "plan-transfer".equals(args[1])) {
                return new LaunchResult(true, GitImportTransferPlanCommand.execute(args, standardOutput, standardError));
            }
            return new LaunchResult(true, GitImportInventoryCommand.execute(args, standardOutput, standardError));
        }
        if (args != null && args.length > 0 && "catalog".equals(args[0])) {
            if (args.length > 1 && "inventory-legacy-repositories".equals(args[1])) {
                return new LaunchResult(true, CatalogLegacyRepositoryInventoryCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "admit-legacy-repository".equals(args[1])) {
                return new LaunchResult(true, CatalogLegacyRepositoryAdmissionCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "migrate-legacy-groups".equals(args[1])) {
                return new LaunchResult(true, CatalogLegacyGroupMigrationCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "migrate-group-grants".equals(args[1])) {
                return new LaunchResult(true, CatalogGroupGrantMigrationCommand.execute(args, standardOutput, standardError));
            }
            if (args.length > 1 && "release-sibling-reservation".equals(args[1])) {
                return new LaunchResult(true, CatalogReservationReleaseCommand.execute(args, standardOutput, standardError));
            }
            return new LaunchResult(true, CatalogInspectionCommand.execute(args, standardOutput, standardError));
        }
        if (SshGitEnrollLocalKeyCommand.accepts(args)) {
            return new LaunchResult(true, SshGitEnrollLocalKeyCommand.execute(args, standardOutput, standardError));
        }
        SshGitProvisionCommand sshGitProvisioning = new SshGitProvisionCommand();
        if (sshGitProvisioning.accepts(args)) {
            return new LaunchResult(
                    true,
                    sshGitProvisioning.execute(
                            args,
                            standardInput,
                            standardOutput,
                            standardError));
        }
        webStartup.run();
        return new LaunchResult(false, 0);
    }

    public record LaunchResult(boolean localAdminCommand, int exitCode) {
        /** True when any stopped-service OS-local command was selected before Spring startup. */
        public boolean osLocalCommand() {
            return localAdminCommand;
        }
    }
}
