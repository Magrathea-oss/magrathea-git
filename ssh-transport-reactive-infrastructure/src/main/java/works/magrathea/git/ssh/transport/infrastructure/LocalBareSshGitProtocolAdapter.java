package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceivePack;
import org.eclipse.jgit.transport.UploadPack;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.Decision;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.ProposedRefUpdate;

/**
 * JGit SSH protocol adapter for existing local bare hosted repositories.
 *
 * <p>Stable repository identities use the same Base64 URL-safe, no-padding directory mapping as
 * the hosted bootstrap and raw receive-pack mutation adapters. Lookup never initializes storage.
 * All filesystem and JGit work is subscribed on the supplied bounded scheduler.
 */
public final class LocalBareSshGitProtocolAdapter implements SshGitProtocolPort {

    private static final String POLICY_REJECTION = "ref update rejected";

    private final Path repositoriesRoot;
    private final SshReceivePackPolicyPort receivePackPolicy;
    private final Scheduler blockingScheduler;

    public LocalBareSshGitProtocolAdapter(
            Path repositoriesRoot,
            SshReceivePackPolicyPort receivePackPolicy,
            Scheduler blockingScheduler) {
        this.repositoriesRoot = Objects.requireNonNull(repositoriesRoot, "repositoriesRoot");
        this.receivePackPolicy = Objects.requireNonNull(receivePackPolicy, "receivePackPolicy");
        this.blockingScheduler = Objects.requireNonNull(blockingScheduler, "blockingScheduler");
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
        }).subscribeOn(blockingScheduler);
    }

    private void executeBlocking(Request request) throws IOException {
        try (Repository repository = openExisting(request.repositoryId())) {
            switch (request.command()) {
                case UPLOAD_PACK -> new UploadPack(repository).upload(
                        request.input(), request.output(), request.error());
                case RECEIVE_PACK -> receive(repository, request);
            }
        }
    }

    private void receive(Repository repository, Request request) throws IOException {
        ReceivePack receivePack = new ReceivePack(repository);
        receivePack.setPreReceiveHook((ignored, commands) -> {
            List<ProposedRefUpdate> proposed = commands.stream()
                    .map(command -> new ProposedRefUpdate(
                            command.getRefName(),
                            command.getOldId().name(),
                            command.getNewId().name()))
                    .toList();
            Decision decision;
            try {
                decision = receivePackPolicy.evaluate(new SshReceivePackPolicyPort.Request(
                        request.principalId(), request.repositoryId(), proposed));
            } catch (RuntimeException policyFailure) {
                decision = Decision.DENY;
            }
            if (decision != Decision.ALLOW) {
                commands.forEach(command -> command.setResult(
                        ReceiveCommand.Result.REJECTED_OTHER_REASON,
                        POLICY_REJECTION));
            }
        });
        receivePack.receive(request.input(), request.output(), request.error());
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

    private static String encoded(String repositoryId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.getBytes(StandardCharsets.UTF_8));
    }
}
