package works.magrathea.git.namespace.catalog.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Canonical route (path) of a {@link Repository}, derived from the parent
 * {@link GroupRoute} segments plus the {@link RepositoryName}. The route is a
 * derived value: it is never stored independently of the aggregate it identifies.
 */
public record RepositoryRoute(List<String> segments) {

    public RepositoryRoute {
        if (segments == null || segments.isEmpty()) {
            throw new IllegalArgumentException("Repository route requires parent route segments");
        }
        segments = List.copyOf(segments);
    }

    /** Derives the repository route from the parent group route and the repository name. */
    public static RepositoryRoute forRepositoryName(GroupRoute parentRoute, RepositoryName name) {
        if (parentRoute == null || name == null) {
            throw new IllegalArgumentException("Repository route requires a parent route and a repository name");
        }
        List<String> derived = new ArrayList<>(parentRoute.segments());
        derived.add(name.value());
        return new RepositoryRoute(derived);
    }

    public String canonicalPath() {
        return String.join("/", segments);
    }
}
