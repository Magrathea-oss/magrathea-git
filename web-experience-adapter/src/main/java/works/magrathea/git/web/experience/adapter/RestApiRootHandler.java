package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * Builds the HAL API discovery representation at {@code /api}.
 *
 * <p>Queries {@link RestApiAuthorizationPort} for the current principal's
 * capabilities and emits only authorized relation links. Adapters follow
 * {@code extract -> delegate -> response}: this handler extracts the
 * principal identity, delegates to the authorization port, then builds
 * the filtered HAL representation.</p>
 *
 * <p>All URIs are normalized to the configured public origin. Repeated
 * invocations with the same authorization state produce identical relation
 * targets.</p>
 */
public final class RestApiRootHandler {

    static final String SELF_REL = "self";
    static final String LOCAL_CREDENTIAL_EXCHANGE_REL =
            "urn:magrathea-git:rel:local-credential-exchange";
    static final String REPOSITORY_NAVIGATION_REL =
            "urn:magrathea-git:rel:repository-navigation";
    static final String INSTALLATION_ADMINISTRATION_REL =
            "urn:magrathea-git:rel:installation-administration";

    static final String CAPABILITY_LIST_REPOSITORIES = "LIST_REPOSITORIES";
    static final String CAPABILITY_ADMINISTER_INSTALLATION = "ADMINISTER_INSTALLATION";
    static final String CAPABILITY_EXCHANGE_CREDENTIALS = "EXCHANGE_CREDENTIALS";

    private final URI publicOrigin;
    private final RestApiAuthorizationPort authorizationPort;
    private final boolean credentialExchangeAvailable;

    public RestApiRootHandler(
            URI publicOrigin,
            RestApiAuthorizationPort authorizationPort) {
        this(publicOrigin, authorizationPort, true);
    }

    public RestApiRootHandler(
            URI publicOrigin,
            RestApiAuthorizationPort authorizationPort,
            boolean credentialExchangeAvailable) {
        this.credentialExchangeAvailable = credentialExchangeAvailable;
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.authorizationPort = Objects.requireNonNull(
                authorizationPort, "authorizationPort");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET("/api", this::handleApiRoot)
                .build();
    }

    private Mono<ServerResponse> handleApiRoot(ServerRequest request) {
        // Support unauthenticated discovery: return basic links without
        // authorization filtering when no principal is present.
        return request.principal()
                .map(Principal::getName)
                .flatMap(principalId -> buildDiscovery(principalId, "/api"))
                .switchIfEmpty(Mono.just(buildRepresentation(Set.of(), "/api")))
                .flatMap(hal -> ServerResponse.ok()
                        .contentType(MediaType.parseMediaType("application/hal+json"))
                        .bodyValue(hal));
    }

    /**
     * Build the HAL API discovery representation for the given principal.
     *
     * @param principalId the authenticated principal identifier
     * @param apiPath     the API discovery path (e.g. {@code "/api"})
     * @return a {@code Mono} emitting the HAL {@code Map<String, Object>}
     *         with only authorized links
     */
    public Mono<Map<String, Object>> buildDiscovery(String principalId, String apiPath) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(apiPath, "apiPath");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId)
                .map(capabilities -> buildRepresentation(capabilities, apiPath));
    }

    /**
     * Build the HAL API discovery representation using a given set of
     * capabilities without resolving from the authorization port.
     * Used by acceptance test steps that simulate authorization.
     *
     * @param capabilities the set of capabilities to filter links
     * @param apiPath      the API discovery path (e.g. {@code "/api"})
     * @return the HAL {@code Map<String, Object>} with links filtered by
     *         the given capabilities
     */
    public Map<String, Object> buildDiscovery(
            Set<String> capabilities, String apiPath) {
        Objects.requireNonNull(capabilities, "capabilities");
        Objects.requireNonNull(apiPath, "apiPath");
        return buildRepresentation(capabilities, apiPath);
    }

    private Map<String, Object> buildRepresentation(
            Set<String> capabilities, String apiPath) {
        URI apiUri = publicOrigin.resolve(apiPath);
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(apiUri);

        // local-credential-exchange is available to any principal who can authenticate
        if (credentialExchangeAvailable && (capabilities.contains(CAPABILITY_EXCHANGE_CREDENTIALS)
                || capabilities.isEmpty())) {
            hal = hal.urnLink("local-credential-exchange",
                    publicOrigin.resolve("/_internal/local-credential-exchange"));
        }

        // repository-navigation for principals who may list repositories
        if (capabilities.contains(CAPABILITY_LIST_REPOSITORIES)) {
            hal = hal.urnLink("repository-navigation",
                    publicOrigin.resolve("/api/repositories"));
        }

        // installation-administration only for administrators
        if (capabilities.contains(CAPABILITY_ADMINISTER_INSTALLATION)) {
            hal = hal.urnLink("installation-administration",
                    publicOrigin.resolve("/api/-/settings"));
        }

        return hal.build();
    }

    /** Capability constant for listing repositories. */
    public static String listRepositoriesCapability() {
        return CAPABILITY_LIST_REPOSITORIES;
    }

    /** Capability constant for administering the installation. */
    public static String administerInstallationCapability() {
        return CAPABILITY_ADMINISTER_INSTALLATION;
    }

    /** Capability constant for exchanging local credentials. */
    public static String exchangeCredentialsCapability() {
        return CAPABILITY_EXCHANGE_CREDENTIALS;
    }
}
