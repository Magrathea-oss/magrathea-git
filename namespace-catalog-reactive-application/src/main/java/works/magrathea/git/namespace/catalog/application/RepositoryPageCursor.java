package works.magrathea.git.namespace.catalog.application;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository.After;

/** Encodes an ordered position scoped to the stable group identity. */
final class RepositoryPageCursor {
    private static final String PREFIX = "v1-";

    private RepositoryPageCursor() {
    }

    static String encode(GroupId group, After position) {
        String payload = group.value() + "\n" + position.name().value() + "\n" + position.repositoryId().value();
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.US_ASCII));
    }

    static After decode(GroupId group, String token) {
        if (token.length() > 235 || !token.matches("v1-[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid repository page cursor");
        }
        byte[] decoded = Base64.getUrlDecoder().decode(token.substring(PREFIX.length()));
        String[] fields = new String(decoded, StandardCharsets.US_ASCII).split("\n", -1);
        if (fields.length != 3 || !group.value().toString().equals(fields[0])) {
            throw new IllegalArgumentException("Invalid repository page cursor");
        }
        var position = new After(new RepositoryName(fields[1]), new RepositoryId(UUID.fromString(fields[2])));
        if (!encode(group, position).equals(token)) {
            throw new IllegalArgumentException("Invalid repository page cursor");
        }
        return position;
    }
}
