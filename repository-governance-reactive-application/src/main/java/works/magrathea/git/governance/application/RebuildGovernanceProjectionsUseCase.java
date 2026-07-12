package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.GovernanceAuthoritySnapshot;
import works.magrathea.git.governance.repository.application.LoadGovernanceAuthorityForProjectionRebuildPort;
import works.magrathea.git.governance.repository.application.ProjectionRebuildReceipt;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReplaceDisposableGovernanceProjectionsPort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

/** Rebuilds disposable governance projections from verified private authority for {@code @REQ-GOV-018}. */
public final class RebuildGovernanceProjectionsUseCase {

    private static final Comparator<PublishedProfileVersion> PROFILE_ORDER = Comparator
            .comparing(PublishedProfileVersion::family)
            .thenComparing(PublishedProfileVersion::version);
    private static final Comparator<RepositoryProfileBinding> BINDING_ORDER = Comparator
            .comparing(RepositoryProfileBinding::repositoryId)
            .thenComparingLong(RepositoryProfileBinding::revision);

    private final LoadGovernanceAuthorityForProjectionRebuildPort authority;
    private final ReplaceDisposableGovernanceProjectionsPort projections;

    public RebuildGovernanceProjectionsUseCase(
            LoadGovernanceAuthorityForProjectionRebuildPort authority,
            ReplaceDisposableGovernanceProjectionsPort projections) {
        this.authority = Objects.requireNonNull(authority, "authority");
        this.projections = Objects.requireNonNull(projections, "projections");
    }

    /** Verifies every record before replacing any non-authoritative projection generation. */
    public Mono<ProjectionRebuildReceipt> rebuild() {
        return authority.loadForProjectionRebuild()
                .map(this::verifyAndOrder)
                .flatMap(projections::replaceWith);
    }

    private GovernanceAuthoritySnapshot verifyAndOrder(GovernanceAuthoritySnapshot loaded) {
        List<PublishedProfileVersion> profiles = new ArrayList<>(loaded.profiles());
        profiles.sort(PROFILE_ORDER);
        Map<String, PublishedProfileVersion> profilesByIdentity = new HashMap<>();
        for (PublishedProfileVersion profile : profiles) {
            requireCompatible(profile);
            String recomputedHash = CompiledPolicyPersistenceFields
                    .decode(profile.normalizedSemanticFields())
                    .snapshot()
                    .semanticHash();
            if (!recomputedHash.equals(profile.semanticHash())) {
                throw new IllegalStateException("Authoritative profile semantic hash mismatch");
            }
            String identity = profile.family() + "\u0000" + profile.version();
            if (profilesByIdentity.put(identity, profile) != null) {
                throw new IllegalStateException("Duplicate authoritative profile identity");
            }
        }

        List<RepositoryProfileBinding> bindings = new ArrayList<>(loaded.bindings());
        bindings.sort(BINDING_ORDER);
        Map<String, Long> previousRevision = new HashMap<>();
        Set<String> revisionIdentities = new HashSet<>();
        for (RepositoryProfileBinding binding : bindings) {
            String revisionIdentity = binding.repositoryId() + "\u0000" + binding.revision();
            if (!revisionIdentities.add(revisionIdentity)) {
                throw new IllegalStateException("Duplicate authoritative binding revision");
            }
            long expected = previousRevision.getOrDefault(binding.repositoryId(), 0L) + 1;
            if (binding.revision() != expected) {
                throw new IllegalStateException("Non-contiguous authoritative binding revisions");
            }
            previousRevision.put(binding.repositoryId(), binding.revision());
            PublishedProfileVersion profile = profilesByIdentity.get(
                    binding.family() + "\u0000" + binding.version());
            if (profile == null || !profile.semanticHash().equals(binding.semanticHash())) {
                throw new IllegalStateException("Authoritative binding does not match its profile");
            }
        }
        return new GovernanceAuthoritySnapshot(profiles, bindings);
    }

    private void requireCompatible(PublishedProfileVersion profile) {
        if (!PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())) {
            throw new IllegalStateException("Unsupported governance authority schema");
        }
        if (!PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException("Unsupported governance compiler version");
        }
    }
}
