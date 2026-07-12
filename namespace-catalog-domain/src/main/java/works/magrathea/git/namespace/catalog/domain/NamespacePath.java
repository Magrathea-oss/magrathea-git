package works.magrathea.git.namespace.catalog.domain;

import java.util.List;

public record NamespacePath(List<String> segments) {
    public String canonicalPath() {
        return String.join("/", segments);
    }
}
