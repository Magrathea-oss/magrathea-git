package works.magrathea.git.acceptance;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.JSONObjectUtils;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.WebSessionServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.RouterFunction;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ResolveExternalBearerPrincipalUseCase;
import works.magrathea.git.identity.access.infrastructure.TrustedOidcIssuerClient;

/** Production-surface acceptance harness for the isolated REQ-AUTH-004 RED. */
final class OidcBearerAdmissionAcceptanceHarness implements AutoCloseable {

    private static final String ISSUER = "https://id.example.test";
    private static final String ISSUER_HOST = "id.example.test";
    private static final String AUDIENCE = "magrathea-api";
    private static final String ACTIVE_SUBJECT = "Ålice-42";
    private static final String INACTIVE_SUBJECT = "Dormant-7";
    private static final UUID ACTIVE_PRINCIPAL =
            UUID.fromString("d3a4414b-62bc-4682-81c0-760020315215");
    private static final String RS256_KID = "issuer-rs256-current";
    private static final String ES256_KID = "issuer-es256-current";
    private static final String WEAK_RS256_KID = "issuer-rs256-weak";
    private static final String UNKNOWN_KID = "attacker-unknown";
    private static final char[] STORE_PASSWORD = "req-auth-004-store".toCharArray();
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final String ABSENT_CAPABILITY =
            "REQ-AUTH-004 production OIDC bearer-admission capability is absent: no production"
                    + " issuer client acquired trusted metadata/JWKS and bearer GET /api remained"
                    + " anonymous instead of validating an exact durable external binding";
    private static final Object EXCHANGE_BOUNDARY_MONITOR = new Object();
    private static final Object CACHE_BOUNDARY_MONITOR = new Object();
    private static final AtomicBoolean ORDERING_PROBE_COMPLETE = new AtomicBoolean();
    private static volatile boolean exchangeBoundaryEvidenceEstablished;
    private static volatile boolean cacheBoundaryEvidenceEstablished;

    private final HttpClient apiClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private final AtomicInteger metadataRequests = new AtomicInteger();
    private final AtomicInteger jwksRequests = new AtomicInteger();
    private final AtomicInteger failedRefreshMetadataRequests = new AtomicInteger();
    private final AtomicInteger failedRefreshJwksRequests = new AtomicInteger();
    private final AtomicInteger jkuTrapRequests = new AtomicInteger();
    private final AtomicInteger x5uTrapRequests = new AtomicInteger();
    private final AtomicInteger oversizedMetadataRequests = new AtomicInteger();
    private final AtomicInteger oversizedJwksMetadataRequests = new AtomicInteger();
    private final AtomicInteger oversizedJwksRequests = new AtomicInteger();
    private final AtomicInteger cacheMetadataRequests = new AtomicInteger();
    private final AtomicInteger cacheJwksRequests = new AtomicInteger();
    private final AtomicInteger cacheJwksStatus = new AtomicInteger(200);
    private final AtomicReference<String> cacheJwksBody = new AtomicReference<>();

    private Path fixtureDirectory;
    private Path bindingDatabase;
    private Path trustStorePath;
    private String configuredIssuer;
    private String configuredAudience;
    private KeyPair rsaSigningKey;
    private KeyPair esSigningKey;
    private KeyPair weakRsaSigningKey;
    private KeyPair foreignRsaSigningKey;
    private HttpsServer issuerServer;
    private HttpServer trapServer;
    private ExecutorService issuerExecutor;
    private ExecutorService trapExecutor;
    private SSLContext fixtureClientSslContext;
    private URI metadataUri;
    private URI jwksUri;
    private URI failedRefreshMetadataUri;
    private URI oversizedMetadataUri;
    private URI oversizedJwksMetadataUri;
    private URI cacheMetadataUri;
    private URI cacheJwksUri;
    private URI jkuTrapUri;
    private URI x5uTrapUri;
    private URLClassLoader bootstrapLoader;
    private ConfigurableApplicationContext context;
    private int applicationPort;
    private ApiExchange anonymousExchange;
    private ApiExchange postBearerAnonymousExchange;
    private MutableClock admissionClock;
    private List<TokenFixture> presentedTokens = List.of();
    private List<ApiExchange> responses = List.of();
    private String caseGroup;
    private String bindingsBeforeRequests;
    private boolean exchangeBoundsConfigured;
    private boolean cacheBoundsConfigured;
    private boolean productionAcquisitionRequired;
    private boolean reviewAccess;

    void configureOidc(String mode, String issuer, String audience) throws IOException {
        configureOidc(mode, issuer, audience, "req-auth-004-");
    }

    void configureOidc(String mode, String issuer, String audience, String directoryPrefix) throws IOException {
        assertEquals("OIDC", mode, "The exact external authentication mode changed");
        assertEquals(ISSUER, issuer, "The trusted issuer changed");
        assertEquals(AUDIENCE, audience, "The API audience changed");
        configuredIssuer = issuer;
        configuredAudience = audience;
        fixtureDirectory = Files.createTempDirectory(directoryPrefix);
        Files.setPosixFilePermissions(fixtureDirectory, OWNER_DIRECTORY_PERMISSIONS);
        bindingDatabase = fixtureDirectory.resolve("oidc-bindings.sqlite");
    }

    void configureTokenProfile(String algorithms, int lifetimeMinutes, int skewSeconds) {
        assertEquals("RS256,ES256", algorithms, "The asymmetric algorithm allowlist changed");
        assertEquals(60, lifetimeMinutes, "The maximum external token lifetime changed");
        assertEquals(30, skewSeconds, "The external token clock skew changed");
    }

    void startTrustedHttpsIssuer(String issuerMember, String metadataIssuer) throws Exception {
        assertEquals("issuer", issuerMember, "The metadata issuer member changed");
        assertEquals(configuredIssuer, metadataIssuer, "The metadata issuer is not exact");
        requireFixtureDirectory();
        generateSigningKeys();
        SSLContext serverContext = createTlsStoresAndServerContext();
        startTrapServer();

        issuerExecutor = Executors.newVirtualThreadPerTaskExecutor();
        issuerServer = HttpsServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        issuerServer.setHttpsConfigurator(new HttpsConfigurator(serverContext));
        issuerServer.setExecutor(issuerExecutor);
        int port = issuerServer.getAddress().getPort();
        metadataUri = URI.create("https://" + ISSUER_HOST + ":" + port
                + "/.well-known/openid-configuration");
        jwksUri = URI.create("https://" + ISSUER_HOST + ":" + port + "/jwks");
        failedRefreshMetadataUri = URI.create(
                "https://" + ISSUER_HOST + ":" + port + "/failed-refresh-metadata");
        URI failedRefreshJwksUri = URI.create(
                "https://" + ISSUER_HOST + ":" + port + "/failed-refresh-jwks");
        oversizedMetadataUri = issuerUri(port, "/oversized-metadata");
        oversizedJwksMetadataUri = issuerUri(port, "/oversized-jwks-metadata");
        URI oversizedJwksUri = issuerUri(port, "/oversized-jwks");
        cacheMetadataUri = issuerUri(port, "/cache-metadata");
        cacheJwksUri = issuerUri(port, "/cache-jwks");
        cacheJwksBody.set(currentJwksJson());
        issuerServer.createContext("/.well-known/openid-configuration", exchange -> respondJson(
                exchange,
                metadataRequests,
                "{\"issuer\":\"" + ISSUER + "\",\"jwks_uri\":\"" + jwksUri + "\"}"));
        issuerServer.createContext("/jwks", exchange -> respondJson(
                exchange, jwksRequests, currentJwksJson()));
        issuerServer.createContext("/failed-refresh-metadata", exchange -> respondJson(
                exchange,
                failedRefreshMetadataRequests,
                "{\"issuer\":\"" + ISSUER + "\",\"jwks_uri\":\""
                        + failedRefreshJwksUri + "\"}"));
        issuerServer.createContext("/failed-refresh-jwks", exchange -> respondStatus(
                exchange, failedRefreshJwksRequests, 503));
        issuerServer.createContext("/oversized-metadata", exchange -> respondOversized(
                exchange, oversizedMetadataRequests));
        issuerServer.createContext("/oversized-jwks-metadata", exchange -> respondJson(
                exchange,
                oversizedJwksMetadataRequests,
                "{\"issuer\":\"" + ISSUER + "\",\"jwks_uri\":\""
                        + oversizedJwksUri + "\"}"));
        issuerServer.createContext("/oversized-jwks", exchange -> respondOversized(
                exchange, oversizedJwksRequests));
        issuerServer.createContext("/cache-metadata", exchange -> respondJson(
                exchange,
                cacheMetadataRequests,
                "{\"issuer\":\"" + ISSUER + "\",\"jwks_uri\":\""
                        + cacheJwksUri + "\"}"));
        issuerServer.createContext("/cache-jwks", exchange -> {
            if (cacheJwksStatus.get() == 200) {
                respondJson(exchange, cacheJwksRequests, cacheJwksBody.get());
            } else {
                respondStatus(exchange, cacheJwksRequests, cacheJwksStatus.get());
            }
        });
        issuerServer.start();
    }

