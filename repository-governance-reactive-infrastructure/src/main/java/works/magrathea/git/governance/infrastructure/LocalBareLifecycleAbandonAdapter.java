package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleAbandonPort;
import works.magrathea.git.governance.repository.application.InspectLifecycleAbandonSourcePort;

/** Real local bare-JGit/reftable expected-ID lifecycle-abandonment adapter. */
public final class LocalBareLifecycleAbandonAdapter implements
        InspectLifecycleAbandonSourcePort,
        ExecuteValidatedLifecycleAbandonPort,
        AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Map<String, Object> repositoryLocks = new ConcurrentHashMap<>();

    public LocalBareLifecycleAbandonAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(
                4, 128, "governance-lifecycle-abandon-hosted-git");
    }

    @Override
    public Mono<Snapshot> inspect(String repositoryId, String sourceRef) {
        return blocking(() -> {
            synchronized (lock(repositoryId)) {
                try (Repository repository = open(repositoryId)) {
                    Ref source = repository.exactRef(sourceRef);
                    Optional<String> sourceId = source == null || source.getObjectId() == null
                            ? Optional.empty() : Optional.of(source.getObjectId().name());
                    return new Snapshot(sourceId, refs(repository), objectInventory(repository));
                }
            }
        });
    }

    @Override
    public Mono<Result> execute(Command command) {
        return blocking(() -> {
            synchronized (lock(command.repositoryId())) {
                return executeLocked(command);
            }
        });
    }

    private Result executeLocked(Command command) throws Exception {
        try (Repository repository = open(command.repositoryId()); RevWalk walk = new RevWalk(repository)) {
            if (!supportsExpectedId(repository)) {
                throw new IllegalStateException(
                        "Lifecycle abandonment requires atomic JGit reftable refs");
            }
            ObjectId expectedSource = ObjectId.fromString(command.expectedSourceObjectId());
            ObjectId acceptedSource = requiredRef(repository, command.sourceRef());
            if (!acceptedSource.equals(expectedSource)) {
                throw new IllegalStateException(
                        "Lifecycle abandonment source changed before execution");
            }
            walk.parseCommit(expectedSource);
            Map<String, String> refsBefore = refs(repository);
            Set<String> objectsBefore = objectInventory(repository);

            ObjectId immediatelyCurrent = requiredRef(repository, command.sourceRef());
            if (!immediatelyCurrent.equals(expectedSource)) {
                throw new IllegalStateException(
                        "Lifecycle abandonment source changed immediately before CAS");
            }
            RefUpdate update = repository.updateRef(command.sourceRef());
            update.setExpectedOldObjectId(expectedSource);
            update.setForceUpdate(true);
            update.setRefLogMessage("abandon lifecycle " + command.principalId(), false);
            RefUpdate.Result updateResult = update.delete(walk);
            if (updateResult != RefUpdate.Result.FORCED) {
                throw new IllegalStateException(
                        "Expected-ID lifecycle source deletion failed: " + updateResult);
            }

            Ref resultingSource = repository.exactRef(command.sourceRef());
            Map<String, String> refsAfter = refs(repository);
            Set<String> objectsAfter = objectInventory(repository);
            Map<String, String> expectedRefs = new HashMap<>(refsBefore);
            expectedRefs.remove(command.sourceRef());
            boolean objectReadable = walk.parseCommit(expectedSource).getId().equals(expectedSource);
            boolean verified = (resultingSource == null || resultingSource.getObjectId() == null)
                    && refsAfter.equals(Map.copyOf(expectedRefs))
                    && objectsAfter.equals(objectsBefore)
                    && objectReadable;
            if (!verified) {
                throw new IllegalStateException(
                        "Lifecycle abandonment complete ref/object verification failed");
            }
            return new Result(
                    expectedSource.name(), refsBefore, refsAfter, objectsBefore, objectsAfter,
                    true, true, true);
        }
    }

    private Object lock(String repositoryId) {
        return repositoryLocks.computeIfAbsent(repositoryId, ignored -> new Object());
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile()).setBare().build();
        if (!Files.exists(gitDirectory.resolve("config")) || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted lifecycle-abandonment repository is not initialized");
        }
        return repository;
    }

    private static boolean supportsExpectedId(Repository repository) {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
        return repository.isBare() && format == 1 && "reftable".equalsIgnoreCase(refStorage)
                && repository.getRefDatabase().performsAtomicTransactions();
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        Ref ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            throw new IllegalStateException(
                    "Required lifecycle-abandonment ref is unavailable: " + refName);
        }
        return ref.getObjectId();
    }

    private static Map<String, String> refs(Repository repository) throws IOException {
        Map<String, String> refs = new HashMap<>();
        for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS)) {
            if (ref.getObjectId() != null) refs.put(ref.getName(), ref.getObjectId().name());
        }
        return Map.copyOf(refs);
    }

    private static Set<String> objectInventory(Repository repository) throws IOException {
        Path objects = repository.getDirectory().toPath().resolve("objects");
        if (!Files.exists(objects)) return Set.of();
        Set<String> inventory = new HashSet<>();
        try (var paths = Files.walk(objects)) {
            for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) {
                inventory.add(objects.relativize(path).toString().replace('\\', '/')
                        + ":" + Files.size(path) + ":" + sha256(path));
            }
        }
        return Set.copyOf(inventory);
    }

    private static String sha256(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = Files.newInputStream(path)) {
                byte[] buffer = new byte[8192];
                for (int count; (count = input.read(buffer)) >= 0; ) {
                    if (count > 0) digest.update(buffer, 0, count);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> work) {
        return Mono.fromCallable(work::get).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> { T get() throws Exception; }
}
