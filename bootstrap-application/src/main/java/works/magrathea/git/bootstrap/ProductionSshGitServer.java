package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Objects;
import java.util.stream.StreamSupport;
import org.apache.sshd.common.channel.Channel;
import org.apache.sshd.common.channel.ChannelFactory;
import org.apache.sshd.common.channel.PtyMode;
import org.apache.sshd.common.channel.RequestHandler;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.file.nonefs.NoneFileSystemFactory;
import org.apache.sshd.common.keyprovider.FileKeyPairProvider;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.common.session.Session;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.auth.password.PasswordAuthenticator;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.channel.ChannelSessionFactory;
import org.apache.sshd.server.forward.RejectAllForwardingFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshPublicKeyAuthenticationService;
import works.magrathea.git.ssh.transport.application.SshRepositoryPath;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryPushActivity;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;
import works.magrathea.git.ssh.transport.infrastructure.MagratheaPublickeyAuthenticator;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter;
import works.magrathea.git.ssh.transport.infrastructure.SshGitCommandFactory;

/**
 * Spring-managed production lifecycle for the public-key-only restricted SSH Git socket.
 *
 * <p>The component starts only with explicit {@code magrathea.ssh-git.enabled=true}. It consumes
 * provisioned current-state SQLite/catalog data and UUID-mapped bare repositories while the
 * installation lock is held. It intentionally provides no restart/recovery contract.
 */
@Component
@ConditionalOnProperty(
        prefix = "magrathea.ssh-git",
        name = "enabled",
        havingValue = "true")
