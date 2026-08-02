package works.magrathea.git.acceptance.sshsvc006;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.ProductionSshGitServer;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryEvidence;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryObservation;

/**
 * Opt-in child-process evidence around the actual production application main and lifecycle bean.
 *
 * <p>The initializer is discovered from the acceptance-test classpath but is a no-op unless the
 * REQ-SSH-SVC-006 child properties are present. It writes evidence outside the server volume and
 * does not replace production repository, identity, authorization, protocol, locking, or shutdown
 * behavior.
 */
public final class ReqSshSvc006ProcessEvidenceInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String evidenceProperty = System.getProperty("req.ssh.svc.006.evidence-file");
        if (evidenceProperty == null || evidenceProperty.isBlank()) {
            return;
        }
        Path evidenceFile = Path.of(evidenceProperty).toAbsolutePath().normalize();
        String generation = requiredProperty("req.ssh.svc.006.generation");
        String configurationFingerprint =
                requiredProperty("req.ssh.svc.006.configuration-fingerprint");
        EvidencePublisher publisher = new EvidencePublisher(
                evidenceFile, generation, configurationFingerprint);
        AtomicReference<ProductionSshGitServer> runtime = new AtomicReference<>();
        AtomicReference<QueryEvidence> finalQueries = new AtomicReference<>();
        AtomicBoolean refreshed = new AtomicBoolean();
        ScheduledExecutorService snapshots = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "req-ssh-svc-006-evidence");
            thread.setDaemon(true);
            return thread;
        });

        context.addApplicationListener(event -> {
            if (event instanceof ContextRefreshedEvent refreshedEvent
                    && refreshedEvent.getApplicationContext() == context
                    && refreshed.compareAndSet(false, true)) {
                Map<String, ProductionSshGitServer> runtimeBeans =
                        context.getBeansOfType(ProductionSshGitServer.class);
                if (runtimeBeans.size() != 1) {
                    throw new IllegalStateException(
                            "Expected exactly one production restricted SSH lifecycle bean");
                }
                ProductionSshGitServer productionRuntime =
                        runtimeBeans.values().iterator().next();
                if (!productionRuntime.isRunning()) {
                    throw new IllegalStateException(
                            "Production restricted SSH lifecycle bean did not start");
                }
                runtime.set(productionRuntime);
                QueryEvidence initial = productionRuntime.queryEvidence();
                finalQueries.set(initial);
                publisher.publish("RUNNING", true, false, initial, null);
                snapshots.scheduleWithFixedDelay(
                        () -> publishRunning(publisher, productionRuntime, finalQueries),
                        50L,
                        50L,
                        TimeUnit.MILLISECONDS);
            } else if (event instanceof ContextClosedEvent closedEvent
                    && closedEvent.getApplicationContext() == context) {
                snapshots.shutdownNow();
                ProductionSshGitServer productionRuntime = runtime.get();
                if (productionRuntime != null && productionRuntime.isRunning()) {
                    QueryEvidence captured = productionRuntime.queryEvidence();
                    finalQueries.set(captured);
                    publisher.publish("STOPPING", true, false, captured, null);
                }
            }
        });

        DefaultListableBeanFactory beanFactory =
                (DefaultListableBeanFactory) context.getBeanFactory();
        beanFactory.registerDisposableBean(
                "reqSshSvc006ProcessEvidence",
                () -> {
                    snapshots.shutdownNow();
                    ProductionSshGitServer productionRuntime = runtime.get();
                    QueryEvidence captured = finalQueries.get();
                    if (captured == null) {
                        publisher.publish(
                                "STOP_FAILED",
                                productionRuntime != null && productionRuntime.isRunning(),
                                false,
                                emptyEvidence(),
                                "missing-final-query-evidence");
                        return;
                    }
                    boolean stillRunning = productionRuntime != null
                            && productionRuntime.isRunning();
                    publisher.publish(
                            stillRunning ? "STOP_FAILED" : "STOPPED",
                            stillRunning,
                            !stillRunning,
                            captured,
                            stillRunning ? "production-lifecycle-still-running" : null);
                });
    }

    private static void publishRunning(
            EvidencePublisher publisher,
            ProductionSshGitServer runtime,
            AtomicReference<QueryEvidence> latest) {
        try {
            QueryEvidence evidence = runtime.queryEvidence();
            latest.set(evidence);
            publisher.publish("RUNNING", runtime.isRunning(), false, evidence, null);
        } catch (RuntimeException ignoredDuringShutdown) {
            // ContextClosedEvent and the disposable callback publish terminal evidence.
        }
    }

    private static QueryEvidence emptyEvidence() {
        return new QueryEvidence(0L, 0L, 0L, 0L, 0L, List.of());
    }

    private static String requiredProperty(String name) {
        String value = System.getProperty(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required child-process property is absent: " + name);
        }
        return value;
    }

    private static final class EvidencePublisher {
        private final Path evidenceFile;
        private final String generation;
        private final String configurationFingerprint;
        private boolean terminal;

        private EvidencePublisher(
                Path evidenceFile,
                String generation,
                String configurationFingerprint) {
            this.evidenceFile = evidenceFile;
            this.generation = generation;
            this.configurationFingerprint = configurationFingerprint;
        }

        private synchronized void publish(
                String state,
                boolean running,
                boolean contextCloseCompleted,
                QueryEvidence queryEvidence,
                String failureType) {
            boolean terminalState = "STOPPED".equals(state) || "STOP_FAILED".equals(state);
            if (terminal) {
                return;
            }
            if (terminalState) {
                terminal = true;
            }
            Properties evidence = new Properties();
            ProcessHandle current = ProcessHandle.current();
            evidence.setProperty("state", state);
            evidence.setProperty("process.pid", Long.toString(current.pid()));
            evidence.setProperty(
                    "process.start-instant",
                    current.info().startInstant().orElse(Instant.EPOCH).toString());
            evidence.setProperty("process.generation", generation);
            evidence.setProperty(
                    "process.launcher-class", MagratheaGitApplication.class.getName());
            evidence.setProperty(
                    "process.evidence-initializer-class",
                    ReqSshSvc006ProcessEvidenceInitializer.class.getName());
            evidence.setProperty(
                    "application.source-class", MagratheaGitApplication.class.getName());
            evidence.setProperty(
                    "runtime.bean-class", ProductionSshGitServer.class.getName());
            evidence.setProperty("runtime.running", Boolean.toString(running));
            evidence.setProperty(
                    "context.close-completed", Boolean.toString(contextCloseCompleted));
            evidence.setProperty(
                    "configuration.fingerprint", configurationFingerprint);
            evidence.setProperty(
                    "classpath.sha256",
                    sha256(System.getProperty("java.class.path", "")));
            evidence.setProperty(
                    "classpath.entries",
                    Integer.toString(classpathEntries(System.getProperty("java.class.path", ""))));
            evidence.setProperty("java.version", System.getProperty("java.version", "unknown"));
            if (failureType != null) {
                evidence.setProperty("failure.type", failureType);
            }
            addQueryEvidence(evidence, queryEvidence);
            writeAtomically(evidenceFile, evidence);
        }

        private static void addQueryEvidence(
                Properties target, QueryEvidence evidence) {
            target.setProperty(
                    "query.path-resolution", Long.toString(evidence.pathResolutionQueries()));
            target.setProperty(
                    "query.direct-read", Long.toString(evidence.readPermissionQueries()));
            target.setProperty(
                    "query.direct-push-admission", Long.toString(evidence.pushAdmissionQueries()));
            target.setProperty(
                    "query.direct-push-pre-receive", Long.toString(evidence.pushPreReceiveQueries()));
            target.setProperty(
                    "query.governance", Long.toString(evidence.governanceQueries()));
            List<QueryObservation> observations = evidence.observations();
            target.setProperty("observation.count", Integer.toString(observations.size()));
            for (int index = 0; index < observations.size(); index++) {
                QueryObservation observation = observations.get(index);
                String prefix = "observation." + index + ".";
                target.setProperty(prefix + "kind", observation.kind().name());
                target.setProperty(prefix + "principal", text(observation.principalId()));
                target.setProperty(prefix + "repository", text(observation.repositoryId()));
                target.setProperty(prefix + "path", text(observation.canonicalPath()));
                target.setProperty(prefix + "permission", text(observation.permission()));
                target.setProperty(
                        prefix + "touches-governance",
                        Boolean.toString(observation.touchesGovernance()));
            }
        }

        private static void writeAtomically(Path destination, Properties evidence) {
            Path temporary = destination.resolveSibling(
                    destination.getFileName() + ".tmp-" + ProcessHandle.current().pid());
            try {
                Files.createDirectories(destination.getParent());
                try (OutputStream output = Files.newOutputStream(temporary)) {
                    evidence.store(output, "REQ-SSH-SVC-006 child-process evidence");
                }
                Files.setPosixFilePermissions(temporary, OWNER_FILE_PERMISSIONS);
                try {
                    Files.move(temporary, destination, ATOMIC_MOVE, REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unavailable) {
                    Files.move(temporary, destination, REPLACE_EXISTING);
                }
                Files.setPosixFilePermissions(destination, OWNER_FILE_PERMISSIONS);
            } catch (IOException failure) {
                throw new IllegalStateException(
                        "Child-process evidence could not be persisted", failure);
            } finally {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // The process evidence file remains authoritative.
                }
            }
        }

        private static String text(String value) {
            return value == null ? "" : value;
        }

        private static int classpathEntries(String classpath) {
            if (classpath.isEmpty()) {
                return 0;
            }
            return classpath.split(
                    java.util.regex.Pattern.quote(System.getProperty("path.separator")), -1).length;
        }

        private static String sha256(String value) {
            try {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(value.getBytes(StandardCharsets.UTF_8)));
            } catch (NoSuchAlgorithmException impossible) {
                throw new IllegalStateException("SHA-256 is unavailable", impossible);
            }
        }
    }
}
