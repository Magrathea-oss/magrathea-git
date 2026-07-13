package works.magrathea.git.governance.application;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ProfileCustomizationDraft;
import works.magrathea.git.governance.repository.application.ProfileCustomizationPublication;
import works.magrathea.git.governance.repository.application.PublishProfileCustomizationPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ResolveProfileCustomizationDraftPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;

/** Application command handler for publishing a customization required by {@code @REQ-GOV-005}. */
public final class PublishProfileCustomizationUseCase {

    private final ProfileCustomizationAuthorizationPort authorization;
    private final ResolveProfileCustomizationDraftPort drafts;
    private final PublishProfileCustomizationPort draftPublications;
    private final ResolvePublishedProfileVersionPort profiles;
    private final PublishProfileVersionUseCase immutablePublication;

    public PublishProfileCustomizationUseCase(
            ProfileCustomizationAuthorizationPort authorization,
            ResolveProfileCustomizationDraftPort drafts,
            PublishProfileCustomizationPort draftPublications,
            ResolvePublishedProfileVersionPort profiles,
            PublishProfileVersionUseCase immutablePublication) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.drafts = Objects.requireNonNull(drafts, "drafts");
        this.draftPublications = Objects.requireNonNull(draftPublications, "draftPublications");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.immutablePublication = Objects.requireNonNull(immutablePublication, "immutablePublication");
    }

    /**
     * Reauthorizes, requires a new explicit identity/version, delegates strict public publication,
     * and marks only authoring state published; it never writes an active binding.
     */
    public Mono<ProfileCustomizationPublicationReceipt> publish(
            PublishProfileCustomizationCommand command) {
        Objects.requireNonNull(command, "command");
        return drafts.resolveDraft(command.draftId())
                .map(draft -> requireAuthor(command, draft))
                .flatMap(draft -> authorization.mayCustomize(
                                command.authorId(),
                                draft.repositoryId(),
                                draft.lineageFamily(),
                                draft.lineageVersion())
                        .flatMap(allowed -> allowed
                                ? continuePublication(command, draft)
                                : Mono.error(new SecurityException(
                                        "Profile customization publication is not authorized"))));
    }

    private Mono<ProfileCustomizationPublicationReceipt> continuePublication(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft) {
        requireNewIdentityOrVersion(command, draft);
        if (draft.status() == ProfileCustomizationDraft.Status.PUBLISHED) {
            ProfileCustomizationPublication completed = requireSameRequest(command, draft);
            return profiles.resolve(completed.family(), completed.version())
                    .map(profile -> requireCompletedProfile(draft, completed, profile))
                    .map(profile -> receipt(draft.draftId(), profile, true));
        }
        if (draft.publication().isPresent()) {
            ProfileCustomizationPublication prepared = requireSameRequest(command, draft);
            return recoverOrPublish(command, draft, prepared);
        }
        return requireUnused(command.newFamily(), command.newVersion())
                .then(Mono.defer(() -> {
                    ProfileCustomizationPublication intent = new ProfileCustomizationPublication(
                            command.idempotencyKey(),
                            command.newFamily(),
                            command.newVersion(),
                            Optional.empty());
                    return draftPublications.preparePublication(
                                    draft.draftId(), command.authorId(), command.editedYaml(), intent)
                            .flatMap(prepared -> publishThroughImmutablePath(command, prepared, intent, false));
                }));
    }

    private Mono<ProfileCustomizationPublicationReceipt> recoverOrPublish(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft,
            ProfileCustomizationPublication intent) {
        return resolveIfPresent(intent.family(), intent.version())
                .flatMap(existing -> {
                    if (!existing.sourceYaml().equals(draft.editedYaml())) {
                        return Mono.error(new IllegalStateException(
                                "Prepared customization target belongs to another immutable publication"));
                    }
                    return completeDraft(draft.draftId(), command.authorId(), intent, existing, true);
                })
                .switchIfEmpty(Mono.defer(() ->
                        publishThroughImmutablePath(command, draft, intent, true)));
    }

    private Mono<ProfileCustomizationPublicationReceipt> publishThroughImmutablePath(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft,
            ProfileCustomizationPublication intent,
            boolean retry) {
        var publicationCommand = new PublishProfileVersionCommand(
                command.authorId(), intent.family(), intent.version(), draft.editedYaml());
        return immutablePublication.publish(publicationCommand)
                .flatMap(profile -> completeDraft(
                        draft.draftId(), command.authorId(), intent, profile, retry));
    }

    private Mono<ProfileCustomizationPublicationReceipt> completeDraft(
            String draftId,
            String authorId,
            ProfileCustomizationPublication intent,
            PublishedProfileVersion profile,
            boolean replay) {
        ProfileCustomizationPublication completed = intent.publishedWith(profile.semanticHash());
        return draftPublications.markPublished(draftId, authorId, completed)
                .thenReturn(receipt(draftId, profile, replay));
    }

    private Mono<Void> requireUnused(String family, String version) {
        return resolveIfPresent(family, version)
                .flatMap(existing -> Mono.<Void>error(new IllegalStateException(
                        "Explicit customization publication version is already in use")))
                .then();
    }

    private Mono<PublishedProfileVersion> resolveIfPresent(String family, String version) {
        return profiles.resolve(family, version)
                .onErrorResume(NoSuchElementException.class, missing -> Mono.empty());
    }

    private static ProfileCustomizationDraft requireAuthor(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft) {
        if (!draft.authorId().equals(command.authorId())) {
            throw new SecurityException("Only the draft author may publish this customization");
        }
        return draft;
    }

    private static void requireNewIdentityOrVersion(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft) {
        if (command.newFamily().isBlank() || command.newVersion().isBlank()) {
            throw new IllegalArgumentException("Publication requires an explicit family and version");
        }
        if (command.newFamily().equals(draft.lineageFamily())
                && command.newVersion().equals(draft.lineageVersion())) {
            throw new IllegalArgumentException(
                    "A customization cannot replace its immutable lineage source");
        }
    }

    private static ProfileCustomizationPublication requireSameRequest(
            PublishProfileCustomizationCommand command,
            ProfileCustomizationDraft draft) {
        ProfileCustomizationPublication publication = draft.publication()
                .orElseThrow(() -> new IllegalStateException("Published draft lacks publication identity"));
        if (!publication.idempotencyKey().equals(command.idempotencyKey())
                || !publication.family().equals(command.newFamily())
                || !publication.version().equals(command.newVersion())
                || !draft.editedYaml().equals(command.editedYaml())) {
            throw new IllegalStateException(
                    "Idempotency key or draft publication request does not match durable state");
        }
        return publication;
    }

    private static PublishedProfileVersion requireCompletedProfile(
            ProfileCustomizationDraft draft,
            ProfileCustomizationPublication publication,
            PublishedProfileVersion profile) {
        String expectedHash = publication.semanticHash()
                .orElseThrow(() -> new IllegalStateException("Published draft lacks semantic hash"));
        if (!profile.semanticHash().equals(expectedHash)
                || !profile.sourceYaml().equals(draft.editedYaml())) {
            throw new IllegalStateException("Durable draft publication does not match Governance Git");
        }
        return profile;
    }

    private static ProfileCustomizationPublicationReceipt receipt(
            String draftId,
            PublishedProfileVersion profile,
            boolean replay) {
        return new ProfileCustomizationPublicationReceipt(draftId, profile, replay);
    }
}
