package works.magrathea.git.namespace.catalog.application;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

/**
 * Immutable post-allow Repository detail read model.
 *
 * <p>Authoritative projections retain exact kind and state. Legacy-only projections leave both
 * values absent rather than fabricating aggregate facts. Canonical path is display/routing data,
 * never authorization evidence.</p>
 */
public record RepositoryDetailProjection(
        RepositoryId repositoryId,
        GroupId parentGroupId,
        RepositoryName repositoryName,
        String canonicalPath,
        Optional<RepositoryKind> repositoryKind,
        Optional<RepositoryState> repositoryState,
        Optional<Instant> createdAt) {

    public RepositoryDetailProjection(RepositoryId repositoryId, GroupId parentGroupId, RepositoryName repositoryName,
            String canonicalPath, Optional<RepositoryKind> repositoryKind, Optional<RepositoryState> repositoryState) {
        this(repositoryId, parentGroupId, repositoryName, canonicalPath, repositoryKind, repositoryState, Optional.empty());
    }

    public RepositoryDetailProjection {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        Objects.requireNonNull(repositoryName, "repositoryName");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        repositoryKind = Objects.requireNonNull(repositoryKind, "repositoryKind");
        repositoryState = Objects.requireNonNull(repositoryState, "repositoryState");
        Objects.requireNonNull(createdAt, "createdAt");
        if (createdAt.isPresent() && repositoryKind.isEmpty()) {
            throw new IllegalArgumentException("A creation instant requires an authoritative catalog row");
        }
        if (repositoryKind.isPresent() != repositoryState.isPresent()) {
            throw new IllegalArgumentException(
                    "Repository kind and state must both be authoritative or both be absent");
        }
    }
}
