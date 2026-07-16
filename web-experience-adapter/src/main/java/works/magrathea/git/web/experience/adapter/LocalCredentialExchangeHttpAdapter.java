package works.magrathea.git.web.experience.adapter;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialCommand;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase;
import works.magrathea.git.identity.access.application.LocalCredentialExchangeResult;
import works.magrathea.git.identity.access.domain.DirectRemoteIpAddress;

/** Thin WebFlux adapter: extract direct peer and JSON, delegate, then map stable HTTP forms. */
public final class LocalCredentialExchangeHttpAdapter {

    public static final String DISCOVERY_PATH = "/api";
    public static final String DISCOVERY_RELATION =
            "urn:magrathea-git:rel:local-credential-exchange";
    public static final MediaType HAL_JSON = MediaType.parseMediaType("application/hal+json");

    public static final String EXCHANGE_PATH = "/_internal/local-credential-exchange";

    private static final String AUTHENTICATION_FAILED_TYPE =
            "urn:magrathea-git:problem:authentication-failed";
    private static final String LOGIN_RATE_LIMITED_TYPE =
            "urn:magrathea-git:problem:login-rate-limited";

    private final ExchangeLocalCredentialUseCase useCase;
    private final URI exchangeUri;

    public LocalCredentialExchangeHttpAdapter(
            ExchangeLocalCredentialUseCase useCase, URI publicOrigin) {
        this.useCase = Objects.requireNonNull(useCase, "useCase");
        this.exchangeUri = originOnly(publicOrigin).resolve(EXCHANGE_PATH);
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(DISCOVERY_PATH, this::discover)
                .POST(
                        EXCHANGE_PATH,
                        RequestPredicates.contentType(MediaType.APPLICATION_JSON),
                        this::exchange)
                .build();
    }

    private Mono<ServerResponse> discover(ServerRequest request) {
        if (request.headers().firstHeader(HttpHeaders.AUTHORIZATION) == null) {
            return discoveryRepresentation();
        }
        return request.principal()
                .flatMap(ignored -> discoveryRepresentation())
                .switchIfEmpty(problem(HttpStatus.UNAUTHORIZED, null));
    }

    private Mono<ServerResponse> discoveryRepresentation() {
        Map<String, Object> relation = new LinkedHashMap<>();
        relation.put("href", exchangeUri.toASCIIString());
        relation.put("templated", false);
        Map<String, Object> links = Map.of(DISCOVERY_RELATION, relation);
        return ServerResponse.ok()
                .contentType(HAL_JSON)
                .bodyValue(Map.of("_links", links));
    }

    private Mono<ServerResponse> exchange(ServerRequest request) {
        DirectRemoteIpAddress directRemoteIpAddress = directRemoteIpAddress(request);
        return request.bodyToMono(CredentialRequest.class)
                .flatMap(payload -> Mono.defer(() -> useCase.exchange(
                                new ExchangeLocalCredentialCommand(
                                        directRemoteIpAddress,
                                        payload.username(),
                                        payload.secret()))
                        .flatMap(this::responseFor)
                        .doFinally(ignored -> payload.close())));
    }

    private Mono<ServerResponse> responseFor(LocalCredentialExchangeResult result) {
        return switch (result) {
            case LocalCredentialExchangeResult.Authenticated authenticated -> authenticated(
                    authenticated.accessToken());
            case LocalCredentialExchangeResult.Rejected ignored -> problem(
                    HttpStatus.UNAUTHORIZED, null);
            case LocalCredentialExchangeResult.RateLimited limited -> problem(
                    HttpStatus.TOO_MANY_REQUESTS, limited.retryAfterSeconds());
        };
    }

    private Mono<ServerResponse> authenticated(String token) {
        Map<String, Object> self = Map.of("href", exchangeUri.toASCIIString(), "templated", false);
        Map<String, Object> representation = new LinkedHashMap<>();
        representation.put("access_token", token);
        representation.put("token_type", "Bearer");
        representation.put("expires_in", 900);
        representation.put("_links", Map.of("self", self));
        return ServerResponse.ok()
                .contentType(HAL_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .bodyValue(representation);
    }

    private Mono<ServerResponse> problem(HttpStatus status, Long retryAfterSeconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(
                "type",
                status == HttpStatus.UNAUTHORIZED
                        ? AUTHENTICATION_FAILED_TYPE
                        : LOGIN_RATE_LIMITED_TYPE);
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        ServerResponse.BodyBuilder response = ServerResponse.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (status == HttpStatus.UNAUTHORIZED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        if (retryAfterSeconds != null) {
            response.header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        }
        return response.bodyValue(body);
    }

    private static DirectRemoteIpAddress directRemoteIpAddress(ServerRequest request) {
        InetSocketAddress remoteAddress = request.exchange().getRequest().getRemoteAddress();
        if (remoteAddress == null) {
            throw new IllegalArgumentException("A direct peer address is required");
        }
        InetAddress address = remoteAddress.getAddress();
        if (address == null) {
            throw new IllegalArgumentException("A resolved direct peer address is required");
        }
        String literal = address.getHostAddress();
        int scope = literal.indexOf('%');
        return new DirectRemoteIpAddress(scope < 0 ? literal : literal.substring(0, scope));
    }

    private static URI originOnly(URI publicOrigin) {
        Objects.requireNonNull(publicOrigin, "publicOrigin");
        if (!publicOrigin.isAbsolute()
                || publicOrigin.getHost() == null
                || publicOrigin.getUserInfo() != null
                || publicOrigin.getQuery() != null
                || publicOrigin.getFragment() != null
                || !(publicOrigin.getPath().isEmpty() || "/".equals(publicOrigin.getPath()))) {
            throw new IllegalArgumentException("An absolute public origin is required");
        }
        return URI.create(publicOrigin.getScheme()
                + "://"
                + publicOrigin.getRawAuthority()
                + "/");
    }

    /** Jackson-bound mutable secret holder; close overwrites the practical application copy. */
    public record CredentialRequest(String username, char[] secret) implements AutoCloseable {
        public CredentialRequest {
            Objects.requireNonNull(username, "username");
            secret = Objects.requireNonNull(secret, "secret");
        }

        @Override
        public void close() {
            Arrays.fill(secret, '\0');
        }
    }
}
