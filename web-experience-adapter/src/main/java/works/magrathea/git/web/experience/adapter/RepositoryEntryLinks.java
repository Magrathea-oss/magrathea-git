package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.util.UriComponentsBuilder;

/** Web relations to existing repository entries at a literal path and captured commit. */
final class RepositoryEntryLinks {
    private RepositoryEntryLinks() {}

    enum Kind {
        FILE("file"), SYMLINK("symlink"), SUBMODULE("submodule");

        private final String resource;

        Kind(String resource) {
            this.resource = resource;
        }
    }

    static Map<String, Object> version(URI origin, Kind kind, UUID repository, String commit, String path) {
        var relation = pinned(origin, "/api/repositories/%s/" + kind.resource, repository, commit, path);
        return Map.of("path", path, "kind", kind, "_links", Map.of("self", relation));
    }

    static Map<String, Object> pinned(URI origin, String template, UUID repository, String commit, String path) {
        String href = UriComponentsBuilder.fromUri(origin.resolve(String.format(template, repository)))
                .queryParam("commitId", "{commitId}").queryParam("path", "{path}")
                .encode().buildAndExpand(commit, path).toUriString();
        return Map.of("href", href, "templated", false);
    }
}
