package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.security.GeneralSecurityException;
import java.security.Security;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.apache.sshd.common.config.keys.AuthorizedKeyEntry;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.apache.sshd.common.config.keys.PublicKeyEntryResolver;
import reactor.core.Disposable;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.ssh.transport.application.ProvisionVanillaRepositoryCommand;
import works.magrathea.git.ssh.transport.application.SshRepositoryPath;
import works.magrathea.git.ssh.transport.application.VanillaRepositoryProvisioningConflictException;
import works.magrathea.git.ssh.transport.application.VanillaRepositoryProvisioningResult;

/** Thin OS-local adapter: extract and validate paths/key material, delegate, emit a stable result. */
public final class SshGitProvisionCommand {

    public static final int SUCCESS = 0;
    public static final int INVALID_INVOCATION = 2;
    public static final int PROVISIONING_REFUSED = 3;
    public static final int INFRASTRUCTURE_UNAVAILABLE = 4;

    private static final int MAX_PUBLIC_KEY_FILE_BYTES = 16 * 1024;
    private static final int MAX_REPOSITORY_PATH_CHARACTERS = 1_024;
    private static final Pattern PRINCIPAL =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,127}");

    public boolean accepts(String[] arguments) {
        return arguments != null
                && arguments.length >= 1
                && "ssh-git".equals(arguments[0]);
    }

    public int execute(
            String[] arguments,
            InputStream standardInput,
            PrintStream standardOutput,
            PrintStream standardError) {
        Objects.requireNonNull(standardInput, "standardInput");
        Objects.requireNonNull(standardOutput, "standardOutput");
        Objects.requireNonNull(standardError, "standardError");

        Invocation invocation;
        SshPublicKey publicKey;
        try {
            invocation = Invocation.parse(arguments);
            OwnerOnlyInstallationLock.validateDirectory(invocation.dataDirectory());
            publicKey = readExactlyOneOpenSshPublicKey(invocation.publicKeyFile());
        } catch (IOException | GeneralSecurityException | RuntimeException invalid) {
            standardError.println("Invalid SSH Git provisioning request.");
            return INVALID_INVOCATION;
        }

        try {
            VanillaRepositoryProvisioningResult result;
            try (var session = StoppedServiceVanillaRepositoryProvisioningSession.open(
                    invocation.dataDirectory())) {
                result = await(session.provision(new ProvisionVanillaRepositoryCommand(
                        invocation.canonicalRepositoryPath(),
                        invocation.principalId(),
                        publicKey)));
            }
            standardOutput.println("Repository provisioned: " + result.repositoryId());
            return SUCCESS;
        } catch (ProvisioningExecutionFailure failure) {
            if (failure.getCause() instanceof VanillaRepositoryProvisioningConflictException) {
                standardError.println("SSH Git provisioning was refused.");
                return PROVISIONING_REFUSED;
            }
            standardError.println("SSH Git provisioning is unavailable.");
            return INFRASTRUCTURE_UNAVAILABLE;
        } catch (VanillaRepositoryProvisioningConflictException conflict) {
            standardError.println("SSH Git provisioning was refused.");
            return PROVISIONING_REFUSED;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            standardError.println("SSH Git provisioning is unavailable.");
            return INFRASTRUCTURE_UNAVAILABLE;
        } catch (RuntimeException unavailable) {
            standardError.println("SSH Git provisioning is unavailable.");
            return INFRASTRUCTURE_UNAVAILABLE;
        }
    }

    private static VanillaRepositoryProvisioningResult await(
            reactor.core.publisher.Mono<VanillaRepositoryProvisioningResult> operation)
            throws InterruptedException {
        CountDownLatch terminal = new CountDownLatch(1);
        AtomicReference<VanillaRepositoryProvisioningResult> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Disposable subscription = operation.subscribe(
                result::set,
                error -> {
                    failure.set(error);
                    terminal.countDown();
                },
                terminal::countDown);
        try {
            terminal.await();
        } catch (InterruptedException interrupted) {
            subscription.dispose();
            throw interrupted;
        }
        if (failure.get() != null) {
            throw new ProvisioningExecutionFailure(failure.get());
        }
        if (result.get() == null) {
            throw new ProvisioningExecutionFailure(
                    new IllegalStateException("Provisioning returned no result"));
        }
        return result.get();
    }

    private static SshPublicKey readExactlyOneOpenSshPublicKey(Path publicKeyFile)
            throws IOException, GeneralSecurityException {
        requireTrustedRegularFile(publicKeyFile);
        long size = Files.size(publicKeyFile);
        if (size <= 0 || size > MAX_PUBLIC_KEY_FILE_BYTES) {
            throw new IOException("Public-key file size is invalid");
        }
        byte[] encoded = Files.readAllBytes(publicKeyFile);
        try {
            for (byte value : encoded) {
                int octet = Byte.toUnsignedInt(value);
                if (octet > 0x7f || (octet < 0x20 && octet != '\r' && octet != '\n')) {
                    throw new IOException("Public-key file is not bounded ASCII text");
                }
            }
            String content = new String(encoded, StandardCharsets.US_ASCII);
            List<String> keyLines = content.lines()
                    .filter(line -> !line.isBlank())
                    .toList();
            if (keyLines.size() != 1 || !keyLines.getFirst().equals(keyLines.getFirst().strip())) {
                throw new IOException("Public-key file must contain exactly one key");
            }
            Security.addProvider(new BouncyCastleProvider());
            AuthorizedKeyEntry entry =
                    AuthorizedKeyEntry.parseAuthorizedKeyEntry(keyLines.getFirst());
            if (!entry.getLoginOptions().isEmpty()) {
                throw new IOException("Public-key options are not accepted for provisioning");
            }
            var resolved = entry.resolvePublicKey(null, PublicKeyEntryResolver.FAILING);
            return new SshPublicKey(entry.getKeyType(), resolved.getEncoded());
        } finally {
            Arrays.fill(encoded, (byte) 0);
        }
    }

    private static void requireTrustedRegularFile(Path supplied)
            throws IOException {
        if (supplied == null || !supplied.isAbsolute() || !supplied.normalize().equals(supplied)) {
            throw new IOException("Public-key path is not canonical and absolute");
        }
        Path current = supplied.getRoot();
        for (Path component : supplied) {
            current = current == null ? component : current.resolve(component);
            if (Files.isSymbolicLink(current)) {
                throw new IOException("Public-key path contains a symbolic link");
            }
        }
        PosixFileAttributes attributes = Files.readAttributes(
                supplied, PosixFileAttributes.class, NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) {
            throw new IOException("Public-key path is not a regular file");
        }
        UserPrincipal currentOperator = supplied.getFileSystem()
                .getUserPrincipalLookupService()
                .lookupPrincipalByName(System.getProperty("user.name"));
        if (!attributes.owner().equals(currentOperator)
                || !attributes.permissions().contains(PosixFilePermission.OWNER_READ)
                || attributes.permissions().contains(PosixFilePermission.OWNER_EXECUTE)
                || attributes.permissions().contains(PosixFilePermission.GROUP_WRITE)
                || attributes.permissions().contains(PosixFilePermission.GROUP_EXECUTE)
                || attributes.permissions().contains(PosixFilePermission.OTHERS_WRITE)
                || attributes.permissions().contains(PosixFilePermission.OTHERS_EXECUTE)) {
            throw new IOException("Public-key file is not trusted operator input");
        }
    }

    private record Invocation(
            Path dataDirectory,
            String canonicalRepositoryPath,
            String principalId,
            Path publicKeyFile) {

        private static Invocation parse(String[] arguments) {
            if (arguments == null
                    || arguments.length < 2
                    || !"ssh-git".equals(arguments[0])
                    || !"provision".equals(arguments[1])) {
                throw new IllegalArgumentException("Not an ssh-git provision invocation");
            }
            Path dataDirectory = null;
            String repositoryPath = null;
            String principal = null;
            Path publicKeyFile = null;
            for (int index = 2; index < arguments.length; index++) {
                switch (arguments[index]) {
                    case "--data-dir" -> {
                        if (dataDirectory != null || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid data directory option");
                        }
                        dataDirectory = canonicalAbsolutePath(arguments[index]);
                    }
                    case "--repository-path" -> {
                        if (repositoryPath != null || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid repository path option");
                        }
                        repositoryPath = canonicalRepositoryPath(arguments[index]);
                    }
                    case "--principal" -> {
                        if (principal != null || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid principal option");
                        }
                        principal = arguments[index];
                        if (!PRINCIPAL.matcher(principal).matches()) {
                            throw new IllegalArgumentException("Principal is not canonical");
                        }
                    }
                    case "--public-key-file" -> {
                        if (publicKeyFile != null || ++index >= arguments.length) {
                            throw new IllegalArgumentException("Invalid public-key file option");
                        }
                        publicKeyFile = canonicalAbsolutePath(arguments[index]);
                    }
                    default -> throw new IllegalArgumentException("Unsupported provisioning option");
                }
            }
            if (dataDirectory == null
                    || repositoryPath == null
                    || principal == null
                    || publicKeyFile == null) {
                throw new IllegalArgumentException("Required provisioning input is absent");
            }
            return new Invocation(dataDirectory, repositoryPath, principal, publicKeyFile);
        }

        private static Path canonicalAbsolutePath(String raw) {
            Path path = Path.of(raw);
            if (!path.isAbsolute() || !path.normalize().equals(path)) {
                throw new IllegalArgumentException("Path is not canonical and absolute");
            }
            return path;
        }

        private static String canonicalRepositoryPath(String raw) {
            if (raw == null
                    || raw.length() > MAX_REPOSITORY_PATH_CHARACTERS
                    || raw.chars().filter(character -> character == '/').count() < 1) {
                throw new IllegalArgumentException("Repository path is not canonical");
            }
            String canonical = SshRepositoryPath.from(raw).value();
            if (!canonical.equals(raw)) {
                throw new IllegalArgumentException("Repository path is not canonical");
            }
            return canonical;
        }
    }

    private static final class ProvisioningExecutionFailure extends RuntimeException {
        private ProvisioningExecutionFailure(Throwable cause) {
            super(cause);
        }
    }
}