public final class ProductionSshGitServer implements SmartLifecycle {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductionSshGitServer.class);

    private final SshGitServerProperties properties;

    private boolean startAttempted;
    private volatile boolean running;
    private OwnerOnlySshGitRuntimeLayout layout;
    private Scheduler requestScheduler;
    private Scheduler uploadPackScheduler;
    private Scheduler receivePackScheduler;
    private SqliteSshPublicKeyRepository keyRepository;
    private SqliteUngovernedSshGitCatalogAdapter catalogAdapter;
    private SshServer server;

    private final ObjectProvider<OwnerOnlyInstallationLock> sharedInstallationLock;
    private final ObjectProvider<SqliteRepositoryPushActivity> pushActivity;

    public ProductionSshGitServer(
            SshGitServerProperties properties,
            ObjectProvider<OwnerOnlyInstallationLock> sharedInstallationLock,
            ObjectProvider<SqliteRepositoryPushActivity> pushActivity) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.sharedInstallationLock = Objects.requireNonNull(
                sharedInstallationLock, "sharedInstallationLock");
        this.pushActivity = Objects.requireNonNull(pushActivity, "pushActivity");
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        if (startAttempted) {
            throw new IllegalStateException(
                    "Restricted SSH Git restart is outside the current lifecycle contract");
        }
        startAttempted = true;
        validateConfiguration(properties);

        try {
            layout = openLayout();
            requestScheduler = boundedScheduler("ssh-git-request", properties.request());
            uploadPackScheduler = boundedScheduler(
                    "ssh-git-upload-pack", properties.uploadPack());
            receivePackScheduler = boundedScheduler(
                    "ssh-git-receive-pack", properties.receivePack());

            catalogAdapter = new SqliteUngovernedSshGitCatalogAdapter(
                    "jdbc:sqlite:" + layout.catalogDatabase());
            catalogAdapter.validateProvisionedSchema();
            keyRepository = new SqliteSshPublicKeyRepository(
                    "jdbc:sqlite:" + layout.keyDatabase(), requestScheduler);

            var authenticationService = new SshPublicKeyAuthenticationService(keyRepository);
            var authenticator = new MagratheaPublickeyAuthenticator(authenticationService);
            var authorizationUseCase = new AuthorizeSshGitServiceUseCase(
                    catalogAdapter, catalogAdapter);
            SshReceivePackPolicyPort receivePolicy = catalogAdapter;
            var store = pushActivity.getIfAvailable();
            if (store != null && store.belongsTo(layout.catalogDatabase().getParent())) {
                receivePolicy = new SshPushActivityRecorder(catalogAdapter, store, java.time.Clock.systemUTC());
            }
            SshGitProtocolPort localProtocol = new LocalBareSshGitProtocolAdapter(
                    layout.hostedRepositories(),
                    receivePolicy,
                    uploadPackScheduler,
                    receivePackScheduler);
            SshGitProtocolPort securedProtocol = request -> secureStorageAfter(
                    localProtocol.execute(request));
            var commandFactory = new SshGitCommandFactory(
                    authorizationUseCase, securedProtocol, requestScheduler);

            KeyPair hostKey = loadPersistentHostKey(layout.hostKey());
            server = configuredServer(authenticator, commandFactory, KeyPairProvider.wrap(hostKey));
            server.start();
            if (server.getPort() != properties.bindPort()) {
                throw new IllegalStateException("Restricted SSH Git listener bound an unexpected port");
            }
            running = true;
            LOGGER.info("SSH Git host key for {} on port {} ({}): {}",
                    properties.advertisedHost(), properties.advertisedPort(), KeyUtils.getKeyType(hostKey),
                    KeyUtils.getFingerPrint(BuiltinDigests.sha256, hostKey.getPublic()));
        } catch (Throwable startupFailure) {
            RuntimeException cleanupFailure = closeResources(false);
            if (cleanupFailure != null) {
                startupFailure.addSuppressed(cleanupFailure);
            }
            if (startupFailure instanceof RuntimeException runtimeFailure) {
                throw runtimeFailure;
            }
            if (startupFailure instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Restricted SSH Git listener could not start", startupFailure);
        }
    }

    @Override
    public synchronized void stop() {
        RuntimeException failure = closeResources(true);
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    public void stop(Runnable callback) {
        Objects.requireNonNull(callback, "callback");
        try {
            stop();
        } finally {
            callback.run();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    /** Actual production bind host after lifecycle startup. */
    public String boundHost() {
        requireRunning();
        return properties.bindHost();
    }

    /** Actual production bind port after lifecycle startup. */
    public int boundPort() {
        requireRunning();
        return server.getPort();
    }

    /** Safe advertised URI for one canonical virtual repository path. */
    public String advertisedCloneUri(String canonicalRepositoryPath) {
        requireRunning();
        String path = new SshRepositoryPath(canonicalRepositoryPath).value();
        try {
            return new URI(
                    "ssh",
                    "git",
                    properties.advertisedHost(),
                    properties.advertisedPort(),
                    "/~/" + path + ".git",
                    null,
                    null).toASCIIString();
        } catch (URISyntaxException unsafeConfiguration) {
            throw new IllegalStateException("Advertised SSH Git endpoint is unsafe", unsafeConfiguration);
        }
    }

    /** Current-state query evidence for operational/acceptance verification. */
    public SqliteUngovernedSshGitCatalogAdapter.QueryEvidence queryEvidence() {
        requireRunning();
        return catalogAdapter.queryEvidence();
    }

    private SshServer configuredServer(
            MagratheaPublickeyAuthenticator authenticator,
            SshGitCommandFactory commandFactory,
            KeyPairProvider hostKeys) {
        SshServer configured = SshServer.setUpDefaultServer();
        configured.setHost(properties.bindHost());
        configured.setPort(properties.bindPort());
        configured.setNioWorkers(properties.request().threadCap());
        configured.setKeyPairProvider(hostKeys);
        configured.setPublickeyAuthenticator(authenticator);
        configured.setPasswordAuthenticator(rejectAllPasswords());
        configured.setKeyboardInteractiveAuthenticator(null);
        configured.setGSSAuthenticator(null);
        configured.setHostBasedAuthenticator(null);
        configured.setUserAuthFactoriesNames("publickey");
        configured.setCommandFactory(commandFactory);
        configured.setShellFactory(null);
        configured.setSubsystemFactories(List.of());
        configured.setChannelFactories(List.of(new RestrictedChannelSessionFactory()));
        configured.setForwardingFilter(RejectAllForwardingFilter.INSTANCE);
        configured.setAgentFactory(null);
        configured.setGlobalRequestHandlers(List.of());
        configured.setFileSystemFactory(NoneFileSystemFactory.INSTANCE);
        return configured;
    }

    private Mono<Void> secureStorageAfter(Mono<Void> protocolExecution) {
        return protocolExecution
                .then(Mono.<Void>fromRunnable(layout::secureRuntimeWrites))
                .onErrorResume(protocolFailure -> {
                    try {
                        layout.secureRuntimeWrites();
                    } catch (Throwable securityFailure) {
                        protocolFailure.addSuppressed(securityFailure);
                    }
                    return Mono.<Void>error(protocolFailure);
                });
    }

    private RuntimeException closeResources(boolean validateStorage) {
        running = false;
        RuntimeException failure = null;
        if (server != null) {
            try {
                server.stop(false);
            } catch (Exception stopFailure) {
                failure = append(failure, new IllegalStateException(
                        "Restricted SSH Git listener did not stop gracefully", stopFailure));
            } finally {
                server = null;
            }
        }
        if (keyRepository != null) {
            try {
                keyRepository.close();
            } catch (RuntimeException closeFailure) {
                failure = append(failure, closeFailure);
            } finally {
                keyRepository = null;
            }
        }
        failure = dispose(requestScheduler, failure);
        requestScheduler = null;
        failure = dispose(uploadPackScheduler, failure);
        uploadPackScheduler = null;
        failure = dispose(receivePackScheduler, failure);
        receivePackScheduler = null;
        catalogAdapter = null;
        if (layout != null) {
            if (validateStorage) {
                try {
                    layout.validateStillOwnerOnly();
                } catch (RuntimeException validationFailure) {
                    failure = append(failure, validationFailure);
                }
            }
            try {
                layout.close();
            } catch (RuntimeException closeFailure) {
                failure = append(failure, closeFailure);
            } finally {
                layout = null;
            }
        }
        return failure;
    }

    /**
     * Opens the runtime layout, sharing the installation lock the local
     * authentication runtime already holds when both subsystems point at the same
     * data directory. The lock stays exclusive and fails closed on a nested
     * acquisition, so the SSH runtime must reuse the held lock rather than acquire
     * a second one. When no lock is held, or the SSH data directory differs, the
     * runtime acquires its own and owns that release.
     */
    private OwnerOnlySshGitRuntimeLayout openLayout() {
        OwnerOnlyInstallationLock held = sharedInstallationLock.getIfAvailable();
        if (held != null && held.dataDirectory().equals(properties.dataDirectory())) {
            return OwnerOnlySshGitRuntimeLayout.open(
                    properties.dataDirectory(), properties.hostKeyPath(), held);
        }
        return OwnerOnlySshGitRuntimeLayout.open(
                properties.dataDirectory(), properties.hostKeyPath());
    }

    private static Scheduler boundedScheduler(
            String name,
            SshGitServerProperties.Capacity capacity) {
        return Schedulers.newBoundedElastic(
                capacity.threadCap(), capacity.queueCap(), name);
    }

    private static KeyPair loadPersistentHostKey(Path path) {
        try {
            FileKeyPairProvider persisted = new FileKeyPairProvider(path);
            List<KeyPair> keys = StreamSupport.stream(
                            persisted.loadKeys(null).spliterator(), false)
                    .toList();
            if (keys.size() != 1
                    || keys.getFirst().getPrivate() == null
                    || keys.getFirst().getPublic() == null) {
                throw new IllegalStateException(
                        "Persistent SSH host-key file must contain exactly one key pair");
            }
            return keys.getFirst();
        } catch (RuntimeException failure) {
            throw new IllegalStateException("Persistent SSH host key is unreadable", failure);
        }
    }

    private static PasswordAuthenticator rejectAllPasswords() {
        return (username, password, session) -> false;
    }

    private static void validateConfiguration(SshGitServerProperties configuration) {
        if (!configuration.enabled()) {
            throw new IllegalStateException("Restricted SSH Git listener is not enabled");
        }
        requireHost(configuration.bindHost(), "bind host");
        requireHost(configuration.advertisedHost(), "advertised host");
        requirePort(configuration.bindPort(), "bind port");
        requirePort(configuration.advertisedPort(), "advertised port");
        requireCapacity(configuration.request(), "request");
        requireCapacity(configuration.uploadPack(), "upload-pack");
        requireCapacity(configuration.receivePack(), "receive-pack");
        if (configuration.dataDirectory() == null || configuration.hostKeyPath() == null) {
            throw new IllegalStateException(
                    "Restricted SSH Git data and host-key paths are required");
        }
    }

    private static void requireHost(String host, String description) {
        if (host == null
                || host.isBlank()
                || !host.equals(host.strip())
                || host.chars().anyMatch(character -> Character.isISOControl(character)
                        || Character.isWhitespace(character)
                        || character == '/'
                        || character == '@')) {
            throw new IllegalStateException("Restricted SSH Git " + description + " is unsafe");
        }
    }

    private static void requirePort(int port, String description) {
        if (port <= 0 || port > 65_535) {
            throw new IllegalStateException(
                    "Restricted SSH Git " + description + " is outside the TCP range");
        }
    }

    private static void requireCapacity(
            SshGitServerProperties.Capacity capacity,
            String description) {
        if (capacity == null || capacity.threadCap() <= 0 || capacity.queueCap() <= 0) {
            throw new IllegalStateException(
                    "Restricted SSH Git " + description + " capacity must be bounded and positive");
        }
    }

    private void requireRunning() {
        if (!running || server == null || catalogAdapter == null) {
            throw new IllegalStateException("Restricted SSH Git listener is not running");
        }
    }

    private static RuntimeException dispose(
            Scheduler scheduler,
            RuntimeException currentFailure) {
        if (scheduler == null) {
            return currentFailure;
        }
        try {
            scheduler.dispose();
            return currentFailure;
        } catch (RuntimeException disposeFailure) {
            return append(currentFailure, disposeFailure);
        }
    }

    private static RuntimeException append(
            RuntimeException currentFailure,
            RuntimeException additionalFailure) {
        if (currentFailure == null) {
            return additionalFailure;
        }
        currentFailure.addSuppressed(additionalFailure);
        return currentFailure;
    }

    private static final class RestrictedChannelSessionFactory implements ChannelFactory {

        @Override
        public String getName() {
            return ChannelSessionFactory.INSTANCE.getName();
        }

        @Override
        public Channel createChannel(Session session) throws IOException {
            return new RestrictedChannelSession();
        }
    }

    private static final class RestrictedChannelSession extends ChannelSession {

        @Override
        protected RequestHandler.Result handlePtyReqParsed(
                String terminalType,
                int columns,
                int lines,
                int width,
                int height,
                java.util.Map<PtyMode, Integer> modes) {
            return RequestHandler.Result.ReplyFailure;
        }

        @Override
        protected RequestHandler.Result handleShellParsed(String requestType) {
            return RequestHandler.Result.ReplyFailure;
        }

        @Override
        protected RequestHandler.Result handleSubsystemParsed(
                String requestType,
                String subsystem) {
            return RequestHandler.Result.ReplyFailure;
        }

        @Override
        protected RequestHandler.Result handleAgentForwardingParsed(String requestType) {
            return RequestHandler.Result.ReplyFailure;
        }

        @Override
        protected RequestHandler.Result handleX11ForwardingParsed(
                String requestType,
                org.apache.sshd.server.session.ServerSession session,
                boolean singleConnection,
                String authenticationProtocol,
                String authenticationCookie,
                int screen) {
            return RequestHandler.Result.ReplyFailure;
        }
    }
}
