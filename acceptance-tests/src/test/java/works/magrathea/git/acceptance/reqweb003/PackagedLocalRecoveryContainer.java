package works.magrathea.git.acceptance.reqweb003;

import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.DigestInputStream;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/** Runs packaged browser stories over a private rootless OCI bridge. */
final class PackagedLocalRecoveryContainer implements AutoCloseable {
    static final Path INSTALLATION = Path.of("/var/lib/magrathea-git");
    private static final Path TLS_MOUNT = Path.of("/run/magrathea-test-tls");
    private static final String HOST = "127.0.0.1";

    private final Path tlsDirectory;
    private final Path chromeHome;
    private final URI origin;
    private final int sshPort;
    private final Command run;
    private final String network = "magrathea-local-test-" + UUID.randomUUID();
    private final String container = network + "-runtime";
    private String image;
    private boolean networkCreated;

    PackagedLocalRecoveryContainer(Path work, URI origin, int sshPort, Command run) {
        this.tlsDirectory = work.resolve("tls");
        this.chromeHome = work.resolve("chrome-home");
        this.origin = origin;
        this.sshPort = sshPort;
        this.run = run;
    }

    HttpClient prepare(String requestedImage, Path executable) throws Exception {
        require(command("podman", "info", "--format", "{{.Host.Security.Rootless}}").equals("true"),
                "The LOCAL image fixture requires rootless Podman");
        image = command("podman", "image", "inspect", "--format", "{{.Id}}", requestedImage);
        require(command("podman", "image", "inspect", "--format", "{{.Config.User}}", image).equals("10001:10001"),
                "Expected the production image user");
        var sha = MessageDigest.getInstance("SHA-256");
        try (var input = new DigestInputStream(Files.newInputStream(executable), sha)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        String packagedDigest = HexFormat.of().formatHex(sha.digest());
        String imageDigest = command("podman", "run", "--rm", "--network", "none", "--pull=never",
                "--entrypoint", "sha256sum", image, "/opt/magrathea-git/application.jar");
        require(imageDigest.startsWith(packagedDigest + " "), "The image must contain the exact packaged executable");
        return prepareTrust();
    }

    private HttpClient prepareTrust() throws Exception {
        Files.createDirectory(tlsDirectory,
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        Path certificate = certificate();
        Path key = tlsDirectory.resolve("key.pem");
        command("openssl", "req", "-x509", "-newkey", "ec", "-pkeyopt", "ec_paramgen_curve:P-256",
                "-noenc", "-days", "1", "-subj", "/CN=" + HOST, "-addext", "subjectAltName=IP:" + HOST,
                "-keyout", key.toString(), "-out", certificate.toString());
        var fileMode = PosixFilePermissions.fromString("rw-------");
        Files.setPosixFilePermissions(key, fileMode);
        Files.setPosixFilePermissions(certificate, fileMode);

        var trustStore = KeyStore.getInstance("PKCS12");
        trustStore.load(null, null);
        try (var input = Files.newInputStream(certificate)) {
            trustStore.setCertificateEntry("local-recovery", CertificateFactory.getInstance("X.509").generateCertificate(input));
        }
        var factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(trustStore);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, factory.getTrustManagers(), null);
        Path db = Files.createDirectories(chromeHome.resolve(".local/share/pki/nssdb"));
        // Chromium versions can select either of the standard NSS directories.
        Files.createSymbolicLink(Files.createDirectory(chromeHome.resolve(".pki")).resolve("nssdb"), db);
        command("certutil", "-N", "--empty-password", "-d", "sql:" + db);
        command("certutil", "-A", "-d", "sql:" + db, "-n", "Magrathea LOCAL fixture", "-t", "C,,", "-i", certificate.toString());
        return HttpClient.newBuilder().sslContext(tls).connectTimeout(Duration.ofSeconds(2)).build();
    }

    Path certificate() { return tlsDirectory.resolve("certificate.pem"); }

    Map<String, String> browserEnvironment() {
        return Map.of("HOME", chromeHome.toString(),
                "XDG_DATA_HOME", chromeHome.resolve(".local/share").toString(),
                "XDG_CONFIG_HOME", chromeHome.resolve(".config").toString(),
                "XDG_CACHE_HOME", chromeHome.resolve(".cache").toString());
    }

    String offline(Path installation, List<String> arguments, String input) throws Exception {
        var command = runCommand("none", installation);
        if (input != null) command.add("--interactive");
        command.add(image);
        command.addAll(arguments);
        return run.execute(command, input);
    }

    List<String> launchCommand(Path installation, String installationId, boolean open) throws Exception {
        if (!networkCreated) {
            command("podman", "network", "create", "--driver", "bridge", "--disable-dns", network);
            networkCreated = true;
            require(command("podman", "network", "inspect", "--format", "{{.Driver}}", network).equals("bridge"),
                    "Expected a private bridge network");
        }
        var command = runCommand(network, installation);
        command.addAll(List.of("--mount", "type=bind,src=" + tlsDirectory + ",target=" + TLS_MOUNT + ",readonly",
                "--name", container, "--sig-proxy=false", "--publish", HOST + ":" + origin.getPort() + ":8080",
                "--publish", HOST + ":" + sshPort + ":2222", image,
                "--server.address=0.0.0.0", "--server.port=8080", "--server.ssl.enabled=true", "--server.ssl.enabled-protocols=TLSv1.3",
                "--server.ssl.certificate=file:" + TLS_MOUNT.resolve("certificate.pem"),
                "--server.ssl.certificate-private-key=file:" + TLS_MOUNT.resolve("key.pem"),
                "--magrathea.local-authentication.enabled=" + !open, "--magrathea.local-authentication.mode=LOCAL",
                "--magrathea.local-authentication.public-origin=" + origin, "--magrathea.local-authentication.data-directory=" + INSTALLATION,
                "--magrathea.local-authentication.installation-id=" + installationId,
                "--magrathea.ssh-git.enabled=true", "--magrathea.ssh-git.data-directory=" + INSTALLATION,
                "--magrathea.ssh-git.bind-host=0.0.0.0", "--magrathea.ssh-git.bind-port=2222",
                "--magrathea.ssh-git.advertised-host=" + HOST, "--magrathea.ssh-git.advertised-port=" + sshPort,
                "--magrathea.ssh-git.host-key-path=" + INSTALLATION.resolve("host-key")));
        return command;
    }

    private ArrayList<String> runCommand(String network, Path installation) {
        return new ArrayList<>(List.of("podman", "run", "--rm", "--pull=never", "--network", network,
                "--userns=keep-id:uid=10001,gid=10001", "--mount", "type=bind,src=" + installation + ",target=" + INSTALLATION));
    }

    String verifyRunning(Path installation) throws Exception {
        String selection = command("podman", "inspect", "--format", "{{.Image}}", container);
        require(image.replaceFirst("^sha256:", "").equals(selection.replaceFirst("^sha256:", "")),
                "The runtime must use the verified image for every generation");
        String source = command("podman", "inspect", "--format",
                "{{range .Mounts}}{{if eq .Destination \"" + INSTALLATION + "\"}}{{.Source}}{{end}}{{end}}", container);
        require(!source.isBlank() && Path.of(source).toRealPath().equals(installation.toRealPath()),
                "The container must mount the selected installation");
        require(command("podman", "port", container, "8080/tcp").equals(origin.getAuthority()), "HTTPS publication differs from the origin");
        require(command("podman", "port", container, "2222/tcp").equals(HOST + ":" + sshPort), "SSH publication differs from the advertised address");
        require(command("podman", "exec", container, "id", "-u").equals("10001"), "The container must run as the production non-root user");
        String layout = command("podman", "exec", container, "stat", "-c", "%u:%g %a", INSTALLATION.toString(),
                INSTALLATION.resolve("hosted-repositories").toString(), INSTALLATION.resolve("namespace-catalog.sqlite").toString());
        require(layout.lines().toList().equals(List.of("10001:10001 700", "10001:10001 700", "10001:10001 600")),
                "Expected the owner-only installation, hosted root and catalog in the image");
        return command("podman", "inspect", "--format", "{{.Id}}", container);
    }

    void stop(boolean abrupt) throws Exception {
        if (abrupt) command("podman", "kill", "--signal", "KILL", container);
        else command("podman", "stop", "--time", "10", container);
    }

    private String command(String... arguments) throws Exception {
        return run.execute(List.of(arguments), null);
    }

    @Override
    public void close() throws Exception {
        if (networkCreated) {
            try {
                command("podman", "rm", "--force", "--ignore", container);
            } finally {
                command("podman", "network", "rm", network);
            }
        }
    }

    private static void require(boolean condition, String diagnostic) {
        if (!condition) throw new AssertionError(diagnostic);
    }

    @FunctionalInterface
    interface Command {
        String execute(List<String> arguments, String input) throws Exception;
    }
}
