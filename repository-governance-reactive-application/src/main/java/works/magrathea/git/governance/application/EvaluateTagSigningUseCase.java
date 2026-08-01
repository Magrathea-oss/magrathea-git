package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BeginTagSigningPort;
import works.magrathea.git.governance.repository.application.CompleteTagSigningPort;
import works.magrathea.git.governance.repository.application.ExecuteValidatedTagSigningPort;
import works.magrathea.git.governance.repository.application.InspectCurrentTagSigningGitStatePort;
import works.magrathea.git.governance.repository.application.LoadCurrentTagSigningStatePort;
import works.magrathea.git.governance.repository.application.LoadTagSigningCompletionPort;
import works.magrathea.git.governance.repository.application.ResolveTagSigningAuthorizationPort;
import works.magrathea.git.governance.repository.application.TagSigningCompletion;
import works.magrathea.git.governance.repository.application.TagSigningIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/**
 * REQ-GOV-034 typed application boundary for evaluating tag signing mode capability.
 * Tag signing is a capability check — no Git ref mutation, no BatchRefUpdate.
 * Durable intent precedes evaluation; replay on same key;
 * fingerprint conflict detection; RECOVERY_REQUIRED on stale intent.
 * Reauthorizes before capability evaluation. No network/mutable trust lookup.
 * <p>The evaluation uses the compiled policy from the command directly,
 * not the currently bound profile, because tag signing mode evaluation
 * is about a candidate profile being published, bound, or preflighted.</p>
 */
public final class EvaluateTagSigningUseCase {

    private static final String TAG_SIGNING = "tag-signing";

    private final LoadCurrentTagSigningStatePort tagSigningStates;
    private final ResolveTagSigningAuthorizationPort authorizations;
    private final InspectCurrentTagSigningGitStatePort hostedGitState;
    private final ExecuteValidatedTagSigningPort hostedGit;
    private final LoadTagSigningCompletionPort replays;
    private final BeginTagSigningPort intents;
    private final CompleteTagSigningPort completions;

    public EvaluateTagSigningUseCase(
            LoadCurrentTagSigningStatePort tagSigningStates,
            ResolveTagSigningAuthorizationPort authorizations,
            InspectCurrentTagSigningGitStatePort hostedGitState,
            ExecuteValidatedTagSigningPort hostedGit,
            LoadTagSigningCompletionPort replays,
            BeginTagSigningPort intents,
            CompleteTagSigningPort completions) {
        this.tagSigningStates = Objects.requireNonNull(tagSigningStates, "tagSigningStates");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.hostedGitState = Objects.requireNonNull(hostedGitState, "hostedGitState");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.replays = Objects.requireNonNull(replays, "replays");
        this.intents = Objects.requireNonNull(intents, "intents");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the declared tag signing capability evaluation or returns the same
     * durable completion on same-key replay. */
    public Mono<TagSigningReceipt> evaluate(TagSigningCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.fingerprint();
        return replays.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .map(completion -> receiptFromCompletion(completion,
                        command.bindingRevision(), command.bindingSemanticHash(), true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    TagSigningIntent intent = intent(command, accepted, fingerprint);
                    return intents.begin(intent).flatMap(result -> {
                        if (result instanceof BeginTagSigningPort.Replay replay) {
                            return Mono.just(receiptFromCompletion(replay.completion(),
                                    command.bindingRevision(), command.bindingSemanticHash(), true));
                        }
                        return validateCurrent(command)
                                .flatMap(current -> evaluateAfterReauthorization(
                                        command, intent, accepted, current));
                    });
                }));
    }

    private Mono<TagSigningReceipt> evaluateAfterReauthorization(
            TagSigningCommand command,
            TagSigningIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.authorization().decision().equals(accepted.authorization().decision())
                || !current.authorization().diagnostics().equals(accepted.authorization().diagnostics())) {
            return Mono.error(new IllegalStateException(
                    "Tag signing authorization changed after durable intent"));
        }

