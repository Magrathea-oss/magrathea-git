package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.ObjectWalk;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.ProtocolV2Hook;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceivePack;
import org.eclipse.jgit.transport.UploadPack;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.Admission;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.CommandResult;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.CommandStatus;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.Completion;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.MechanicalResult;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.ProposedRefUpdate;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.StaleExpectedOldRejection;

/**
 * SSH Git protocol adapter for existing local bare hosted repositories.
 *
 * <p>Stable repository identities use the same Base64 URL-safe, no-padding directory mapping as
 * the hosted bootstrap and raw receive-pack mutation adapters. Lookup never initializes storage.
 * Upload-pack and receive-pack filesystem/JGit work is isolated on their supplied bounded
 * schedulers. Source-compatible constructors continue to use one scheduler for both workloads.
 */
public final class LocalBareSshGitProtocolAdapter implements SshGitProtocolPort {

    private static final String POLICY_REJECTION = "ref update rejected";

    private final Path repositoriesRoot;
    private final Path quarantinesRoot;
    private final SshReceivePackPolicyPort receivePackPolicy;
    private final Scheduler uploadPackScheduler;
    private final Scheduler receivePackScheduler;

    public LocalBareSshGitProtocolAdapter(
            Path repositoriesRoot,
            SshReceivePackPolicyPort receivePackPolicy,
            Scheduler blockingScheduler) {
        this(
                repositoriesRoot,
                repositoriesRoot.resolve(".receive-pack-quarantine"),
                receivePackPolicy,
                blockingScheduler,
                blockingScheduler);
    }

    public LocalBareSshGitProtocolAdapter(
            Path repositoriesRoot,
            Path quarantinesRoot,
            SshReceivePackPolicyPort receivePackPolicy,
            Scheduler blockingScheduler) {
        this(
                repositoriesRoot,
                quarantinesRoot,
                receivePackPolicy,
                blockingScheduler,
                blockingScheduler);
    }

    public LocalBareSshGitProtocolAdapter(
            Path repositoriesRoot,
            SshReceivePackPolicyPort receivePackPolicy,
            Scheduler uploadPackScheduler,
            Scheduler receivePackScheduler) {
        this(
                repositoriesRoot,
                repositoriesRoot.resolve(".receive-pack-quarantine"),
                receivePackPolicy,
                uploadPackScheduler,
                receivePackScheduler);
    }

    public LocalBareSshGitProtocolAdapter(
            Path repositoriesRoot,
            Path quarantinesRoot,
            SshReceivePackPolicyPort receivePackPolicy,
            Scheduler uploadPackScheduler,
            Scheduler receivePackScheduler) {
        this.repositoriesRoot = Objects.requireNonNull(repositoriesRoot, "repositoriesRoot");
        this.quarantinesRoot = Objects.requireNonNull(quarantinesRoot, "quarantinesRoot");
        this.receivePackPolicy = Objects.requireNonNull(receivePackPolicy, "receivePackPolicy");
        this.uploadPackScheduler = Objects.requireNonNull(
                uploadPackScheduler, "uploadPackScheduler");
        this.receivePackScheduler = Objects.requireNonNull(
                receivePackScheduler, "receivePackScheduler");
    }

    @Override
    public Mono<Void> execute(Request request) {
        Objects.requireNonNull(request, "request");
        return Mono.<Void>defer(() -> {
            try {
                executeBlocking(request);
                return Mono.empty();
            } catch (Exception failure) {
                return Mono.error(failure);
            }
        }).subscribeOn(schedulerFor(request));
    }

    private Scheduler schedulerFor(Request request) {
        return switch (request.command()) {
            case UPLOAD_PACK -> uploadPackScheduler;
            case RECEIVE_PACK -> receivePackScheduler;
        };
    }

    private void executeBlocking(Request request) throws IOException {
        try (Repository repository = openExisting(request.repositoryId())) {
            switch (request.command()) {
                case UPLOAD_PACK -> upload(repository, request);
                case RECEIVE_PACK -> receive(repository, request);
            }
        }
    }