    void requireBoundedIssuerExchanges(
            int connectSeconds, int responseSeconds, int bodyKibibytes) {
        assertEquals(2, connectSeconds, "The issuer connect timeout changed");
        assertEquals(3, responseSeconds, "The issuer response timeout changed");
        assertEquals(256, bodyKibibytes, "The issuer decoded-body limit changed");
        synchronized (EXCHANGE_BOUNDARY_MONITOR) {
            if (!exchangeBoundaryEvidenceEstablished) {
                assertProductionConnectTimeout();
                assertProductionResponseTimeout();
                assertProductionOversizedBodiesRejected();
                exchangeBoundaryEvidenceEstablished = true;
            }
        }
        assertTrue(exchangeBoundaryEvidenceEstablished,
                "The production issuer exchange boundaries were not executed");
        exchangeBoundsConfigured = true;
    }

    void requireBoundedIssuerCaches(
            int expiryMinutes, String keyIdMember, int refreshWindowSeconds) {
        assertEquals(15, expiryMinutes, "The maximum issuer-cache lifetime changed");
        assertEquals("kid", keyIdMember, "The unknown-key identifier changed");
        assertEquals(10, refreshWindowSeconds, "The per-issuer refresh window changed");
        assertFailedUnknownKidRefreshIsThrottled(refreshWindowSeconds);
        assertNonLiteralNetworkAddressesAreRejected(refreshWindowSeconds);
        synchronized (CACHE_BOUNDARY_MONITOR) {
            if (!cacheBoundaryEvidenceEstablished) {
                assertProductionCacheExpiryAndRefreshCoalescing();
                cacheBoundaryEvidenceEstablished = true;
            }
        }
        assertTrue(cacheBoundaryEvidenceEstablished,
                "The production issuer cache boundaries were not executed");
        cacheBoundsConfigured = true;
    }

    void requireProductionHttpsAcquisition() throws Exception {
        assertTrue(exchangeBoundsConfigured, "Issuer exchange bounds were not established");
        assertTrue(cacheBoundsConfigured, "Issuer cache bounds were not established");
        String metadata = trustedHttpsGet(metadataUri);
        String jwks = trustedHttpsGet(jwksUri);
        assertEquals(ISSUER, JSONObjectUtils.parse(metadata).get("issuer"),
                "The real HTTPS metadata issuer changed");
        assertEquals(jwksUri.toString(), JSONObjectUtils.parse(metadata).get("jwks_uri"),
                "The real HTTPS metadata did not identify the fixture JWKS");
        assertTrue(jwks.contains(RS256_KID) && jwks.contains(ES256_KID),
                "The real HTTPS JWKS omitted a configured current key");
        assertEquals(1, metadataRequests.get(), "Metadata fixture verification was not one exchange");
        assertEquals(1, jwksRequests.get(), "JWKS fixture verification was not one exchange");
        metadataRequests.set(0);
        jwksRequests.set(0);
        productionAcquisitionRequired = true;
    }