        // Capability check — verify provider availability from adapter (no network/mutable trust)
        ExecuteValidatedTagSigningPort.Command gitCommand = new ExecuteValidatedTagSigningPort.Command(
                command.repositoryId(), command.principalId(), command.providerId());
        return hostedGit.check(gitCommand)
                .map(result -> {
                    TagSigningFacts facts = new TagSigningFacts(
                            command.chosenTagMode(), result.providerAvailable());
                    TagSigningAuthorization authorization =
                            command.compiledPolicy().authorizeTagSigning(facts);
                    TagSigningReceipt receipt = validateAuthorization(
                            command, current, authorization, result);
                    return receipt;
                })
                .map(receipt -> completion(command, intent, current, receipt))
                .flatMap(completion -> completions.complete(intent, completion)
                        .thenReturn(receiptFromCompletion(completion,
                                intent.bindingRevision(), intent.semanticHash(), false)));
    }

    private Mono<ValidatedContext> validateCurrent(TagSigningCommand command) {
        return Mono.zip(
                    tagSigningStates.load(command.repositoryId())
                            .switchIfEmpty(Mono.error(new IllegalStateException(
                                    "Current durable tag signing state is unavailable"))),
                    authorizations.isAuthorized(command.repositoryId(), command.principalId()),
                    hostedGitState.inspect(command.repositoryId()))
                .map(current -> authorize(command, current.getT1(), current.getT2(), current.getT3()));
    }

    private ValidatedContext authorize(
            TagSigningCommand command,
            LoadCurrentTagSigningStatePort.Snapshot state,
            boolean currentlyAuthorized,
            InspectCurrentTagSigningGitStatePort.Snapshot git) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException(
                    "Principal is not currently authorized to evaluate tag signing mode");
        }

        // Verify no network/mutable trust — the adapter must return local-only data
        TagSigningFacts facts = new TagSigningFacts(
                command.chosenTagMode(), git.providerAvailable());
        TagSigningAuthorization authorization =
                command.compiledPolicy().authorizeTagSigning(facts);
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-TAG-SIGN-UNKNOWN");
            throw new IllegalStateException(
                    "Current tag signing facts are denied by the exact active profile: " + diagnostics);
        }
        return new ValidatedContext(state, git, authorization);
    }

    private static TagSigningReceipt validateAuthorization(
            TagSigningCommand command,
            ValidatedContext current,
            TagSigningAuthorization authorization,
            ExecuteValidatedTagSigningPort.Result result) {
        // Verify offline decision — no network/mutable trust
        if (!result.providerAvailable() && command.chosenTagMode() == TagSigningMode.SIGNED_REQUIRED) {
            // Provider became unavailable after intent — re-check with current facts
            TagSigningFacts currentFacts = new TagSigningFacts(
                    command.chosenTagMode(), result.providerAvailable());
            TagSigningAuthorization reauth =
                    command.compiledPolicy().authorizeTagSigning(currentFacts);
            if (reauth.decision() != Decision.ALLOW) {
                String diagnostics = reauth.diagnostics().stream()
                        .map(Diagnostic::code)
                        .reduce((left, right) -> left + "," + right)
                        .orElse("GOV-TAG-SIGN-UNKNOWN");
                throw new IllegalStateException(
                        "Tag signing capability check denied after reauthorization: " + diagnostics);
            }
        }
        // Verify provider identity and trust input are pinned (no mutable trust)
        if (!result.providerId().equals(command.providerId())
                || !result.providerVersion().equals(command.providerVersion())
                || !result.immutableTrustInput().equals(command.immutableTrustInput())) {
            throw new IllegalStateException(
                    "Provider identity, version, or trust input changed during evaluation");
        }
        // Build receipt from the authorization
        TagSigningMode tagMode = command.chosenTagMode();
        Decision decision = authorization.decision();
        List<String> diagnostics = authorization.diagnostics().stream()
                .map(diag -> diag.code() + "=" + diag.message())
                .sorted().distinct().toList();
        Optional<TagDecisionEvidence> evidence = authorization.evidence();
        return new TagSigningReceipt(
                command.repositoryId(), tagMode, decision, diagnostics,
                evidence, command.bindingRevision(), command.bindingSemanticHash(), false);
    }

    private static TagSigningIntent intent(
            TagSigningCommand command, ValidatedContext context, String fingerprint) {
        InspectCurrentTagSigningGitStatePort.Snapshot git = context.git();
        return new TagSigningIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                command.bindingRevision(), command.profileFamily(), command.profileVersion(),
                command.bindingSemanticHash(),
                command.chosenTagMode(), git.providerAvailable(),
                git.providerId(), git.providerVersion(),
                git.immutableTrustInput(), git.trustVersions());
    }

    private static TagSigningCompletion completion(
            TagSigningCommand command,
            TagSigningIntent intent,
            ValidatedContext context,
            TagSigningReceipt receipt) {
        List<String> facts = new ArrayList<>(context.authorization().diagnostics().stream()
                .map(diag -> diag.code() + "=" + diag.message()).toList());
        facts.add("decision=" + receipt.decision().name());
        facts.add("chosenMode=" + command.chosenTagMode().name());
        facts.add("profileMode=" + command.chosenTagMode().name());
        facts.add("providerAvailable=" + context.git().providerAvailable());
        facts.add("providerId=" + context.git().providerId());
        facts.add("providerVersion=" + context.git().providerVersion());
        return new TagSigningCompletion(
                command.repositoryId(), command.idempotencyKey(), intent.requestFingerprint(),
                receipt.decision(), facts, receipt.decisionEvidence());
    }

    private static TagSigningReceipt receiptFromCompletion(
            TagSigningCompletion completion,
            long bindingRevision,
            String semanticHash,
            boolean isReplay) {
        TagSigningMode tagMode = TagSigningMode.UNSIGNED;
        for (String fact : completion.explanationFacts()) {
            if (fact.startsWith("chosenMode=")) {
                tagMode = TagSigningMode.valueOf(fact.substring("chosenMode=".length()));
                break;
            }
        }
        return new TagSigningReceipt(
                completion.repositoryId(),
                tagMode,
                completion.decision(),
                completion.explanationFacts(),
                completion.decisionEvidence(),
                bindingRevision,
                semanticHash,
                isReplay);
    }

    private record ValidatedContext(
            LoadCurrentTagSigningStatePort.Snapshot state,
            InspectCurrentTagSigningGitStatePort.Snapshot git,
            TagSigningAuthorization authorization) { }
}