    private void upload(Repository repository, Request request) throws IOException {
        boolean protocolV2 = request.protocolParameters().equals(List.of(GitProtocolConstants.VERSION_2_REQUEST));
        if (!repository.getObjectDatabase().getShallowCommits().isEmpty()) {
            NativeUploadPack.serve(repository, request.input(), request.output(), protocolV2);
            return;
        }
        var unbornTarget = EmptyRepositoryUnbornHeadV2Responder.unbornTarget(repository, request.protocolParameters());
        if (unbornTarget.isPresent()) {
            EmptyRepositoryUnbornHeadV2Responder.respond(
                    request.input(), request.output(), unbornTarget.orElseThrow());
            return;
        }
        var input = RelativeDepthUploadPack.appliesTo(repository, request.protocolParameters())
                ? new RelativeDepthUploadPack.Requests(request.input()) : request.input();
        ProtocolV2Hook hook = input instanceof RelativeDepthUploadPack.Requests relative ? relative : ProtocolV2Hook.DEFAULT;
        try (UploadPack uploadPack = new UploadPack(repository)) {
            uploadPack.setExtraParameters(request.protocolParameters());
            OutputStream output = request.output();
            if (protocolV2) {
                var symbolicRefs = new SymbolicRefsUploadPack(uploadPack, repository, output, hook);
                output = symbolicRefs;
                hook = symbolicRefs;
            }
            if (UnbornHeadUploadPack.appliesTo(repository, request.protocolParameters())) {
                UnbornHeadUploadPack.upload(uploadPack, repository, input, output, request.error(), hook);
            } else {
                uploadPack.setProtocolV2Hook(hook);
                uploadPack.upload(input, output, request.error());
            }
        } catch (RelativeDepthUploadPack.Handoff relative) {
            NativeUploadPack.resumeV2(repository, relative.input(), request.output());
        }
    }

    private void receive(Repository target, Request request) throws IOException {
        Path quarantineDirectory = createQuarantine(target);
        Throwable receiveFailure = null;
        try (Repository quarantine = openQuarantine(quarantineDirectory);
                Repository receivePackRepository =
                        new QuarantinedReceivePackRepository(target, quarantine)) {
            receiveFromQuarantine(target, receivePackRepository, request);
        } catch (IOException | RuntimeException | Error failure) {
            receiveFailure = failure;
            throw failure;
        } finally {
            try {
                deleteDirectory(quarantineDirectory);
            } catch (IOException cleanupFailure) {
                if (receiveFailure != null) {
                    receiveFailure.addSuppressed(cleanupFailure);
                } else {
                    throw cleanupFailure;
                }
            }
        }
    }

    private void receiveFromQuarantine(
            Repository target, Repository quarantine, Request request) throws IOException {
        ReceivePack receivePack = new ReceivePack(quarantine);
        AtomicReference<PolicyContext> accepted = new AtomicReference<>();
        receivePack.setPreReceiveHook((ignored, commands) -> {
            if (commands.size() != 1) {
                reject(commands);
                return;
            }
            List<ProposedRefUpdate> proposed = commands.stream()
                    .map(command -> new ProposedRefUpdate(
                            command.getRefName(),
                            command.getOldId().name(),
                            command.getNewId().name()))
                    .toList();
            var policyRequest = new SshReceivePackPolicyPort.Request(
                    request.principalId(), request.repositoryId(), proposed);
            try {
                Admission admission = receivePackPolicy.evaluate(policyRequest);
                if (admission == null
                        || admission.decision() != SshReceivePackPolicyPort.Decision.ALLOW) {
                    reject(commands);
                    return;
                }
                promoteAcceptedObjects(quarantine, target, commands);
                accepted.set(new PolicyContext(policyRequest, admission));
            } catch (Exception policyOrPromotionFailure) {
                reject(commands);
            }
        });
        receivePack.setPostReceiveHook((ignored, successfulCommands) -> {
            PolicyContext context = accepted.get();
            if (context == null) {
                return;
            }
            List<ReceiveCommand> allCommands = List.copyOf(receivePack.getAllCommands());
            if (successfulCommands.isEmpty()
                    && allCommands.size() == 1
                    && allCommands.getFirst().getResult() == ReceiveCommand.Result.LOCK_FAILURE) {
                ReceiveCommand stale = allCommands.getFirst();
                receivePackPolicy.rejectStaleExpectedOld(new StaleExpectedOldRejection(
                        context.admission().attemptId().orElseThrow(),
                        stale.getRefName(),
                        stale.getOldId().name(),
                        stale.getNewId().name(),
                        currentObjectId(target, stale.getRefName()),
                        MechanicalResult.LOCK_FAILURE));
                return;
            }
            if (allCommands.isEmpty()
                    || successfulCommands.size() != allCommands.size()
                    || allCommands.stream().anyMatch(
                            command -> command.getResult() != ReceiveCommand.Result.OK)) {
                return;
            }
            List<CommandResult> results = allCommands.stream()
                    .map(command -> verifiedResult(target, command))
                    .toList();
            if (results.stream().anyMatch(result -> result.status() != CommandStatus.OK)) {
                return;
            }
            Map<String, String> resultingRefs = new LinkedHashMap<>();
            for (CommandResult result : results) {
                resultingRefs.put(result.refName(), currentObjectId(target, result.refName()));
            }
            receivePackPolicy.complete(new Completion(
                    context.admission().attemptId().orElseThrow(),
                    context.request(),
                    results,
                    resultingRefs));
        });
        receivePack.receive(request.input(), request.output(), request.error());
    }

