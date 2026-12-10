package works.magrathea.git.bootstrap;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import works.magrathea.git.identity.access.application.ManageExternalPrincipalBinding;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteExternalBindingAdministration;
import works.magrathea.git.identity.access.infrastructure.TrustedOidcIssuerClient;

/** OS-local adapter for an operator managing the installation's OIDC binding store. */
final class ExternalBindingCommand {
    static int execute(String[] args, PrintStream out, PrintStream error) {
        Path directory;
        ExternalSubjectKey pair;
        try {
            if (args.length != 8 || !("enable".equals(args[1]) || "disable".equals(args[1]))
                    || !"--data-dir".equals(args[2]) || !"--issuer".equals(args[4]) || !"--subject".equals(args[6])) {
                throw new IllegalArgumentException();
            }
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.equals(directory.normalize())
                    || args[7].isEmpty() || !StandardCharsets.UTF_8.newEncoder().canEncode(args[7])) {
                throw new IllegalArgumentException();
            }
            pair = new ExternalSubjectKey(TrustedOidcIssuerClient.requireExactIssuer(args[5]), args[7]);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: oidc-binding {enable|disable} --data-dir ABSOLUTE_PATH --issuer HTTPS_ISSUER --subject EXACT_SUBJECT");
            return 2;
        }
        try (var lock = OwnerOnlyInstallationLock.acquire(directory);
                var store = new SqliteExternalBindingAdministration(lock)) {
            var bindings = new ManageExternalPrincipalBinding(store);
            if ("enable".equals(args[1])) {
                out.println(bindings.enable(pair).toFuture().join());
            } else {
                bindings.disable(pair).toFuture().join();
            }
            return 0;
        } catch (RuntimeException unavailable) {
            error.println("External binding unavailable. Check the installation lock and owner-only binding store.");
            return 4;
        }
    }
}
