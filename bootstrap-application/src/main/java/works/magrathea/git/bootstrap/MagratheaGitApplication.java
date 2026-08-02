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
        if (result.osLocalCommand() && result.exitCode() != LocalAdminCommand.SUCCESS) {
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