    void installDurableBinding(
            String issuer, String subject, String principalId, boolean active) throws Exception {
        assertEquals(configuredIssuer, issuer, "A durable binding used another issuer");
        if (active) {
            assertEquals(ACTIVE_SUBJECT, subject, "The exact active Unicode subject changed");
            assertEquals(ACTIVE_PRINCIPAL, UUID.fromString(principalId),
                    "The immutable mapped principal changed");
        } else {
            assertEquals(INACTIVE_SUBJECT, subject, "The inactive subject changed");
            assertTrue(principalId == null, "An inactive fixture unexpectedly supplied a principal");
        }
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + bindingDatabase)) {
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS oidc_principal_binding (
                            issuer TEXT NOT NULL,
                            subject TEXT NOT NULL,
                            principal_id TEXT,
                            active INTEGER NOT NULL CHECK (active IN (0, 1)),
                            PRIMARY KEY (issuer, subject),
                            CHECK (active = 0 OR principal_id IS NOT NULL)
                        )
                        """);
            }
            try (var statement = connection.prepareStatement("""
                    INSERT INTO oidc_principal_binding(issuer, subject, principal_id, active)
                    VALUES (?, ?, ?, ?)
                    """)) {
                statement.setString(1, issuer);
                statement.setString(2, subject);
                statement.setString(3, principalId);
                statement.setInt(4, active ? 1 : 0);
                assertEquals(1, statement.executeUpdate(), "The durable OIDC binding was not inserted");
            }
        }
        Files.setPosixFilePermissions(bindingDatabase, OWNER_FILE_PERMISSIONS);
    }

    void sendTokenVariations(String selectedCaseGroup, String tokenVariation, String path) {
        assertEquals("/api", path, "The production API path changed");
        assertTrue(productionAcquisitionRequired,
                "The production-client acquisition requirement was not established");
        assertTrue(tokenVariation != null && !tokenVariation.isBlank(),
                "The outline supplied no token variation");
        caseGroup = selectedCaseGroup;
        admissionClock = new MutableClock(
                Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneOffset.UTC);
        presentedTokens = tokenFixtures(selectedCaseGroup);
        bindingsBeforeRequests = bindingSnapshot();
        startProductionRuntime();
        anonymousExchange = apiGet(path, null);
        List<ApiExchange> exchanges = new ArrayList<>();
        for (TokenFixture fixture : presentedTokens) {
            assertCompactTokenFixture(fixture);
            exchanges.add(apiGet(path, fixture.compactToken()));
        }
        responses = List.copyOf(exchanges);
        postBearerAnonymousExchange = apiGet(path, null);
    }

    void assertAcceptedProfiles(String principalId) {
        requireProductionOidcAdmission();
        assertEquals(ACTIVE_PRINCIPAL, UUID.fromString(principalId),
                "The expected admitted principal changed");
        assertEquals(5, responses.size(),
                "The four RFC 9068 profiles and within-skew expiry were not all exercised");
        responses.forEach(response -> {
            assertEquals(200, response.status(),
                    "An eligible active exact binding was not admitted");
            assertTrue(response.body().contains(principalId),
                    "The live OIDC API did not receive the request-scoped immutable principal");
            assertNoLocalCredentialSurface(response);
        });
        assertMappedAuthenticationIsServerOwned();
    }

    void assertExactBindingFailures(int status) {
        requireProductionOidcAdmission();
        assertEquals(403, status, "The generic no-admission status changed");
        assertEquals(4, responses.size(), "The four exact-binding controls were not all exercised");
        assertUniformStatus(status, responses, "A valid unbound or inactive token was not forbidden");
        responses.forEach(response -> {
            assertEquals(null, response.header(HttpHeaders.WWW_AUTHENTICATE),
                    "A valid unbound token incorrectly received an authentication challenge");
            assertNoLocalCredentialSurface(response);
        });
        assertNoAdmissionAuthenticationsAreOpaque();
        assertEquals(bindingsBeforeRequests, bindingSnapshot(),
                "A failed exact binding changed durable identity state");
    }

    void assertInvalidTokensFailBeforeBindingResolution(int status) {
        requireProductionOidcAdmission();
        assertEquals(401, status, "The generic invalid-token status changed");
        assertUniformStatus(status, responses, "An invalid token did not fail before admission");
        assertEquals(bindingsBeforeRequests, bindingSnapshot(),
                "Invalid-token handling changed durable binding state");
    }

    void assertUnknownKeyRefreshIsBounded(int status) {
        requireProductionOidcAdmission();
        assertEquals(401, status, "The unknown-key status changed");
        assertUniformStatus(status, responses, "An unknown signing key did not fail closed");
        assertEquals(2, jwksRequests.get(),
                "Unknown kid did not perform one initial configured JWKS acquisition and one refresh");
        assertEquals(0, jkuTrapRequests.get(), "The token-provided jku trap was contacted");
        assertEquals(0, x5uTrapRequests.get(), "The token-provided x5u trap was contacted");
    }

    void assertRfc9068Types(String typeMember, String shortType, String mediaType) {
        assertEquals("typ", typeMember, "The JOSE type member changed");
        assertEquals("at+jwt", shortType, "The RFC 9068 short type changed");
        assertEquals("application/at+jwt", mediaType, "The RFC 9068 media type changed");
        for (TokenFixture fixture : presentedTokens) {
            if (fixture.category() != TokenCategory.INVALID || fixture.signed()) {
                assertTrue(fixture.type() != null, "A signed fixture omitted typ unexpectedly");
            }
        }
    }

    void assertRequiredClaims(
            String issuer,
            String subject,
            String audience,
            String expiry,
            String clientId,
            String issuedAt,
            String tokenId,
            String nonemptyClientId,
            String nonemptyTokenId) {
        assertEquals(
                List.of("iss", "sub", "aud", "exp", "client_id", "iat", "jti"),
                List.of(issuer, subject, audience, expiry, clientId, issuedAt, tokenId),
                "The RFC 9068 required claim list changed");
        assertEquals("client_id", nonemptyClientId, "The nonempty client claim changed");
        assertEquals("jti", nonemptyTokenId, "The nonempty token identifier changed");
    }

    void assertTrustedProfile(
            String issuedAt,
            int futureSkewSeconds,
            String expiry,
            String lifetimeStart,
            int lifetimeMinutes) {
        assertEquals("iat", issuedAt, "The issued-at claim changed");
        assertEquals(30, futureSkewSeconds, "The future clock skew changed");
        assertEquals("exp", expiry, "The expiration claim changed");
        assertEquals("iat", lifetimeStart, "The token-lifetime start changed");
        assertEquals(60, lifetimeMinutes, "The maximum token lifetime changed");
        assertTrue(metadataRequests.get() <= 1, "Metadata acquisition was not bounded per scenario");
        assertTrue(jwksRequests.get() <= 2, "JWKS acquisition or refresh was not bounded per scenario");
    }

    void assertExpirySkew(int skewSeconds, String expiry) {
        assertEquals(30, skewSeconds, "The expiration skew changed");
        assertEquals("exp", expiry, "The expiration claim changed");
    }

    void assertBindingResolutionOrder(String issuer, String subject) {
        assertEquals("iss", issuer, "The binding issuer claim changed");
        assertEquals("sub", subject, "The binding subject claim changed");
        assertEquals(bindingsBeforeRequests, bindingSnapshot(),
                "Bearer processing changed the current durable bindings");
        assertProductionAuthenticationManagerOrdering();
    }

    void assertOidcIsolation(String mode) {
        assertEquals("OIDC", mode, "The isolated authentication mode changed");
        requireProductionOidcAdmission();
        assertEquals(0, context.getBeanNamesForType(
                        works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter.class)
                .length, "OIDC mode assembled the LOCAL credential adapter");
        for (String forbiddenBean : List.of(
                "localCredentialExchangeHttpAdapter",
                "localCredentialExchangeRoutes",
                "localBearerAuthenticationManager")) {
            assertTrue(!context.containsBean(forbiddenBean),
                    "OIDC mode assembled forbidden LOCAL bean " + forbiddenBean);
        }
        Map<String, RouterFunction> routes = context.getBeansOfType(RouterFunction.class);
        assertTrue(routes.containsKey("oidcApiRoutes"),
                "OIDC mode did not assemble its authenticated API route");
        assertTrue(!routes.containsKey("localCredentialExchangeRoutes"),
                "OIDC mode assembled the LOCAL credential route");
        assertEquals(0, context.getBeanNamesForType(
                        WebSessionServerSecurityContextRepository.class)
                .length, "OIDC mode assembled session-backed security persistence");
        List<String> securityFilters = context.getBeansOfType(SecurityWebFilterChain.class)
                .values().stream()
                .flatMap(chain -> Objects.requireNonNull(chain.getWebFilters()
                                .map(filter -> filter.getClass().getName())
                                .collectList()
                                .block(Duration.ofSeconds(2)))
                        .stream())
                .toList();
        assertTrue(securityFilters.stream().noneMatch(name ->
                        name.contains("oauth2.client") || name.contains("OAuth2Login")),
                "OIDC resource-server mode assembled OAuth client/login filters: "
                        + securityFilters);
        assertTrue(context.getBeanFactory().getBeanDefinitionNames().length > 0,
                "The production OIDC context exposed no bean inventory");
        for (String beanName : context.getBeanDefinitionNames()) {
            String lower = beanName.toLowerCase(java.util.Locale.ROOT);
            assertTrue(!lower.contains("clientregistrationrepository")
                            && !lower.contains("authorizedclientrepository")
                            && !lower.contains("oauth2login"),
                    "OIDC resource-server mode assembled OAuth client/login bean " + beanName);
        }
        assertTrue(sameResponse(anonymousExchange, postBearerAnonymousExchange),
                "Bearer processing persisted a security context into a later request");
        assertNoLocalCredentialSurface(postBearerAnonymousExchange);
        if ("accepted profiles".equals(caseGroup)) {
            assertMappedAuthenticationIsServerOwned();
        }
        if ("exact binding".equals(caseGroup)) {
            assertNoAdmissionAuthenticationsAreOpaque();
        }
    }

    void assertExactUnicodeBindingLookup() {
        if ("exact binding".equals(caseGroup)) {
            assertUniformStatus(403, responses,
                    "Case folding or Unicode normalization resolved an alternate subject");
        }
    }

    void assertNoIdentityInference(String subject) {
        assertEquals("sub", subject, "The non-inference subject claim changed");
        assertEquals(bindingsBeforeRequests, bindingSnapshot(),
                "Bearer claims provisioned or linked durable state");
    }

    void assertGenericFailures(int unauthorized, String challengeHeader, int forbidden) {
        assertEquals(401, unauthorized, "The generic token-failure status changed");
        assertEquals(HttpHeaders.WWW_AUTHENTICATE, challengeHeader,
                "The bearer challenge header changed");
        assertEquals(403, forbidden, "The generic no-admission status changed");
        List<ApiExchange> invalid = responsesFor(TokenCategory.INVALID, TokenCategory.UNKNOWN_KEY);
        if (!invalid.isEmpty()) {
            String firstBody = invalid.getFirst().body();
            invalid.forEach(response -> {
                assertEquals(unauthorized, response.status(), "An invalid token did not return 401");
                assertStartsWith("Bearer", response.header(challengeHeader),
                        "An invalid token lacked a Bearer challenge");
                assertEquals(firstBody, response.body(), "Invalid token responses leaked distinctions");
            });
        }
        List<ApiExchange> unbound = responsesFor(TokenCategory.VALID_UNBOUND);
        if (!unbound.isEmpty()) {
            String firstBody = unbound.getFirst().body();
            unbound.forEach(response -> {
                assertEquals(forbidden, response.status(), "A valid unbound token did not return 403");
                assertEquals(firstBody, response.body(), "Unbound responses leaked binding distinctions");
            });
        }
    }

    void assertUnknownKeyIgnoresTokenUrls(
            String keyId, String keySetUrl, String certificateUrl) {
        assertEquals("kid", keyId, "The unknown-key member changed");
        assertEquals("jku", keySetUrl, "The attacker JWKS header changed");
        assertEquals("x5u", certificateUrl, "The attacker certificate header changed");
        assertEquals(0, jkuTrapRequests.get(), "A jku trap endpoint was contacted");
        assertEquals(0, x5uTrapRequests.get(), "An x5u trap endpoint was contacted");
    }

    @Override
    public void close() throws Exception {
        Exception failure = null;
        try {
            if (context != null) {
                context.close();
            }
        } catch (Exception closeFailure) {
            failure = closeFailure;
        }
        try {
            if (bootstrapLoader != null) {
                bootstrapLoader.close();
            }
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        if (issuerServer != null) {
            issuerServer.stop(0);
        }
        if (trapServer != null) {
            trapServer.stop(0);
        }
        if (issuerExecutor != null) {
            issuerExecutor.close();
        }
        if (trapExecutor != null) {
            trapExecutor.close();
        }
        try {
            deleteRecursively(fixtureDirectory);
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private void requireProductionOidcAdmission() {
        assertTrue(context != null, "The production WebFlux runtime was not started");
        boolean issuerClientUnused = metadataRequests.get() == 0 && jwksRequests.get() == 0;
        boolean bearerRequestsStayedAnonymous = !responses.isEmpty()
                && responses.stream().allMatch(response -> sameResponse(anonymousExchange, response));
        boolean noReactiveDecoder = context.getBeanNamesForType(
                        org.springframework.security.oauth2.jwt.ReactiveJwtDecoder.class)
                .length == 0;
        if (issuerClientUnused && bearerRequestsStayedAnonymous && noReactiveDecoder) {
            throw new UnsupportedOperationException(ABSENT_CAPABILITY);
        }
        assertTrue(!issuerClientUnused,
                "Production bearer admission bypassed the trusted HTTPS issuer client");
        assertTrue(!noReactiveDecoder, "Production OIDC admission assembled no reactive decoder");
        assertEquals(0, context.getBeanNamesForType(
                        works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter.class)
                .length, "OIDC mode assembled the LOCAL credential-exchange adapter");
        assertEquals(401, anonymousExchange.status(),
                "OIDC /api unexpectedly retained LOCAL anonymous discovery");
        assertNoLocalCredentialSurface(anonymousExchange);
        if (postBearerAnonymousExchange != null) {
            assertEquals(401, postBearerAnonymousExchange.status(),
                    "OIDC bearer processing persisted authentication into a later request");
            assertNoLocalCredentialSurface(postBearerAnonymousExchange);
        }
        responses.forEach(OidcBearerAdmissionAcceptanceHarness::assertNoLocalCredentialSurface);
    }

    private void assertProductionConnectTimeout() {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        List<Socket> fillers = new ArrayList<>();
        try (ServerSocket saturatedListener = new ServerSocket()) {
            saturatedListener.bind(new InetSocketAddress(loopback, 0), 1);
            boolean saturated = false;
            for (int attempt = 0; attempt < 32 && !saturated; attempt++) {
                Socket filler = new Socket();
                try {
                    filler.connect(saturatedListener.getLocalSocketAddress(), 150);
                    fillers.add(filler);
                } catch (SocketTimeoutException expected) {
                    filler.close();
                    saturated = true;
                }
            }
            assertTrue(saturated,
                    "A bounded loopback listener could not be deterministically saturated");
            URI endpoint = issuerUri(saturatedListener.getLocalPort(), "/connect-timeout");
            try (TrustedOidcIssuerClient client = productionIssuerClient(
                    endpoint, loopback.getHostAddress(), Clock.systemUTC())) {
                long started = System.nanoTime();
                Throwable failure = captureFailure(
                        () -> client.currentJwks().block(Duration.ofSeconds(5)),
                        "The saturated-listener connection did not time out");
                Duration elapsed = Duration.ofNanos(System.nanoTime() - started);
                assertCause(failure, SocketTimeoutException.class,
                        "The production connect boundary did not raise a socket timeout");
                assertElapsed(elapsed, Duration.ofMillis(1500), Duration.ofMillis(3500),
                        "The configured 2-second connect timeout was not enforced");
            }
        } catch (IOException failure) {
            throw new IllegalStateException("The saturated-listener timeout fixture failed", failure);
        } finally {
            fillers.forEach(socket -> closeQuietly(socket));
        }
    }

    private void assertProductionResponseTimeout() {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        CountDownLatch accepted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ServerSocket listener = new ServerSocket();
                ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            listener.bind(new InetSocketAddress(loopback, 0));
            executor.submit(() -> {
                try (Socket ignored = listener.accept()) {
                    accepted.countDown();
                    release.await();
                } catch (IOException failure) {
                    if (release.getCount() != 0) {
                        throw new IllegalStateException(failure);
                    }
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                }
            });
            URI endpoint = issuerUri(listener.getLocalPort(), "/response-timeout");
            try (TrustedOidcIssuerClient client = productionIssuerClient(
                    endpoint, loopback.getHostAddress(), Clock.systemUTC())) {
                long started = System.nanoTime();
                Throwable failure = captureFailure(
                        () -> client.currentJwks().block(Duration.ofSeconds(6)),
                        "The accepted non-completing TLS endpoint did not time out");
                Duration elapsed = Duration.ofNanos(System.nanoTime() - started);
                assertTrue(accepted.await(1, TimeUnit.SECONDS),
                        "The non-completing endpoint did not accept the production connection");
                assertCause(failure, SocketTimeoutException.class,
                        "The production response/handshake boundary did not time out");
                assertElapsed(elapsed, Duration.ofMillis(2500), Duration.ofMillis(4500),
                        "The configured 3-second response/handshake timeout was not enforced");
            } finally {
                release.countDown();
            }
        } catch (IOException failure) {
            throw new IllegalStateException("The response-timeout fixture failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The response-timeout fixture was interrupted", failure);
        }
    }

    private void assertProductionOversizedBodiesRejected() {
        for (URI endpoint : List.of(oversizedMetadataUri, oversizedJwksMetadataUri)) {
            try (TrustedOidcIssuerClient client = productionIssuerClient(
                    endpoint,
                    issuerServer.getAddress().getAddress().getHostAddress(),
                    Clock.systemUTC())) {
                long started = System.nanoTime();
                Throwable failure = captureFailure(
                        () -> client.currentJwks().block(Duration.ofSeconds(4)),
                        "An oversized HTTPS issuer body was accepted");
                Duration elapsed = Duration.ofNanos(System.nanoTime() - started);
                assertMessageContains(failure, "body exceeded its bound",
                        "The oversized issuer response did not fail at the production body bound");
                assertElapsed(elapsed, Duration.ZERO, Duration.ofSeconds(2),
                        "An oversized Content-Length was not rejected before body buffering");
            }
        }
        assertEquals(1, oversizedMetadataRequests.get(),
                "Oversized metadata was not exercised exactly once");
        assertEquals(1, oversizedJwksMetadataRequests.get(),
                "The oversized-JWKS metadata was not acquired exactly once");
        assertEquals(1, oversizedJwksRequests.get(),
                "Oversized JWKS was not exercised exactly once");
    }

    private void assertProductionCacheExpiryAndRefreshCoalescing() {
        Instant origin = Instant.parse("2026-01-01T00:00:00Z");
        cacheJwksStatus.set(200);
        cacheJwksBody.set(currentJwksJson());
        cacheMetadataRequests.set(0);
        cacheJwksRequests.set(0);
        MutableClock exactClock = new MutableClock(origin, ZoneOffset.UTC);
        try (TrustedOidcIssuerClient client = productionIssuerClient(
                cacheMetadataUri,
                issuerServer.getAddress().getAddress().getHostAddress(),
                exactClock)) {
            JWKSet primed = client.currentJwks().block(Duration.ofSeconds(5));
            assertNotNull(primed.getKeyByKeyId(RS256_KID),
                    "The production cache was not primed from real HTTPS JWKS");
            exactClock.advance(Duration.ofMinutes(15));
            cacheJwksBody.set(replacementJwksJson());
            JWKSet refreshed = client.currentJwks().block(Duration.ofSeconds(5));
            assertEquals(null, refreshed.getKeyByKeyId(RS256_KID),
                    "A stale JWKS entry survived exact 15-minute expiry");
            assertNotNull(refreshed.getKeyByKeyId("cache-replacement"),
                    "Exact-expiry re-fetch did not return changed issuer data");
            assertEquals(2, cacheMetadataRequests.get(),
                    "Exact metadata expiry did not require a real HTTPS re-fetch");
            assertEquals(2, cacheJwksRequests.get(),
                    "Exact JWKS expiry did not require a real HTTPS re-fetch");
        }

        cacheJwksStatus.set(200);
        cacheJwksBody.set(currentJwksJson());
        cacheMetadataRequests.set(0);
        cacheJwksRequests.set(0);
        MutableClock overClock = new MutableClock(origin, ZoneOffset.UTC);
        try (TrustedOidcIssuerClient client = productionIssuerClient(
                cacheMetadataUri,
                issuerServer.getAddress().getAddress().getHostAddress(),
                overClock)) {
            assertNotNull(client.currentJwks().block(Duration.ofSeconds(5)),
                    "The fail-closed cache probe could not be primed");
            overClock.advance(Duration.ofMinutes(15).plusSeconds(1));
            cacheJwksStatus.set(503);
            captureFailure(
                    () -> client.currentJwks().block(Duration.ofSeconds(5)),
                    "An over-expiry cache returned stale JWKS while the issuer was unavailable");
            assertEquals(2, cacheMetadataRequests.get(),
                    "Over-expiry metadata did not perform a real HTTPS re-fetch");
            assertEquals(2, cacheJwksRequests.get(),
                    "Over-expiry JWKS did not perform a real HTTPS re-fetch");
        }

        cacheJwksStatus.set(200);
        cacheJwksBody.set(currentJwksJson());
        cacheMetadataRequests.set(0);
        cacheJwksRequests.set(0);
        MutableClock coalescingClock = new MutableClock(origin, ZoneOffset.UTC);
        try (TrustedOidcIssuerClient client = productionIssuerClient(
                cacheMetadataUri,
                issuerServer.getAddress().getAddress().getHostAddress(),
                coalescingClock)) {
            assertNotNull(client.currentJwks().block(Duration.ofSeconds(5)),
                    "The coalescing cache probe could not be primed");
            List<Mono<JWKSet>> callers = new ArrayList<>();
            for (int index = 0; index < 8; index++) {
                callers.add(client.refreshJwksForUnknownKid());
            }
            assertTrue(callers.stream().allMatch(call -> call == callers.getFirst()),
                    "Concurrent unknown-kid callers did not coalesce on one in-flight refresh");
            List<JWKSet> results = Flux.merge(callers)
                    .collectList()
                    .block(Duration.ofSeconds(5));
            assertNotNull(results, "The coalesced unknown-kid refresh returned no results");
            assertEquals(8, results.size(),
                    "Not every concurrent unknown-kid caller observed the coalesced result");
            assertEquals(1, cacheMetadataRequests.get(),
                    "A live metadata cache was unexpectedly re-fetched during key refresh");
            assertEquals(2, cacheJwksRequests.get(),
                    "Concurrent unknown-kid callers performed more than one JWKS refresh");
        } finally {
            cacheJwksStatus.set(200);
            cacheJwksBody.set(currentJwksJson());
        }
    }

    private void assertProductionAuthenticationManagerOrdering() {
        if (!ORDERING_PROBE_COMPLETE.compareAndSet(false, true)) {
            return;
        }
        AtomicInteger resolverCalls = new AtomicInteger();
        AtomicBoolean decoderSucceeded = new AtomicBoolean();
        ResolveExternalBearerPrincipalUseCase observedResolver = key -> {
            assertTrue(decoderSucceeded.get(),
                    "The durable resolver ran before successful token decoding");
            assertEquals(ISSUER, key.issuer(), "The observed resolver received another issuer");
            assertEquals(ACTIVE_SUBJECT, key.subject(),
                    "The observed resolver received another subject");
            resolverCalls.incrementAndGet();
            return Mono.just(ACTIVE_PRINCIPAL);
        };
        org.springframework.security.oauth2.jwt.ReactiveJwtDecoder observedDecoder = token -> {
            if ("rejected-token".equals(token)) {
                return Mono.error(new BadJwtException("decoder rejection"));
            }
            decoderSucceeded.set(true);
            Instant now = admissionClock.instant();
            return Mono.just(new Jwt(
                    token,
                    now,
                    now.plusSeconds(60),
                    Map.of("alg", "RS256"),
                    Map.of("iss", ISSUER, "sub", ACTIVE_SUBJECT)));
        };
        try {
            Class<?> managerType = Class.forName(
                    "works.magrathea.git.bootstrap.OidcBearerAuthenticationManager");
            var constructor = managerType.getDeclaredConstructor(
                    org.springframework.security.oauth2.jwt.ReactiveJwtDecoder.class,
                    ResolveExternalBearerPrincipalUseCase.class);
            assertTrue(constructor.trySetAccessible(),
                    "The focused production authentication-manager probe is inaccessible");
            ReactiveAuthenticationManager manager = (ReactiveAuthenticationManager)
                    constructor.newInstance(observedDecoder, observedResolver);
            captureFailure(
                    () -> manager.authenticate(new BearerTokenAuthenticationToken("rejected-token"))
                            .block(Duration.ofSeconds(2)),
                    "Decoder rejection did not fail authentication");
            assertEquals(0, resolverCalls.get(),
                    "Invalid-token decoding invoked durable binding resolution");
            Authentication admitted = manager.authenticate(
                            new BearerTokenAuthenticationToken("validated-token"))
                    .block(Duration.ofSeconds(2));
            assertNotNull(admitted, "Decoder success did not continue to binding resolution");
            assertEquals(1, resolverCalls.get(),
                    "Durable binding resolution did not run exactly once after decoder success");
        } catch (ReflectiveOperationException failure) {
            ORDERING_PROBE_COMPLETE.set(false);
            throw new IllegalStateException(
                    "The focused production authentication-manager ordering probe failed", failure);
        }
    }

    private void assertFailedUnknownKidRefreshIsThrottled(int refreshWindowSeconds) {
        char[] password = STORE_PASSWORD.clone();
        try (TrustedOidcIssuerClient client = new TrustedOidcIssuerClient(
                ISSUER,
                failedRefreshMetadataUri,
                trustStorePath,
                password,
                issuerServer.getAddress().getAddress().getHostAddress(),
                Duration.ofSeconds(2),
                Duration.ofSeconds(3),
                256 * 1024,
                Duration.ofMinutes(15),
                Duration.ofSeconds(refreshWindowSeconds),
                1,
                4,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC))) {
            assertFailure(
                    () -> client.refreshJwksForUnknownKid().block(Duration.ofSeconds(5)),
                    "The first failing unknown-kid refresh did not fail closed");
            assertEquals(1, failedRefreshMetadataRequests.get(),
                    "The failing refresh did not acquire configured metadata exactly once");
            assertEquals(1, failedRefreshJwksRequests.get(),
                    "The first failing refresh did not contact configured JWKS exactly once");

            assertFailure(
                    () -> client.refreshJwksForUnknownKid().block(Duration.ofSeconds(5)),
                    "A throttled unknown-kid refresh did not fail closed");
            assertEquals(1, failedRefreshMetadataRequests.get(),
                    "A throttled failed refresh reacquired metadata");
            assertEquals(1, failedRefreshJwksRequests.get(),
                    "A throttled failed refresh performed another network exchange");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void assertNonLiteralNetworkAddressesAreRejected(int refreshWindowSeconds) {
        for (String invalid : List.of(
                "256.0.0.1", "127.0.0.1.example", "fe80::1%lo0", "[::1]")) {
            char[] password = STORE_PASSWORD.clone();
            try {
                assertFailure(
                        () -> new TrustedOidcIssuerClient(
                                ISSUER,
                                failedRefreshMetadataUri,
                                trustStorePath,
                                password,
                                invalid,
                                Duration.ofSeconds(2),
                                Duration.ofSeconds(3),
                                256 * 1024,
                                Duration.ofMinutes(15),
                                Duration.ofSeconds(refreshWindowSeconds),
                                1,
                                4,
                                Clock.systemUTC()),
                        "A nonliteral or invalid static network address was accepted: " + invalid);
            } finally {
                Arrays.fill(password, '\0');
            }
        }
    }

    private void assertMappedAuthenticationIsServerOwned() {
        List<TokenFixture> active = presentedTokens.stream()
                .filter(fixture -> fixture.category() == TokenCategory.VALID_ACTIVE)
                .toList();
        assertEquals(5, active.size(),
                "The mapped-authority assertion did not cover all admitted profiles");
        try {
            assertNotNull(SignedJWT.parse(active.getLast().compactToken())
                            .getJWTClaimsSet().getClaim("roles"),
                    "The within-skew admitted token did not carry an authority trap claim");
        } catch (java.text.ParseException failure) {
            throw new IllegalStateException("The mapped-authority token was unreadable", failure);
        }
        for (TokenFixture fixture : active) {
            Authentication authentication = authenticate(fixture);
            assertEquals(ACTIVE_PRINCIPAL, authentication.getPrincipal(),
                    "Mapped authentication retained a token-derived principal");
            assertTrue(!(authentication.getPrincipal() instanceof Jwt),
                    "Mapped authentication exposed the decoded JWT as principal");
            assertEquals(null, authentication.getCredentials(),
                    "Mapped authentication retained bearer credentials");
            assertEquals(
                    List.of("OIDC_BOUND_PRINCIPAL"),
                    authentication.getAuthorities().stream()
                            .map(authority -> authority.getAuthority())
                            .toList(),
                    "Mapped authentication did not use the sole server-created authority");
        }
    }

    private void assertNoAdmissionAuthenticationsAreOpaque() {
        Object marker = null;
        for (TokenFixture fixture : presentedTokens) {
            assertEquals(TokenCategory.VALID_UNBOUND, fixture.category(),
                    "A no-admission authentication assertion used an invalid token");
            Authentication authentication = authenticate(fixture);
            Object principal = authentication.getPrincipal();
            assertTrue(!(principal instanceof Jwt),
                    "A valid unbound token exposed its decoded JWT as principal");
            assertTrue(!(principal instanceof Map<?, ?>),
                    "A valid unbound token exposed mutable external claims as principal");
            assertTrue(!(authentication instanceof
                            org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken),
                    "A valid unbound marker retained JWT claims on the authentication object");
            assertEquals("OIDC_NO_ADMISSION", authentication.getName(),
                    "A valid unbound token did not use the opaque server no-admission marker");
            assertEquals(List.of(), authentication.getAuthorities().stream().toList(),
                    "A valid unbound token received token-derived authorities");
            assertEquals(null, authentication.getCredentials(),
                    "A valid unbound token retained bearer credentials");
            assertEquals(null, authentication.getDetails(),
                    "A valid unbound token retained token-derived authentication details");
            if (marker == null) {
                marker = principal;
            } else {
                assertTrue(marker == principal,
                        "No-admission authentication used a token-specific principal instance");
            }
        }
    }

    private Authentication authenticate(TokenFixture fixture) {
        ReactiveAuthenticationManager manager = context.getBean(ReactiveAuthenticationManager.class);
        Authentication authentication = manager.authenticate(
                        new BearerTokenAuthenticationToken(fixture.compactToken()))
                .block(Duration.ofSeconds(5));
        assertNotNull(authentication, "Production bearer authentication returned no result");
        return authentication;
    }

    private List<TokenFixture> tokenFixtures(String selectedCaseGroup) {
        Instant now = admissionClock.instant();
        return switch (selectedCaseGroup) {
            case "accepted profiles" -> List.of(
                    signedToken(JWSAlgorithm.RS256, "at+jwt", RS256_KID,
                            rsaSigningKey, standardClaims(ACTIVE_SUBJECT, now), TokenCategory.VALID_ACTIVE),
                    signedToken(JWSAlgorithm.RS256, "application/at+jwt", RS256_KID,
                            rsaSigningKey, standardClaims(ACTIVE_SUBJECT, now), TokenCategory.VALID_ACTIVE),
                    signedToken(JWSAlgorithm.ES256, "at+jwt", ES256_KID,
                            esSigningKey, standardClaims(ACTIVE_SUBJECT, now), TokenCategory.VALID_ACTIVE),
                    signedToken(JWSAlgorithm.ES256, "application/at+jwt", ES256_KID,
                            esSigningKey, standardClaims(ACTIVE_SUBJECT, now), TokenCategory.VALID_ACTIVE),
                    signedToken(JWSAlgorithm.RS256, "at+jwt", RS256_KID,
                            rsaSigningKey, withinSkewIdentityClaims(now), TokenCategory.VALID_ACTIVE));
            case "exact binding" -> List.of(
                    validRsToken("ålice-42", now, false),
                    validRsToken("Ålice-42", now, false),
                    validRsToken("Unmapped-9", now, true),
                    validRsToken(INACTIVE_SUBJECT, now, false));
            case "exact issuer" -> List.of(
                    tokenWithClaims(claims("https://ID.example.test", ACTIVE_SUBJECT,
                            List.of(AUDIENCE), now, now.plusSeconds(3600), "client", "jti-issuer-1",
                            Set.of(), false)),
                    tokenWithClaims(claims(ISSUER + "/", ACTIVE_SUBJECT,
                            List.of(AUDIENCE), now, now.plusSeconds(3600), "client", "jti-issuer-2",
                            Set.of(), false)),
                    tokenWithClaims(claims("https://id.example.test:443", ACTIVE_SUBJECT,
                            List.of(AUDIENCE), now, now.plusSeconds(3600), "client", "jti-issuer-3",
                            Set.of(), false)));
            case "required token data" -> requiredTokenDataFixtures(now);
            case "temporal bounds" -> List.of(
                    tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                            now.minusSeconds(3631), now.minusSeconds(31), "client", "jti-time-1",
                            Set.of(), false)),
                    tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                            now.plusSeconds(62), now.plusSeconds(3662), "client", "jti-time-2",
                            Set.of(), false)),
                    tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                            now, now, "client", "jti-time-3", Set.of(), false)),
                    tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                            now, now.plusSeconds(3601), "client", "jti-time-4", Set.of(), false)));
            case "signature and profile" -> signatureAndProfileFixtures(now);
            case "controlled key refresh" -> List.of(unknownKeyToken(now));
            default -> throw new IllegalArgumentException(
                    "Unsupported REQ-AUTH-004 case group: " + selectedCaseGroup);
        };
    }

    private List<TokenFixture> requiredTokenDataFixtures(Instant now) {
        List<TokenFixture> fixtures = new ArrayList<>();
        fixtures.add(tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of("another-audience"),
                now, now.plusSeconds(3600), "client", "jti-required-wrong-aud", Set.of(), false)));
        for (String omitted : List.of("iss", "sub", "aud", "exp", "client_id", "iat", "jti")) {
            fixtures.add(tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                    now, now.plusSeconds(3600), "client", "jti-required-" + omitted,
                    Set.of(omitted), false)));
        }
        fixtures.add(tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                now, now.plusSeconds(3600), "", "jti-required-client", Set.of(), false)));
        fixtures.add(tokenWithClaims(claims(ISSUER, ACTIVE_SUBJECT, List.of(AUDIENCE),
                now, now.plusSeconds(3600), "client", "", Set.of(), false)));
        return List.copyOf(fixtures);
    }

    private List<TokenFixture> signatureAndProfileFixtures(Instant now) {
        JWTClaimsSet claims = standardClaims(ACTIVE_SUBJECT, now);
        String plain = new PlainJWT(claims).serialize();
        TokenFixture unsigned = new TokenFixture(
                plain, TokenCategory.INVALID, false, "at+jwt");
        SignedJWT symmetric = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.HS256)
                        .type(new JOSEObjectType("at+jwt"))
                        .keyID("symmetric-key")
                        .build(),
                claims);
        try {
            symmetric.sign(new MACSigner(new byte[32]));
        } catch (JOSEException failure) {
            throw new IllegalStateException("The symmetric rejection fixture could not be signed", failure);
        }
        TokenFixture wrongAlgorithm = new TokenFixture(
                symmetric.serialize(), TokenCategory.INVALID, true, "at+jwt");
        TokenFixture wrongSignature = signedToken(
                JWSAlgorithm.RS256,
                "at+jwt",
                RS256_KID,
                foreignRsaSigningKey,
                claims,
                TokenCategory.INVALID);
        TokenFixture weakIssuerKey = weakRsaToken(claims);
        TokenFixture idToken = signedToken(
                JWSAlgorithm.RS256,
                "JWT",
                RS256_KID,
                rsaSigningKey,
                claims,
                TokenCategory.INVALID);
        return List.of(unsigned, wrongAlgorithm, wrongSignature, weakIssuerKey, idToken);
    }

    private TokenFixture weakRsaToken(JWTClaimsSet claims) {
        assertEquals(1024,
                ((RSAPublicKey) weakRsaSigningKey.getPublic()).getModulus().bitLength(),
                "The issuer-owned weak RSA fixture is not a real 1024-bit key");
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .type(new JOSEObjectType("at+jwt"))
                        .keyID(WEAK_RS256_KID)
                        .build(),
                claims);
        try {
            token.sign(new RSASSASigner(
                    (RSAPrivateKey) weakRsaSigningKey.getPrivate(), true));
        } catch (JOSEException failure) {
            throw new IllegalStateException("The weak RSA rejection fixture could not be signed", failure);
        }
        return new TokenFixture(
                token.serialize(), TokenCategory.INVALID, true, "at+jwt");
    }

    private TokenFixture unknownKeyToken(Instant now) {
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt"))
                .keyID(UNKNOWN_KID)
                .jwkURL(jkuTrapUri)
                .x509CertURL(x5uTrapUri)
                .build();
        SignedJWT token = new SignedJWT(header, standardClaims(ACTIVE_SUBJECT, now));
        try {
            token.sign(new RSASSASigner((RSAPrivateKey) foreignRsaSigningKey.getPrivate()));
        } catch (JOSEException failure) {
            throw new IllegalStateException("The unknown-key fixture could not be signed", failure);
        }
        return new TokenFixture(token.serialize(), TokenCategory.UNKNOWN_KEY, true, "at+jwt");
    }

    private TokenFixture validRsToken(String subject, Instant now, boolean identityClaims) {
        return signedToken(
                JWSAlgorithm.RS256,
                "at+jwt",
                RS256_KID,
                rsaSigningKey,
                claims(ISSUER, subject, List.of(AUDIENCE), now, now.plusSeconds(3600),
                        "client", "jti-binding-" + Integer.toUnsignedString(subject.hashCode()),
                        Set.of(), identityClaims),
                TokenCategory.VALID_UNBOUND);
    }

    private TokenFixture tokenWithClaims(JWTClaimsSet claims) {
        return signedToken(
                JWSAlgorithm.RS256,
                "at+jwt",
                RS256_KID,
                rsaSigningKey,
                claims,
                TokenCategory.INVALID);
    }

    private TokenFixture signedToken(
            JWSAlgorithm algorithm,
            String type,
            String keyId,
            KeyPair keyPair,
            JWTClaimsSet claims,
            TokenCategory category) {
        SignedJWT token = new SignedJWT(
                new JWSHeader.Builder(algorithm)
                        .type(new JOSEObjectType(type))
                        .keyID(keyId)
                        .build(),
                claims);
        try {
            if (JWSAlgorithm.RS256.equals(algorithm)) {
                token.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
            } else if (JWSAlgorithm.ES256.equals(algorithm)) {
                token.sign(new ECDSASigner((ECPrivateKey) keyPair.getPrivate()));
            } else {
                throw new IllegalArgumentException("Unsupported fixture algorithm: " + algorithm);
            }
        } catch (JOSEException failure) {
            throw new IllegalStateException("A signed OIDC acceptance fixture could not be created", failure);
        }
        return new TokenFixture(token.serialize(), category, true, type);
    }

    private JWTClaimsSet standardClaims(String subject, Instant issuedAt) {
        return claims(ISSUER, subject, List.of(AUDIENCE), issuedAt, issuedAt.plusSeconds(3600),
                "magrathea-client", "jti-" + UUID.randomUUID(), Set.of(), false);
    }

    private JWTClaimsSet withinSkewIdentityClaims(Instant validationInstant) {
        Instant expiresAt = validationInstant.minusSeconds(29);
        return claims(
                ISSUER,
                ACTIVE_SUBJECT,
                List.of(AUDIENCE),
                expiresAt.minusSeconds(3600),
                expiresAt,
                "magrathea-client",
                "jti-within-skew-" + UUID.randomUUID(),
                Set.of(),
                true);
    }

    private static JWTClaimsSet claims(
            String issuer,
            String subject,
            List<String> audience,
            Instant issuedAt,
            Instant expiresAt,
            String clientId,
            String tokenId,
            Set<String> omitted,
            boolean identityClaims) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder();
        if (!omitted.contains("iss")) {
            builder.issuer(issuer);
        }
        if (!omitted.contains("sub")) {
            builder.subject(subject);
        }
        if (!omitted.contains("aud")) {
            builder.audience(audience);
        }
        if (!omitted.contains("exp")) {
            builder.expirationTime(java.util.Date.from(expiresAt));
        }
        if (!omitted.contains("client_id")) {
            builder.claim("client_id", clientId);
        }
        if (!omitted.contains("iat")) {
            builder.issueTime(java.util.Date.from(issuedAt));
        }
        if (!omitted.contains("jti")) {
            builder.jwtID(tokenId);
        }
        if (identityClaims) {
            builder.claim("username", "Ålice")
                    .claim("email", "alice@example.test")
                    .claim("groups", List.of("operators"))
                    .claim("roles", List.of("admin"))
                    .claim("scope", "api")
                    .claim("entitlements", List.of("global"));
        }
        return builder.build();
    }

    Path bindingDirectory() {
        return fixtureDirectory;
    }

    void startReviewerAdmission() {
        admissionClock = new MutableClock(Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneOffset.UTC);
        startProductionRuntime();
    }

    URI startAssignedReviewListener() {
        reviewAccess = true;
        startReviewerAdmission();
        return URI.create("http://127.0.0.1:" + applicationPort);
    }

    void stopAssignedReviewListener() throws IOException {
        context.close();
        context = null;
        bootstrapLoader.close();
        bootstrapLoader = null;
    }

    String signedReviewerToken(String subject) {
        return validRsToken(subject, admissionClock.instant(), false).compactToken();
    }

    void assertReviewerAdmission(String token, UUID expected) {
        var response = apiGet("/api", token);
        assertEquals(expected == null ? 403 : 200, response.status(), "Unexpected reviewer admission");
        if (expected != null) {
            var discovery = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
            assertEquals(expected.toString(), discovery.path("principal").asString(), "The bound principal was not returned");
            assertEquals("/api", discovery.at("/_links/self/href").asString(), "Discovery lost the local API root");
            assertNoLocalCredentialSurface(response);
        }
        assertTrue(metadataRequests.get() > 0 && jwksRequests.get() > 0,
                "The token did not reach the trusted HTTPS issuer boundary");
    }

    private void startProductionRuntime() {
        try {
            bootstrapLoader = new URLClassLoader(
                    new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader());
            Class<?> applicationType = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            application.setRegisterShutdownHook(false);
            application.addInitializers(applicationContext -> {
                if (!(applicationContext instanceof GenericApplicationContext generic)) {
                    throw new IllegalStateException(
                            "The production reactive context cannot accept the controlled clock");
                }
                generic.registerBean(
                        "oidcAcceptanceClock", Clock.class, () -> admissionClock);
            });
            application.setDefaultProperties(Map.ofEntries(
                    Map.entry("server.port", "0"),
                    Map.entry("server.address", "127.0.0.1"),
                    Map.entry("spring.main.banner-mode", "off"),
                    Map.entry("logging.level.root", "OFF"),
                    Map.entry("magrathea.oidc-authentication.enabled", "true"),
                    Map.entry("magrathea.oidc-authentication.mode", "OIDC"),
                    Map.entry("magrathea.oidc-authentication.issuer", configuredIssuer),
                    Map.entry("magrathea.oidc-authentication.audience", configuredAudience),
                    Map.entry("magrathea.oidc-authentication.allowed-algorithms", "RS256,ES256"),
                    Map.entry("magrathea.oidc-authentication.maximum-access-token-lifetime", "60m"),
                    Map.entry("magrathea.oidc-authentication.clock-skew", "30s"),
                    Map.entry("magrathea.oidc-authentication.metadata-uri", metadataUri.toString()),
                    Map.entry("magrathea.oidc-authentication.trust-store", trustStorePath.toString()),
                    Map.entry("magrathea.oidc-authentication.trust-store-password",
                            new String(STORE_PASSWORD)),
                    Map.entry("magrathea.oidc-authentication.binding-database",
                            bindingDatabase.toString()),
                    Map.entry("magrathea.oidc-authentication.connect-timeout", "2s"),
                    Map.entry("magrathea.oidc-authentication.response-timeout", "3s"),
                    Map.entry("magrathea.oidc-authentication.max-decoded-body", "256KB"),
                    Map.entry("magrathea.oidc-authentication.cache-ttl", "15m"),
                    Map.entry("magrathea.oidc-authentication.refresh-window", "10s"),
                    Map.entry("magrathea.oidc-authentication.network-address",
                            issuerServer.getAddress().getAddress().getHostAddress()),
                    Map.entry("magrathea.oidc-authentication.network.thread-cap", "2"),
                    Map.entry("magrathea.oidc-authentication.network.queue-cap", "32"),
                    Map.entry("magrathea.oidc-authentication.sqlite.thread-cap", "2"),
                    Map.entry("magrathea.oidc-authentication.sqlite.queue-cap", "32")));
            context = reviewAccess
                    ? application.run("--magrathea.oidc-review.data-directory=" + fixtureDirectory)
                    : application.run();
            Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
            assertNotNull(port, "The production WebFlux listener did not publish its port");
            applicationPort = port;
            assertClassAbsent("org.springframework.web.servlet.DispatcherServlet");
            assertClassAbsent("jakarta.servlet.Servlet");
        } catch (ReflectiveOperationException | IOException failure) {
            throw new IllegalStateException("The production WebFlux runtime is unavailable", failure);
        }
    }

    private ApiExchange apiGet(String path, String bearerToken) {
        URI uri = URI.create("http://127.0.0.1:" + applicationPort + path);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .GET();
        if (bearerToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }
        try {
            HttpResponse<String> response = apiClient.send(
                    request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new ApiExchange(response.statusCode(), response.headers(), response.body());
        } catch (IOException failure) {
            throw new IllegalStateException("A real live-socket production WebFlux GET failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A production WebFlux GET was interrupted", failure);
        }
    }

    private void assertCompactTokenFixture(TokenFixture fixture) {
        assertEquals(3, fixture.compactToken().split("\\.", -1).length,
                "An OIDC fixture was not compact JWT serialization");
        if (fixture.signed()) {
            try {
                SignedJWT parsed = SignedJWT.parse(fixture.compactToken());
                assertEquals(fixture.type(), parsed.getHeader().getType().toString(),
                        "A signed fixture did not retain its typ value");
            } catch (java.text.ParseException failure) {
                throw new IllegalStateException("A signed OIDC fixture was unreadable", failure);
            }
        }
    }

    private SSLContext createTlsStoresAndServerContext() throws Exception {
        Path serverStorePath = fixtureDirectory.resolve("issuer-server.p12");
        String keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
        Process process = new ProcessBuilder(
                        keytool,
                        "-genkeypair",
                        "-alias", "issuer",
                        "-keyalg", "EC",
                        "-groupname", "secp256r1",
                        "-validity", "2",
                        "-dname", "CN=" + ISSUER_HOST,
                        "-ext", "SAN=dns:" + ISSUER_HOST,
                        "-storetype", "PKCS12",
                        "-keystore", serverStorePath.toString(),
                        "-storepass", new String(STORE_PASSWORD),
                        "-keypass", new String(STORE_PASSWORD),
                        "-noprompt")
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("The trusted HTTPS certificate fixture timed out");
        }
        assertEquals(0, process.exitValue(),
                "The trusted HTTPS certificate fixture failed: " + output);

        KeyStore serverStore = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(serverStorePath)) {
            serverStore.load(input, STORE_PASSWORD);
        }
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(serverStore, STORE_PASSWORD);
        SSLContext serverContext = SSLContext.getInstance("TLS");
        serverContext.init(keyManagers.getKeyManagers(), null, new SecureRandom());

        Certificate certificate = serverStore.getCertificate("issuer");
        trustStorePath = fixtureDirectory.resolve("issuer-trust.p12");
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        trustStore.load(null, STORE_PASSWORD);
        trustStore.setCertificateEntry("issuer", certificate);
        try (var outputStream = Files.newOutputStream(trustStorePath)) {
            trustStore.store(outputStream, STORE_PASSWORD);
        }
        Files.setPosixFilePermissions(trustStorePath, OWNER_FILE_PERMISSIONS);
        TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
        trustManagers.init(trustStore);
        fixtureClientSslContext = SSLContext.getInstance("TLS");
        fixtureClientSslContext.init(null, trustManagers.getTrustManagers(), new SecureRandom());
        return serverContext;
    }

    private void startTrapServer() throws IOException {
        trapExecutor = Executors.newVirtualThreadPerTaskExecutor();
        trapServer = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        trapServer.setExecutor(trapExecutor);
        trapServer.createContext("/jku", exchange -> respondJson(
                exchange, jkuTrapRequests, "{\"keys\":[]}"));
        trapServer.createContext("/x5u", exchange -> respondJson(
                exchange, x5uTrapRequests, "[]"));
        trapServer.start();
        int port = trapServer.getAddress().getPort();
        jkuTrapUri = URI.create("http://127.0.0.1:" + port + "/jku");
        x5uTrapUri = URI.create("http://127.0.0.1:" + port + "/x5u");
    }

    private void generateSigningKeys() throws Exception {
        KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);
        rsaSigningKey = rsa.generateKeyPair();
        foreignRsaSigningKey = rsa.generateKeyPair();
        rsa.initialize(1024);
        weakRsaSigningKey = rsa.generateKeyPair();
        KeyPairGenerator ec = KeyPairGenerator.getInstance("EC");
        ec.initialize(new ECGenParameterSpec("secp256r1"));
        esSigningKey = ec.generateKeyPair();
    }

    private String currentJwksJson() {
        RSAKey rsa = new RSAKey.Builder((RSAPublicKey) rsaSigningKey.getPublic())
                .keyID(RS256_KID)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        ECKey ec = new ECKey.Builder(Curve.P_256, (ECPublicKey) esSigningKey.getPublic())
                .keyID(ES256_KID)
                .algorithm(JWSAlgorithm.ES256)
                .build();
        RSAKey weakRsa = new RSAKey.Builder((RSAPublicKey) weakRsaSigningKey.getPublic())
                .keyID(WEAK_RS256_KID)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        return JSONObjectUtils.toJSONString(
                new JWKSet(List.of(rsa, ec, weakRsa)).toJSONObject());
    }

    private String replacementJwksJson() {
        RSAKey replacement = new RSAKey.Builder(
                        (RSAPublicKey) foreignRsaSigningKey.getPublic())
                .keyID("cache-replacement")
                .algorithm(JWSAlgorithm.RS256)
                .build();
        return JSONObjectUtils.toJSONString(new JWKSet(replacement).toJSONObject());
    }

    private TrustedOidcIssuerClient productionIssuerClient(
            URI endpoint, String networkAddress, Clock clientClock) {
        char[] password = STORE_PASSWORD.clone();
        try {
            return new TrustedOidcIssuerClient(
                    ISSUER,
                    endpoint,
                    trustStorePath,
                    password,
                    networkAddress,
                    Duration.ofSeconds(2),
                    Duration.ofSeconds(3),
                    256 * 1024,
                    Duration.ofMinutes(15),
                    Duration.ofSeconds(10),
                    1,
                    16,
                    clientClock);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static URI issuerUri(int port, String path) {
        return URI.create("https://" + ISSUER_HOST + ":" + port + path);
    }

    private String trustedHttpsGet(URI uri) throws Exception {
        try (Socket transport = new Socket()) {
            transport.connect(
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), uri.getPort()), 2000);
            try (SSLSocket socket = (SSLSocket) fixtureClientSslContext
                    .getSocketFactory()
                    .createSocket(transport, ISSUER_HOST, uri.getPort(), true)) {
                SSLParameters parameters = socket.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                parameters.setServerNames(List.of(new SNIHostName(ISSUER_HOST)));
                socket.setSSLParameters(parameters);
                socket.setSoTimeout(3000);
                socket.startHandshake();
                String request = "GET " + uri.getRawPath() + " HTTP/1.1\r\nHost: "
                        + ISSUER_HOST + "\r\nConnection: close\r\n\r\n";
                socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
                ByteArrayOutputStream response = new ByteArrayOutputStream();
                socket.getInputStream().transferTo(response);
                byte[] bytes = response.toByteArray();
                assertTrue(bytes.length <= 256 * 1024,
                        "The HTTPS fixture response exceeded the decoded-body bound");
                String http = response.toString(StandardCharsets.UTF_8);
                assertTrue(http.startsWith("HTTP/1.1 200") || http.startsWith("HTTP/1.0 200"),
                        "The trusted HTTPS fixture returned a non-success response: " + http);
                int bodyStart = http.indexOf("\r\n\r\n");
                assertTrue(bodyStart >= 0, "The trusted HTTPS fixture returned no HTTP body");
                return http.substring(bodyStart + 4);
            }
        }
    }

    private static void respondJson(
            HttpExchange exchange, AtomicInteger counter, String body) throws IOException {
        counter.incrementAndGet();
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "application/json");
        exchange.getResponseHeaders().set(HttpHeaders.CACHE_CONTROL, "max-age=900");
        exchange.sendResponseHeaders(200, bytes.length);
        try (var response = exchange.getResponseBody()) {
            response.write(bytes);
        }
    }

    private static void respondStatus(
            HttpExchange exchange, AtomicInteger counter, int status) throws IOException {
        counter.incrementAndGet();
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }

    private static void respondOversized(
            HttpExchange exchange, AtomicInteger counter) throws IOException {
        counter.incrementAndGet();
        exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "application/json");
        exchange.sendResponseHeaders(200, 256L * 1024 + 1);
        exchange.close();
    }

    private String bindingSnapshot() {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + bindingDatabase);
                var statement = connection.prepareStatement("""
                        SELECT issuer, subject, principal_id, active
                        FROM oidc_principal_binding
                        ORDER BY issuer, subject
                        """);
                var rows = statement.executeQuery()) {
            StringBuilder snapshot = new StringBuilder();
            while (rows.next()) {
                snapshot.append(rows.getString("issuer")).append('\u0000')
                        .append(rows.getString("subject")).append('\u0000')
                        .append(rows.getString("principal_id")).append('\u0000')
                        .append(rows.getInt("active")).append('\n');
            }
            return snapshot.toString();
        } catch (SQLException failure) {
            throw new IllegalStateException("The durable OIDC binding fixture is unavailable", failure);
        }
    }

    private List<ApiExchange> responsesFor(TokenCategory... categories) {
        Set<TokenCategory> selected = new HashSet<>(List.of(categories));
        List<ApiExchange> selectedResponses = new ArrayList<>();
        for (int index = 0; index < presentedTokens.size(); index++) {
            if (selected.contains(presentedTokens.get(index).category())) {
                selectedResponses.add(responses.get(index));
            }
        }
        return List.copyOf(selectedResponses);
    }

    private static void assertNoLocalCredentialSurface(ApiExchange response) {
        assertTrue(!response.body().contains("urn:magrathea-git:rel:local-credential-exchange"),
                "OIDC /api exposed the LOCAL credential-exchange relation");
        assertEquals(null, response.header(HttpHeaders.SET_COOKIE),
                "OIDC bearer processing created a cookie-backed security context");
    }

    private static boolean sameResponse(ApiExchange left, ApiExchange right) {
        return left != null
                && right != null
                && left.status() == right.status()
                && Objects.equals(left.contentType(), right.contentType())
                && Objects.equals(left.body(), right.body())
                && Objects.equals(
                        left.header(HttpHeaders.WWW_AUTHENTICATE),
                        right.header(HttpHeaders.WWW_AUTHENTICATE));
    }

    private static void assertUniformStatus(
            int expected, List<ApiExchange> exchanges, String message) {
        assertTrue(!exchanges.isEmpty(), "No bearer requests were exercised");
        exchanges.forEach(exchange -> assertEquals(expected, exchange.status(), message));
    }

    private void assertClassAbsent(String className) {
        try {
            Class.forName(className, false, bootstrapLoader);
            throw new AssertionError("Forbidden MVC/Servlet class is present: " + className);
        } catch (ClassNotFoundException expected) {
            // Expected production WebFlux-only classpath.
        }
    }

    private void requireFixtureDirectory() {
        assertNotNull(fixtureDirectory, "The OIDC fixture directory was not configured");
    }

    private static URL bootstrapClassesUrl() throws java.net.MalformedURLException {
        Path root = Path.of("").toAbsolutePath().normalize();
        if (!Files.isDirectory(root.resolve("bootstrap-application"))) {
            root = root.getParent();
        }
        return root.resolve("bootstrap-application/target/classes").toUri().toURL();
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (root == null || Files.notExists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static Exception preserve(Exception original, Exception additional) {
        if (original == null) {
            return additional;
        }
        original.addSuppressed(additional);
        return original;
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertNotNull(Object value, String message) {
        assertTrue(value != null, message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertStartsWith(String prefix, String value, String message) {
        assertTrue(value != null && value.startsWith(prefix), message + "; actual=" + value);
    }

    private static void assertFailure(Runnable action, String message) {
        captureFailure(action, message);
    }

    private static Throwable captureFailure(Runnable action, String message) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            return expected;
        }
        throw new AssertionError(message);
    }

    private static void assertCause(
            Throwable failure, Class<? extends Throwable> expected, String message) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (expected.isInstance(current)) {
                return;
            }
        }
        throw new AssertionError(message + "; actual=" + failure, failure);
    }

    private static void assertMessageContains(
            Throwable failure, String expected, String message) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getMessage() != null && current.getMessage().contains(expected)) {
                return;
            }
        }
        throw new AssertionError(message + "; actual=" + failure, failure);
    }

    private static void assertElapsed(
            Duration actual, Duration minimum, Duration maximum, String message) {
        assertTrue(actual.compareTo(minimum) >= 0 && actual.compareTo(maximum) <= 0,
                message + "; tolerated=" + minimum + ".." + maximum + ", actual=" + actual);
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Best-effort fixture cleanup.
        }
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> instant;
        private final ZoneId zone;

        private MutableClock(Instant instant, ZoneId zone) {
            this.instant = new AtomicReference<>(Objects.requireNonNull(instant, "instant"));
            this.zone = Objects.requireNonNull(zone, "zone");
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId requestedZone) {
            return new MutableClock(instant(), requestedZone);
        }

        @Override
        public Instant instant() {
            return instant.get();
        }

        private void advance(Duration duration) {
            instant.updateAndGet(current -> current.plus(duration));
        }
    }

    private enum TokenCategory {
        VALID_ACTIVE,
        VALID_UNBOUND,
        INVALID,
        UNKNOWN_KEY
    }

    private record TokenFixture(
            String compactToken, TokenCategory category, boolean signed, String type) {
    }

    private record ApiExchange(
            int status, java.net.http.HttpHeaders headers, String body) {
        String header(String name) {
            return headers.firstValue(name).orElse(null);
        }

        String contentType() {
            return header(HttpHeaders.CONTENT_TYPE);
        }
    }
}
