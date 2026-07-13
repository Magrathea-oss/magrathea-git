package works.magrathea.git.governance.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ProfileCustomizationDraft;
import works.magrathea.git.governance.repository.application.ProfileCustomizationSource;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolveProfileCustomizationSourcePort;
import works.magrathea.git.governance.repository.application.StartProfileCustomizationPort;

/** Application command handler for starting the non-enforcing draft required by {@code @REQ-GOV-005}. */
public final class StartProfileCustomizationUseCase {

    private final ProfileCustomizationAuthorizationPort authorization;
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolveProfileCustomizationSourcePort sources;
    private final StartProfileCustomizationPort drafts;

    public StartProfileCustomizationUseCase(
            ProfileCustomizationAuthorizationPort authorization,
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolveProfileCustomizationSourcePort sources,
            StartProfileCustomizationPort drafts) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.drafts = Objects.requireNonNull(drafts, "drafts");
    }

    /** Reauthorizes, resolves exact immutable authority, and durably starts one replay-safe draft. */
    public Mono<ProfileCustomizationDraft> start(StartProfileCustomizationCommand command) {
        Objects.requireNonNull(command, "command");
        return authorization.mayCustomize(
                        command.authorId(),
                        command.repositoryId(),
                        command.sourceFamily(),
                        command.sourceVersion())
                .flatMap(allowed -> allowed
                        ? bindings.resolve(command.repositoryId())
                        : Mono.error(new SecurityException("Profile customization is not authorized")))
                .map(binding -> requireExactBinding(command, binding))
                .flatMap(binding -> sources.resolveCustomizationSource(
                                command.sourceFamily(), command.sourceVersion())
                        .map(source -> requireExactSource(binding, source)))
                .map(source -> newDraft(command, source))
                .flatMap(drafts::start);
    }

    private static RepositoryProfileBinding requireExactBinding(
            StartProfileCustomizationCommand command,
            RepositoryProfileBinding binding) {
        if (!binding.family().equals(command.sourceFamily())
                || !binding.version().equals(command.sourceVersion())) {
            throw new IllegalArgumentException(
                    "Customization source must be the repository's exact current binding");
        }
        return binding;
    }

    private static ProfileCustomizationSource requireExactSource(
            RepositoryProfileBinding binding,
            ProfileCustomizationSource source) {
        if (!source.profile().family().equals(binding.family())
                || !source.profile().version().equals(binding.version())
                || !source.profile().semanticHash().equals(binding.semanticHash())) {
            throw new IllegalStateException(
                    "Published customization source does not match the current binding");
        }
        return source;
    }

    private static ProfileCustomizationDraft newDraft(
            StartProfileCustomizationCommand command,
            ProfileCustomizationSource source) {
        String draftId = stableDraftId(command, source);
        String yaml = source.profile().sourceYaml();
        return new ProfileCustomizationDraft(
                draftId,
                command.authorId(),
                command.repositoryId(),
                source.profile().family(),
                source.profile().version(),
                source.profile().semanticHash(),
                source.sourceRevision(),
                yaml,
                yaml,
                command.idempotencyKey(),
                ProfileCustomizationDraft.Status.DRAFT,
                Optional.empty(),
                false);
    }

    private static String stableDraftId(
            StartProfileCustomizationCommand command,
            ProfileCustomizationSource source) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(framed(command.authorId()));
            digest.update(framed(command.repositoryId()));
            digest.update(framed(source.profile().family()));
            digest.update(framed(source.profile().version()));
            digest.update(framed(source.profile().semanticHash()));
            digest.update(framed(source.sourceRevision()));
            digest.update(framed(command.idempotencyKey()));
            return "draft-" + HexFormat.of().formatHex(digest.digest(), 0, 16);
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }

    private static byte[] framed(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        return (bytes.length + ":" + value + "\n").getBytes(StandardCharsets.UTF_8);
    }
}
