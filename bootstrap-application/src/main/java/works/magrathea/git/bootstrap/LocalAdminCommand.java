package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import works.magrathea.git.identity.access.application.InitializeLocalAdministratorCommand;
import works.magrathea.git.identity.access.application.RecoverLocalAdministratorCommand;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorInfrastructureException;
import works.magrathea.git.identity.access.infrastructure.OfflineLocalAdministratorInitializationSession;
import works.magrathea.git.identity.access.infrastructure.OfflineLocalAdministratorRecoverySession;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorInitializationRejectedException;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryRejectedException;

/** Thin OS-local adapter: extract arguments/secret, delegate to the use case, emit a stable outcome. */
public final class LocalAdminCommand {

    public static final int SUCCESS = 0;
    public static final int INVALID_INVOCATION = 2;
    public static final int INITIALIZATION_REFUSED = 3;
    public static final int INFRASTRUCTURE_UNAVAILABLE = 4;

    private static final int MAX_SECRET_UTF16_UNITS = 256;

    public boolean accepts(String[] arguments) {
        return arguments != null
                && arguments.length >= 1
                && "local-admin".equals(arguments[0]);
    }

    public int execute(
            String[] arguments,
            InputStream standardInput,
            ConsoleSecretSource consoleSecretSource,
            PrintStream standardOutput,
            PrintStream standardError) {
        Objects.requireNonNull(standardInput, "standardInput");
        Objects.requireNonNull(standardOutput, "standardOutput");
        Objects.requireNonNull(standardError, "standardError");

        Invocation invocation;
        try {
            invocation = Invocation.parse(arguments);
        } catch (RuntimeException invalidInvocation) {
            standardError.println(invalidInvocationMessage(arguments));
            return INVALID_INVOCATION;
        }

        char[] suppliedSecret = null;
        try {
            suppliedSecret = invocation.secretFromStdin()
                    ? readSecretFromStdin(standardInput)
                    : readSecretFromConsole(consoleSecretSource);
            if (invocation.operation() == Operation.INITIALIZE) {
                initialize(invocation, suppliedSecret);
                standardOutput.println("Local administrator initialized.");
            } else {
                recover(invocation, suppliedSecret);
                standardOutput.println("Local administrator recovered.");
            }
            return SUCCESS;
        } catch (ExecutionException failure) {
            return respondToFailure(
                    invocation.operation(), failure.getCause(), standardError);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            standardError.println(unavailableMessage(invocation.operation()));
            return INFRASTRUCTURE_UNAVAILABLE;
        } catch (LocalAdministratorInitializationRejectedException
                | LocalAdministratorRecoveryRejectedException failure) {
            standardError.println(refusedMessage(invocation.operation()));
            return INITIALIZATION_REFUSED;
        } catch (LocalAdministratorInfrastructureException | IOException failure) {
            standardError.println(unavailableMessage(invocation.operation()));
            return INFRASTRUCTURE_UNAVAILABLE;
        } finally {
            if (suppliedSecret != null) {
                Arrays.fill(suppliedSecret, '\0');
            }
        }
    }

    private static void initialize(Invocation invocation, char[] suppliedSecret)
            throws ExecutionException, InterruptedException {
        try (OfflineLocalAdministratorInitializationSession session =
                OfflineLocalAdministratorInitializationSession.open(invocation.dataDirectory())) {
            InitializeLocalAdministratorCommand command =
                    new InitializeLocalAdministratorCommand(invocation.username(), suppliedSecret);
            session.useCase().initialize(command).toFuture().get();
        }
    }

    private static void recover(Invocation invocation, char[] suppliedSecret)
            throws ExecutionException, InterruptedException {
        try (OfflineLocalAdministratorRecoverySession session =
                OfflineLocalAdministratorRecoverySession.open(invocation.dataDirectory())) {
            RecoverLocalAdministratorCommand command =
                    new RecoverLocalAdministratorCommand(suppliedSecret);
            session.useCase().recover(command).toFuture().get();
        }
    }