    private static void promoteAcceptedObjects(
            Repository quarantine,
            Repository target,
            Iterable<ReceiveCommand> commands) throws IOException {
        try (ObjectWalk walk = new ObjectWalk(quarantine);
                ObjectInserter inserter = target.newObjectInserter()) {
            for (ReceiveCommand command : commands) {
                if (!ObjectId.zeroId().equals(command.getNewId())) {
                    walk.markStart(walk.parseAny(command.getNewId()));
                }
            }
            RevObject object;
            while ((object = walk.next()) != null) {
                copyIfAbsent(quarantine, target, inserter, object);
            }
            while ((object = walk.nextObject()) != null) {
                copyIfAbsent(quarantine, target, inserter, object);
            }
            inserter.flush();
            for (ReceiveCommand command : commands) {
                if (!ObjectId.zeroId().equals(command.getNewId())
                        && !target.getObjectDatabase().has(command.getNewId())) {
                    throw new IOException("Accepted receive-pack object promotion was incomplete");
                }
            }
        }
    }

    private static void copyIfAbsent(
            Repository source,
            Repository target,
            ObjectInserter inserter,
            RevObject object) throws IOException {
        if (target.getObjectDatabase().has(object)) {
            return;
        }
        ObjectLoader loader = source.open(object);
        try (var input = loader.openStream()) {
            ObjectId inserted = inserter.insert(loader.getType(), loader.getSize(), input);
            if (!inserted.equals(object)) {
                throw new IOException("Accepted receive-pack object identity changed during promotion");
            }
        }
    }

    private static void reject(Iterable<ReceiveCommand> commands) {
        commands.forEach(command -> command.setResult(
                ReceiveCommand.Result.REJECTED_OTHER_REASON,
                POLICY_REJECTION));
    }

    private static CommandResult verifiedResult(
            Repository repository,
            ReceiveCommand command) {
        String actual = currentObjectId(repository, command.getRefName());
        CommandStatus status = command.getResult() == ReceiveCommand.Result.OK
                        && actual.equals(command.getNewId().name())
                ? CommandStatus.OK
                : CommandStatus.REJECTED;
        return new CommandResult(
                command.getRefName(),
                command.getOldId().name(),
                command.getNewId().name(),
                status);
    }

    private static String currentObjectId(Repository repository, String refName) {
        try {
            var ref = repository.exactRef(refName);
            return ref == null || ref.getObjectId() == null
                    ? org.eclipse.jgit.lib.ObjectId.zeroId().name()
                    : ref.getObjectId().name();
        } catch (IOException failure) {
            throw new IllegalStateException("Could not verify receive-pack post-state", failure);
        }
    }

    private Repository openExisting(String repositoryId) throws IOException {
        Path gitDirectory = repositoriesRoot.resolve(encoded(repositoryId) + ".git");
        if (!Files.isDirectory(gitDirectory)
                || !Files.isRegularFile(gitDirectory.resolve("config"))) {
            throw new IOException("Hosted Git repository is unavailable");
        }
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
        if (!repository.isBare() || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted Git repository is unavailable");
        }
        return repository;
    }

    private Path createQuarantine(Repository target) throws IOException {
        Files.createDirectories(quarantinesRoot);
        Path quarantineDirectory = null;
        try {
            quarantineDirectory = Files.createTempDirectory(
                    quarantinesRoot, "receive-pack-");
            try (Repository repository = FileRepositoryBuilder.create(
                    quarantineDirectory.toFile())) {
                repository.create(true);
            }
            Path targetObjects = target.getDirectory().toPath()
                    .resolve("objects")
                    .toRealPath();
            String alternate = targetObjects.toString();
            if (alternate.indexOf('\n') >= 0 || alternate.indexOf('\r') >= 0) {
                throw new IOException("Target object storage cannot be represented as an alternate");
            }
            Path alternates = quarantineDirectory.resolve("objects/info/alternates");
            Files.createDirectories(alternates.getParent());
            Files.writeString(
                    alternates,
                    alternate + "\n",
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE_NEW);
            return quarantineDirectory;
        } catch (IOException | RuntimeException failure) {
            if (quarantineDirectory != null) {
                try {
                    deleteDirectory(quarantineDirectory);
                } catch (IOException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    private static Repository openQuarantine(Path quarantineDirectory) throws IOException {
        Repository quarantine = new FileRepositoryBuilder()
                .setGitDir(quarantineDirectory.toFile())
                .setBare()
                .build();
        if (!quarantine.isBare() || !quarantine.getObjectDatabase().exists()) {
            quarantine.close();
            throw new IOException("Receive-pack quarantine is unavailable");
        }
        return quarantine;
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static String encoded(String repositoryId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.getBytes(StandardCharsets.UTF_8));
    }

    private record PolicyContext(
            SshReceivePackPolicyPort.Request request,
            Admission admission) {
    }
}
