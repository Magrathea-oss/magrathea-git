package works.magrathea.git.namespace.catalog.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Canonical route (path) of a {@link Group}, derived from ancestor slugs.
 * For an installation-root group the canonical path is just the local slug.
 */
public record GroupRoute(List<String> segments) {

    public GroupRoute {
        segments = List.copyOf(segments);
    }

    public static GroupRoute forRootSlug(GroupSlug slug) {
        return new GroupRoute(List.of(slug.value()));
    }

    public static GroupRoute forSubgroupSlug(List<String> ancestorSegments, GroupSlug slug) {
        List<String> segments = new ArrayList<>(ancestorSegments);
        segments.add(slug.value());
        return new GroupRoute(segments);
    }

    public String canonicalPath() {
        return String.join("/", segments);
    }
}
