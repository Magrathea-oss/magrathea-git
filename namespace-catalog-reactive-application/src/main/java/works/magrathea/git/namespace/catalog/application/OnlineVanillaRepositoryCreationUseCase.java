package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Facts;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Operation;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort.Request;

/**
 * Online VANILLA creation process manager for {@code REQ-SQLITE-011} and completed replay in
 * {@code REQ-REPO-007}.
 *
 * <p>Every invocation, including exact replay, resolves current
 * {@code CREATE_REPOSITORY} authorization against the non-null stable parent. It then delegates
 * the six-fact versioned fingerprint and one atomic SQLite begin/replay operation. Exact replay
 * may return the retained recovery-required INTENT result or the retained READY completed result.
 * This use case does not call stopped-service provisioning, hosted Git, SSH keys, readiness,
 * governance, or {@link GroupCatalogService}.</p>
 */
public final class OnlineVanillaRepositoryCreationUseCase {

    public static final int CONTRACT_VERSION = 1;
    public static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";

    private final GroupCatalogAuthorizationPort authorization;
    private final OnlineVanillaRepositoryCreationFingerprintPort fingerprintPort;
    private final OnlineVanillaRepositoryCreationBeginPort beginPort;

    public OnlineVanillaRepositoryCreationUseCase(
            GroupCatalogAuthorizationPort authorization,
            OnlineVanillaRepositoryCreationFingerprintPort fingerprintPort,
            OnlineVanillaRepositoryCreationBeginPort beginPort) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.fingerprintPort = Objects.requireNonNull(fingerprintPort, "fingerprintPort");
        this.beginPort = Objects.requireNonNull(beginPort, "beginPort");
    }

    /** Returns one exact durable result only after current authorization and commit/replay. */
    public Mono<Result> execute(OnlineVanillaRepositoryCreationCommand command) {
        Objects.requireNonNull(command, "command");
        return authorize(command)
                .then(Mono.defer(() -> fingerprintPort.fingerprint(fingerprintFacts(command))))
                .flatMap(fingerprint -> beginPort.begin(new Request(
                        command.idempotencyKey(),
                        fingerprint.contractVersion(),
                        fingerprint.value(),
                        command.principalId(),
                        command.parentGroupId(),
                        command.repositoryName(),
                        RepositoryKind.VANILLA)))
                .map(begin -> new Result(
                        Outcome.valueOf(begin.effect().name()),
                        begin.repository().id(),
                        begin.repository().parentId(),
                        begin.repository().name(),
                        begin.repository().kind(),
                        begin.repository().state(),
                        begin.canonicalRoute()));
    }

    private Mono<Void> authorize(OnlineVanillaRepositoryCreationCommand command) {
        return Mono.defer(() -> authorization.resolveCurrentPrincipalCapabilities(
                        command.principalId().toString(), command.parentGroupId()))
                .map(capabilities -> capabilities.contains(REQUIRED_CAPABILITY))
                .defaultIfEmpty(false)
                .flatMap(authorized -> Boolean.TRUE.equals(authorized)
                        ? Mono.empty()
                        : Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "Current stable-parent Repository creation is not authorized")));
    }

    private static Facts fingerprintFacts(OnlineVanillaRepositoryCreationCommand command) {
        return new Facts(
                Operation.CREATE_VANILLA_REPOSITORY,
                CONTRACT_VERSION,
                command.principalId(),
                command.parentGroupId(),
                command.repositoryName(),
                RepositoryKind.VANILLA);
    }

    /** Exact result fields returned for the first begin and every exact replay. */
    public record Result(
            Outcome outcome,
            RepositoryId repositoryId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            RepositoryKind repositoryKind,
            RepositoryState repositoryState,
            String canonicalRoute) {

        public Result {
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(repositoryName, "repositoryName");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            Objects.requireNonNull(repositoryState, "repositoryState");
            Objects.requireNonNull(canonicalRoute, "canonicalRoute");
        }
    }

    public enum Outcome {
        STARTED,
        REPLAYED
    }
}
