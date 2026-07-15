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
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleStartPort;
import works.magrathea.git.governance.repository.application.InspectLifecycleStartStatePort;

/** Real local bare-JGit/reftable expected-zero lifecycle-start adapter. */
public final class LocalBareLifecycleStartAdapter implements
        InspectLifecycleStartStatePort,
        ExecuteValidatedLifecycleStartPort,
        AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Map<String, Object> repositoryLocks = new ConcurrentHashMap<>();

    public LocalBareLifecycleStartAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(
                4, 128, "governance-lifecycle-start-hosted-git");
    }

    @Override
    public Mono<Snapshot> inspect(String repositoryId, String originRef, String destinationRef) {
        return blocking(() -> {
            synchronized (lock(repositoryId)) {
                try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                    ObjectId origin = requiredRef(repository, originRef);
                    walk.parseCommit(origin);
                    Ref destination = repository.exactRef(destinationRef);
                    return new Snapshot(
                            origin.name(), destination == null || destination.getObjectId() == null,
                            refs(repository), objectInventory(repository));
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
            if (!supportsExpectedZero(repository)) {
                throw new IllegalStateException("Lifecycle start requires atomic JGit reftable refs");
            }
            ObjectId expectedOrigin = ObjectId.fromString(command.expectedOriginObjectId());
            ObjectId currentOrigin = requiredRef(repository, command.originRef());
            Ref currentDestination = repository.exactRef(command.destinationRef());
            if (!currentOrigin.equals(expectedOrigin)) {
                throw new IllegalStateException("Lifecycle start origin changed immediately before CAS");
            }
            if (currentDestination != null && currentDestination.getObjectId() != null) {
                throw new IllegalStateException("Lifecycle start destination is present immediately before CAS");
            }
            walk.parseCommit(expectedOrigin);
            Map<String, String> refsBefore = refs(repository);
            Set<String> objectsBefore = objectInventory(repository);

            RefUpdate update = repository.updateRef(command.destinationRef());
            update.setExpectedOldObjectId(ObjectId.zeroId());
            update.setNewObjectId(expectedOrigin);
            update.setForceUpdate(false);
            update.setRefLogMessage("start lifecycle " + command.principalId(), false);
            RefUpdate.Result updateResult = update.update(walk);
            if (updateResult != RefUpdate.Result.NEW) {
                throw new IllegalStateException("Expected-zero lifecycle ref CAS failed: " + updateResult);
            }

            ObjectId resultingDestination = requiredRef(repository, command.destinationRef());
            ObjectId resultingOrigin = requiredRef(repository, command.originRef());
            Map<String, String> refsAfter = refs(repository);
            Set<String> objectsAfter = objectInventory(repository);
            Map<String, String> expectedRefs = new HashMap<>(refsBefore);
            expectedRefs.put(command.destinationRef(), expectedOrigin.name());
            boolean verified = resultingDestination.equals(expectedOrigin)
                    && resultingOrigin.equals(expectedOrigin)
                    && refsAfter.equals(Map.copyOf(expectedRefs))
                    && objectsAfter.equals(objectsBefore);
            if (!verified) {
                throw new IllegalStateException("Lifecycle start complete ref/object verification failed");
            }
            return new Result(
                    resultingOrigin.name(), resultingDestination.name(), refsBefore, refsAfter,
                    objectsBefore, objectsAfter, true, true);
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
            throw new IOException("Hosted lifecycle-start repository is not initialized");
        }
        return repository;
    }

    private static boolean supportsExpectedZero(Repository repository) {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong("core", null, "repositoryFormatVersion", 0);
        return repository.isBare() && format == 1 && "reftable".equalsIgnoreCase(refStorage)
                && repository.getRefDatabase().performsAtomicTransactions();
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        Ref ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            throw new IllegalStateException("Required lifecycle-start ref is unavailable: " + refName);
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
