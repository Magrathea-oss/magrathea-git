package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Builds immutable HAL {@code application/hal+json} representations.
 *
 * <p>Produces a {@code Map<String, Object>} suitable for Spring WebFlux
 * {@code @ResponseBody} or {@code ServerResponse.bodyValue()}. Each
 * representation carries a {@code _links} map with a {@code self} link
 * and zero or more relation links. All URIs are normalized to the
 * configured public origin.</p>
 *
 * <p>Relations are either standard IANA registered relations (e.g.
 * {@code self}) or custom {@code urn:magrathea-git:rel:<kebab-case-name>}
 * relations.</p>
 */
public final class HalRepresentation {

    private final URI publicOrigin;
    private final Map<String, Object> links = new LinkedHashMap<>();
    private URI selfUri;
    private boolean built;

    private HalRepresentation(URI publicOrigin) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
    }

    /** Start building a HAL representation rooted at the given public origin. */
    public static HalRepresentation atOrigin(URI publicOrigin) {
        return new HalRepresentation(publicOrigin);
    }

    /**
     * Sets the {@code self} link to the given URI.
     * <p>The URI is resolved against the public origin and normalized.</p>
     */
    public HalRepresentation self(URI selfUri) {
        checkNotBuilt();
        this.selfUri = normalize(selfUri);
        return this;
    }

    /**
     * Adds a link with the given relation and URI.
     *
     * @param rel  the relation — either a standard IANA registered relation
     *             (e.g. {@code "self"}) or a custom relation starting with
     *             {@code "urn:magrathea-git:rel:"}
     * @param uri  the target URI, resolved against the public origin
     * @return this builder
     */
    public HalRepresentation link(String rel, URI uri) {
        checkNotBuilt();
        Objects.requireNonNull(rel, "rel");
        Objects.requireNonNull(uri, "uri");
        String normalized = normalize(uri).toASCIIString();
        Map<String, Object> linkEntry = new LinkedHashMap<>();
        linkEntry.put("href", normalized);
        linkEntry.put("templated", false);
        links.put(rel, linkEntry);
        return this;
    }

    /**
     * Adds a link with the given URN relation and URI.
     *
     * @param name  the kebab-case name for the {@code urn:magrathea-git:rel:<name>} relation
     * @param uri   the target URI, resolved against the public origin
     * @return this builder
     */
    public HalRepresentation urnLink(String name, URI uri) {
        checkNotBuilt();
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(uri, "uri");
        String rel = "urn:magrathea-git:rel:" + name;
        String normalized = normalize(uri).toASCIIString();
        Map<String, Object> linkEntry = new LinkedHashMap<>();
        linkEntry.put("href", normalized);
        linkEntry.put("templated", false);
        links.put(rel, linkEntry);
        return this;
    }

    /** Builds the immutable HAL representation. */
    public Map<String, Object> build() {
        built = true;
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> linksCopy = new LinkedHashMap<>(links);
        if (selfUri != null) {
            Map<String, Object> selfEntry = new LinkedHashMap<>();
            selfEntry.put("href", selfUri.toASCIIString());
            selfEntry.put("templated", false);
            linksCopy.put("self", selfEntry);
        }
        result.put("_links", Map.copyOf(linksCopy));
        return Map.copyOf(result);
    }

    private URI normalize(URI uri) {
        URI resolved = publicOrigin.resolve(uri);
        if (!resolved.isAbsolute()) {
            throw new IllegalArgumentException(
                    "URI '" + uri + "' cannot be resolved against public origin "
                            + publicOrigin);
        }
        return resolved;
    }

    private void checkNotBuilt() {
        if (built) {
            throw new IllegalStateException("HalRepresentation has already been built");
        }
    }
}
