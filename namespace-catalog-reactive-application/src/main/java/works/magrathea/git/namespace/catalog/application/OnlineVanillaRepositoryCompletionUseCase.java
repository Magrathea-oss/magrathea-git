package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntegrityException.Reason;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort.Request;

/**
 * Online VANILLA completion process manager for {@code REQ-REPO-005}.
 *
 * <p>The service loads one exact revision-1 INTENT, reauthorizes the retained principal against
 * its stable parent immediately before UUID-only Git collaboration, and reauthorizes again
 * immediately before the conditional SQLite completion transaction. It does not hydrate READY
 * replay, publish clone/REST facts, or collaborate with SSH keys or Repository Governance.</p>
 */
public final class OnlineVanillaRepositoryCompletionUseCase {

    public static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";

    private final GroupCatalogAuthorizationPort authorization;
    private final OnlineVanillaRepositoryCompletionIntentPort intentPort;
    private final OnlineVanillaHostedRepositoryReadinessPort hostedRepositoryPort;
    private final OnlineVanillaRepositoryCompletionPort completionPort;

    public OnlineVanillaRepositoryCompletionUseCase(
            GroupCatalogAuthorizationPort authorization,
            OnlineVanillaRepositoryCompletionIntentPort intentPort,
            OnlineVanillaHostedRepositoryReadinessPort hostedRepositoryPort,
            OnlineVanillaRepositoryCompletionPort completionPort) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.intentPort = Objects.requireNonNull(intentPort, "intentPort");
        this.hostedRepositoryPort = Objects.requireNonNull(
                hostedRepositoryPort, "hostedRepositoryPort");
        this.completionPort = Objects.requireNonNull(completionPort, "completionPort");
    }

    /** Returns exactly one READY result after hosted verification and atomic catalog commit. */
    public Mono<Result> execute(OnlineVanillaRepositoryCompletionCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> intentPort.loadExactIntent(command.idempotencyKey()))
                .switchIfEmpty(Mono.error(new OnlineVanillaRepositoryCompletionIntegrityException(
                        command.idempotencyKey(), Reason.INTENT_NOT_AVAILABLE)))
                .flatMap(intent -> authorize(intent)
                        .then(Mono.defer(() -> hostedRepositoryPort
                                .provisionAndVerifyEmpty(intent.repositoryId())))
                        .flatMap(storageVerification -> authorize(intent)
                                .then(Mono.defer(() -> completionPort.complete(
                                        new Request(intent, storageVerification))))))
                .map(completed -> new Result(
                        Outcome.READY,
                        completed.repository().id(),
                        completed.repository().parentId(),
                        completed.repository().name(),
                        completed.repository().kind(),
                        completed.repository().state(),
                        completed.canonicalRoute()));
    }

    private Mono<Void> authorize(Intent intent) {
        return Mono.defer(() -> authorization.resolveCurrentPrincipalCapabilities(
                        intent.principalId().toString(), intent.parentGroupId()))
                .map(capabilities -> capabilities.contains(REQUIRED_CAPABILITY))
                .defaultIfEmpty(false)
                .flatMap(authorized -> Boolean.TRUE.equals(authorized)
                        ? Mono.empty()
                        : Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "Current stable-parent Repository creation is not authorized")));
    }

    /** Exact post-commit application result for this completion slice. */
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
            if (outcome != Outcome.READY
                    || repositoryKind != RepositoryKind.VANILLA
                    || repositoryState != RepositoryState.READY
                    || canonicalRoute.isBlank()) {
                throw new IllegalArgumentException("Incomplete online completion result");
            }
        }
    }

    public enum Outcome {
        READY
    }
}
