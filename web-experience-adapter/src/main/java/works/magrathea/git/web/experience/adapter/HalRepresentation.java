package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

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

    private static final Pattern SAFE_TEMPLATE_VARIABLE =
            Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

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
        return putLink(rel, normalize(uri).toASCIIString(), false);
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
        return putLink(rel, normalize(uri).toASCIIString(), false);
    }

    /**
     * Adds a safe RFC 6570 query-expansion link under a custom URN relation.
     *
     * <p>The base URI is normalized against the configured public origin before the template is
     * created. Callers supply variable names rather than a structured template string; only a
     * conservative RFC 6570 variable-name subset is accepted, duplicates are rejected, and a base
     * URI that already has a query or fragment is not eligible. The resulting HAL link is marked
     * {@code templated: true}.</p>
     *
     * @param name custom relation suffix
     * @param baseUri non-templated URI resolved against the public origin
     * @param queryVariables one or more safe query-expansion variable names
     * @return this builder
     */
    public HalRepresentation urnTemplateLink(
            String name, URI baseUri, String... queryVariables) {
        checkNotBuilt();
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(baseUri, "baseUri");
        Objects.requireNonNull(queryVariables, "queryVariables");
        if (queryVariables.length == 0) {
            throw new IllegalArgumentException("At least one URI-template variable is required");
        }
        URI normalized = normalize(baseUri);
        if (normalized.getRawQuery() != null || normalized.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "A templated HAL link base must not contain a query or fragment");
        }
        Set<String> variables = new LinkedHashSet<>();
        for (String variable : queryVariables) {
            Objects.requireNonNull(variable, "query variable");
            if (!SAFE_TEMPLATE_VARIABLE.matcher(variable).matches()
                    || !variables.add(variable)) {
                throw new IllegalArgumentException(
                        "URI-template variables must be safe and unique");
            }
        }
        String href = normalized.toASCIIString()
                + "{?" + String.join(",", variables) + "}";
        return putLink("urn:magrathea-git:rel:" + name, href, true);
    }

    /** Advertises a single path-segment expansion without asserting access to its instances. */
    public HalRepresentation urnPathTemplateLink(String name, URI baseUri, String variable) {
        checkNotBuilt();
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(baseUri, "baseUri");
        Objects.requireNonNull(variable, "variable");
        URI normalized = normalize(baseUri);
        if (normalized.getRawQuery() != null || normalized.getRawFragment() != null
                || normalized.getRawPath().endsWith("/")
                || !SAFE_TEMPLATE_VARIABLE.matcher(variable).matches()) {
            throw new IllegalArgumentException("Invalid path template base or variable");
        }
        return putLink("urn:magrathea-git:rel:" + name,
                normalized.toASCIIString() + "{/" + variable + "}", true);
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

    private HalRepresentation putLink(String rel, String href, boolean templated) {
        Map<String, Object> linkEntry = new LinkedHashMap<>();
        linkEntry.put("href", href);
        linkEntry.put("templated", templated);
        links.put(rel, linkEntry);
        return this;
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