    private static int respondToFailure(
            Operation operation, Throwable failure, PrintStream standardError) {
        if (failure instanceof LocalAdministratorInitializationRejectedException
                || failure instanceof LocalAdministratorRecoveryRejectedException) {
            standardError.println(refusedMessage(operation));
            return INITIALIZATION_REFUSED;
        }
        standardError.println(unavailableMessage(operation));
        return INFRASTRUCTURE_UNAVAILABLE;
    }

    private static String invalidInvocationMessage(String[] arguments) {
        return isRecoveryRequest(arguments)
                ? "Invalid local administrator recovery request."
                : "Invalid local administrator initialization request.";
    }

    private static String refusedMessage(Operation operation) {
        return operation == Operation.RECOVER
                ? "Local administrator recovery was refused."
                : "Local administrator initialization was refused.";
    }

    private static String unavailableMessage(Operation operation) {
        return operation == Operation.RECOVER
                ? "Local administrator recovery is unavailable."
                : "Local administrator initialization is unavailable.";
    }

    private static boolean isRecoveryRequest(String[] arguments) {
        return arguments != null
                && arguments.length > 1
                && "recover".equals(arguments[1]);
    }

    private static char[] readSecretFromConsole(ConsoleSecretSource source) throws IOException {
        if (source == null) {
            throw new IOException("TTY secret channel is unavailable");
        }
        char[] secret = source.readSecret();
        if (secret == null || secret.length == 0 || secret.length > MAX_SECRET_UTF16_UNITS) {
            if (secret != null) {
                Arrays.fill(secret, '\0');
            }
            throw new IOException("TTY secret channel did not supply a bounded secret");
        }
        return secret;
    }

    private static char[] readSecretFromStdin(InputStream standardInput) throws IOException {
        char[] secret = new char[MAX_SECRET_UTF16_UNITS];
        int length = 0;
        try {
            InputStreamReader reader = new InputStreamReader(standardInput, StandardCharsets.UTF_8);
            while (true) {
                int next = reader.read();
                if (next == -1 || next == '\n') {
                    break;
                }
                if (length == secret.length) {
                    throw new IOException("stdin secret exceeds the bounded channel");
                }
                secret[length++] = (char) next;
            }
            if (length > 0 && secret[length - 1] == '\r') {
                length--;
            }
            if (length == 0) {
                throw new IOException("stdin secret channel was empty");
            }
            return Arrays.copyOf(secret, length);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private enum Operation {
        INITIALIZE,
        RECOVER
    }

    private record Invocation(
            Operation operation,
            Path dataDirectory,
            String username,
            boolean secretFromStdin) {

        private static Invocation parse(String[] arguments) {
            if (arguments == null
                    || arguments.length < 4
                    || !"local-admin".equals(arguments[0])) {
                throw new IllegalArgumentException("Not a local-admin invocation");
            }
            Operation operation = switch (arguments[1]) {
                case "init" -> Operation.INITIALIZE;
                case "recover" -> Operation.RECOVER;
                default -> throw new IllegalArgumentException("Unsupported local-admin operation");
            };

            Path dataDirectory = null;
            String username = null;
            boolean secretFromStdin = false;
            for (int index = 2; index < arguments.length; index++) {
                switch (arguments[index]) {
                    case "--data-dir" -> {
                        if (dataDirectory != null || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid data directory option");
                        }
                        dataDirectory = Path.of(arguments[index]);
                    }
                    case "--username" -> {
                        if (operation == Operation.RECOVER
                                || username != null
                                || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid username option");
                        }
                        username = arguments[index];
                    }
                    case "--secret-stdin" -> {
                        if (secretFromStdin) {
                            throw new IllegalArgumentException("Duplicate stdin channel option");
                        }
                        secretFromStdin = true;
                    }
                    default -> throw new IllegalArgumentException("Unsupported option");
                }
            }
            if (dataDirectory == null
                    || (operation == Operation.INITIALIZE
                            && (username == null || username.isEmpty()))) {
                throw new IllegalArgumentException("Required local administrator input is absent");
            }
            return new Invocation(operation, dataDirectory, username, secretFromStdin);
        }
    }
}
