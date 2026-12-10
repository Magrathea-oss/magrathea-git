package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import works.magrathea.git.identity.access.domain.SshPublicKey;

/** OS-local adapter for enrolling one OpenSSH public key for the existing LOCAL administrator. */
final class SshGitEnrollLocalKeyCommand {
    private SshGitEnrollLocalKeyCommand() {}

    static boolean accepts(String[] arguments) {
        return arguments != null && arguments.length >= 2
                && "ssh-git".equals(arguments[0]) && "enroll-local-key".equals(arguments[1]);
    }

    static int execute(String[] arguments, PrintStream output, PrintStream error) {
        Path dataDirectory;
        SshPublicKey key;
        try {
            if (arguments.length != 6 || !"--data-dir".equals(arguments[2]) || !"--public-key-file".equals(arguments[4])) {
                throw new IllegalArgumentException("Unexpected enrollment arguments");
            }
            dataDirectory = Path.of(arguments[3]);
            if (!dataDirectory.isAbsolute() || !dataDirectory.equals(dataDirectory.normalize())) {
                throw new IllegalArgumentException("Expected an absolute normalized installation path");
            }
            key = SshGitProvisionCommand.readExactlyOneOpenSshPublicKey(Path.of(arguments[5]));
        } catch (IOException | GeneralSecurityException | RuntimeException invalid) {
            error.println("Usage: ssh-git enroll-local-key --data-dir ABSOLUTE_PATH --public-key-file ABSOLUTE_PATH");
            return SshGitProvisionCommand.INVALID_INVOCATION;
        }

        try {
            var administrator = StoppedServiceLocalSshKeyEnrollment.enroll(dataDirectory, key);
            if (administrator == null) {
                error.println("LOCAL administrator SSH key enrollment was refused.");
                return SshGitProvisionCommand.PROVISIONING_REFUSED;
            }
            output.println("SSH public key enrolled for: " + administrator);
            return SshGitProvisionCommand.SUCCESS;
        } catch (RuntimeException unavailable) {
            error.println("LOCAL administrator SSH key enrollment is unavailable. Check the installation lock and owner-only data.");
            return SshGitProvisionCommand.INFRASTRUCTURE_UNAVAILABLE;
        }
    }
}
