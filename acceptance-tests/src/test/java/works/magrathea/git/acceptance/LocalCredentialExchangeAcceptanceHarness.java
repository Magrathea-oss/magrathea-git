package works.magrathea.git.acceptance;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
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
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.WebHandler;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase;
import works.magrathea.git.identity.access.application.LocalCredentialExchangeService;
import works.magrathea.git.identity.access.application.LocalCredentialVerificationPort;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;
import works.magrathea.git.identity.access.domain.LocalLoginRollingLimiter;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialHasher;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialVerifier;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorInfrastructureException;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.identity.access.repository.application.LocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalCredentialRecord;
import works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter;

/** Production-path acceptance harness for the authoritative REQ-AUTH-002 scenario. */
final class LocalCredentialExchangeAcceptanceHarness implements AutoCloseable {

    private static final UUID EXPECTED_INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    private static final UUID EXPECTED_PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final String EXPECTED_USERNAME = "local.admin";
    private static final String VALID_SECRET = "correct-horse-battery-42";
    private static final String WRONG_SECRET = "wrong-password-must-not-escape";
    private static final URI EXPECTED_PUBLIC_ORIGIN = URI.create("https://git.example.test");
    private static final Instant INITIAL_TIME = Instant.parse("2026-07-16T12:00:00Z");
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final Pattern EXACT_PHC = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=65536,t=3,p=1\\$([^$]+)\\$([^$]+)$");
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final MutableClock clock = new MutableClock(INITIAL_TIME);
    private final List<HttpExchange> exchanges =
            Collections.synchronizedList(new ArrayList<>());
    private final List<String> rejectedSecrets =
            Collections.synchronizedList(new ArrayList<>(List.of(WRONG_SECRET)));

    private Path dataDirectory;
    private URI publicOrigin;
    private UUID installationId;
    private UUID principalId;
    private String credentialPhc;
    private SqliteLocalCredentialExchangeRepository sqliteRepository;
    private ObservedRepository repository;
    private Argon2idLocalCredentialVerifier productionVerifier;
    private ObservedVerifier verifier;
    private InstallationSigningKeyStore signingKeyStore;
    private Es256LocalAccessTokenIssuer tokenIssuer;
    private LocalCredentialExchangeHttpAdapter httpAdapter;
    private HttpExchange discovery;
    private URI discoveredExchangeUri;
    private String pendingRequestMediaType;
    private HttpExchange successfulExchange;
    private SignedJWT signedToken;
    private HttpExchange knownWrongResponse;
    private HttpExchange unknownWrongResponse;
    private int actualVerificationBaseline;
    private int dummyVerificationBaseline;
    private final List<HttpExchange> canonicalPairFailures = new ArrayList<>();
    private final List<HttpExchange> limitedResponses = new ArrayList<>();
    private HttpExchange pairSuccess;

    void configureLocalMode(String mode, String configuredPublicOrigin) throws IOException {
        assertEquals("LOCAL", mode, "The configured authentication mode changed");
        publicOrigin = URI.create(configuredPublicOrigin);
        assertEquals(EXPECTED_PUBLIC_ORIGIN, publicOrigin, "The configured public origin changed");
        dataDirectory = Files.createTempDirectory("req-auth-002-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
    }

    void identifyInstallation(String installation, String administratorPrincipal) {
        installationId = UUID.fromString(installation);
        principalId = UUID.fromString(administratorPrincipal);
        assertEquals(EXPECTED_INSTALLATION_ID, installationId, "The fixed installation identity changed");
        assertEquals(EXPECTED_PRINCIPAL_ID, principalId, "The fixed administrator identity changed");
    }

    void initializeCredential(
            String username,
            int saltBytes,
            int outputBytes,
            String memoryCost,
            String iterationCost,
            String parallelism) {
        assertEquals(EXPECTED_USERNAME, username, "The exact case-sensitive username changed");
        assertEquals(16, saltBytes, "The required Argon2id salt length changed");
        assertEquals(32, outputBytes, "The required Argon2id output length changed");
        assertEquals("m=65536", memoryCost, "The required Argon2id memory cost changed");
        assertEquals("t=3", iterationCost, "The required Argon2id iteration cost changed");
        assertEquals("p=1", parallelism, "The required Argon2id parallelism changed");

        char[] secret = VALID_SECRET.toCharArray();
        AtomicReference<String> generated = new AtomicReference<>();
        try (Argon2idLocalCredentialHasher hasher = new Argon2idLocalCredentialHasher(1, 4)) {
            StepVerifier.create(hasher.hash(secret))
                    .assertNext(generated::set)
                    .verifyComplete();
        } finally {
            Arrays.fill(secret, '\0');
        }
        credentialPhc = generated.get();
        assertExactPhc(credentialPhc);

        try (SqliteLocalAdministratorRepository initialization =
                new SqliteLocalAdministratorRepository(dataDirectory, 1, 4)) {
            StepVerifier.create(initialization.initialize(
                            new LocalAdministratorRecord(principalId, username, credentialPhc)))
                    .expectNextMatches(stored -> stored.principalId().equals(principalId)
                            && stored.username().equals(username)
                            && stored.credentialPhc().equals(credentialPhc))
                    .verifyComplete();
        }
        assembleProductionPath();
        assertSecureSigningStorage();
    }

    void anonymousGet(String path) {
        assertEquals(LocalCredentialExchangeHttpAdapter.DISCOVERY_PATH, path, "Discovery path changed");
        discovery = runtimeGet(path);
        assertEquals(200, discovery.status(), "Anonymous discovery did not succeed");
    }

    void assertSuccessfulMediaType(String expectedMediaType) {
        assertEquals(expectedMediaType, discovery.mediaType(), "Discovery media type changed");
    }

    void assertDiscoveryRelation(String relation) {
        JsonNode body = json(discovery.body());
        JsonNode links = body.path("_links");
        assertEquals(2, links.size(), "Anonymous discovery must contain exactly self and credential exchange");
        JsonNode self = links.path("self");
        assertEquals(EXPECTED_PUBLIC_ORIGIN.resolve(LocalCredentialExchangeHttpAdapter.DISCOVERY_PATH).toASCIIString(),
                self.path("href").asText(), "The self link does not identify the configured discovery resource");
        assertFalse(self.path("templated").asBoolean(true), "The self link is templated");
        JsonNode advertised = links.path(relation);
        assertTrue(advertised.isObject(), "The credential exchange relation is absent");
        assertFalse(advertised.path("templated").asBoolean(true), "The exchange link is templated");
        discoveredExchangeUri = URI.create(advertised.path("href").asText());
        assertEquals(
                EXPECTED_PUBLIC_ORIGIN,
                URI.create(discoveredExchangeUri.getScheme() + "://" + discoveredExchangeUri.getAuthority()),
                "The exchange link does not use the configured public origin");
        assertFalse(discoveredExchangeUri.getPath().equals("/api"), "Discovery reused the public API root");
    }

    void assertTargetWasDiscovered() {
        assertNotNull(discoveredExchangeUri, "The exchange target was not read from HAL discovery");
        assertFalse(
                discoveredExchangeUri.toASCIIString().contains(VALID_SECRET),
                "The discovered link contains credential material");
    }

    void prepareDiscoveredPost(String mediaType) {
        assertNotNull(discoveredExchangeUri, "The client did not discover an exchange target");
        pendingRequestMediaType = mediaType;
        assertEquals(MediaType.APPLICATION_JSON_VALUE, mediaType, "Exchange request media type changed");
    }

    void postValidCredential(String usernameMember, String secretMember, String username) {
        assertEquals("username", usernameMember, "The username JSON member changed");
        assertEquals("secret", secretMember, "The secret JSON member changed");
        assertEquals(EXPECTED_USERNAME, username, "The submitted exact username changed");
        successfulExchange = post(
                discoveredExchangeUri,
                "192.0.2.10",
                username,
                VALID_SECRET,
                Map.of(),
                pendingRequestMediaType);
        assertEquals(200, successfulExchange.status(), "Valid local authentication failed");
    }

    void assertNoSecretExposure() throws IOException {
        List<String> secretOracles = new ArrayList<>(rejectedSecrets);
        secretOracles.add(VALID_SECRET);
        byte[] persisted = Files.readAllBytes(databasePath());
        for (String secret : secretOracles) {
            assertFalse(
                    contains(persisted, secret.getBytes(StandardCharsets.UTF_8)),
                    "A plaintext secret was persisted");
            assertFalse(credentialPhc.contains(secret), "A plaintext secret is present in the PHC");
            for (HttpExchange exchange : exchanges) {
                assertFalse(exchange.body().contains(secret), "A response contains a plaintext secret");
                assertFalse(exchange.uri().toASCIIString().contains(secret), "A request URI contains a secret");
                assertFalse(exchange.headers().toString().contains(secret), "An HTTP header contains a secret");
            }
        }
    }

    void assertProfiledBearerToken(String algorithm, String tokenType, String keyId)
            throws Exception {
        JsonNode response = json(successfulExchange.body());
        assertEquals("Bearer", response.path("token_type").asText(), "Token representation is not bearer");
        String compact = response.path("access_token").asText();
        assertFalse(compact.isBlank(), "The access token is absent");
        signedToken = SignedJWT.parse(compact);
        assertEquals(
                algorithm.substring("alg=".length()),
                signedToken.getHeader().getAlgorithm().getName(),
                "The token algorithm changed");
        assertEquals(
                tokenType.substring("typ=".length()),
                signedToken.getHeader().getType().toString(),
                "The token type changed");
        assertEquals("kid", keyId, "The key-version header name changed");
        String kid = signedToken.getHeader().getKeyID();
        assertEquals(signingKeyStore.material().kid(), kid, "The token did not use the stored key version");
        assertTrue(decodedBase64UrlLength(kid) >= 16, "The opaque key version has less than 128 bits");
        assertFalse(kid.contains(installationId.toString()), "The key version exposes installation identity");
        assertTrue(
                signedToken.verify(new ECDSAVerifier(signingKeyStore.material().publicKey())),
                "The compact token signature does not verify with the actual installation public key");
        assertEquals(JWSAlgorithm.ES256, signedToken.getHeader().getAlgorithm(), "The JWS is not ES256");
    }

    void assertTokenClaim(String claim, String expectedValue) throws Exception {
        Object actual = signedToken.getJWTClaimsSet().getClaim(claim);
        if ("aud".equals(claim)) {
            assertEquals(List.of(expectedValue), signedToken.getJWTClaimsSet().getAudience(), "Token audience changed");
        } else {
            assertEquals(expectedValue, actual, "Token claim " + claim + " changed");
        }
    }

    void assertTokenTimes(
            String issuedAt,
            String notBefore,
            String equalIssuedAt,
            String expiresAt,
            int lifetimeMinutes,
            String lifetimeStart) throws Exception {
        assertEquals("iat", issuedAt, "Issued-at claim name changed");
        assertEquals("nbf", notBefore, "Not-before claim name changed");
        assertEquals("iat", equalIssuedAt, "Not-before comparison changed");
        assertEquals("exp", expiresAt, "Expiry claim name changed");
        assertEquals("iat", lifetimeStart, "Expiry basis changed");
        Map<String, Object> claims = signedToken.getJWTClaimsSet().getClaims();
        assertTrue(claims.get("iat") instanceof java.util.Date, "iat is not a NumericDate");
        Instant iat = signedToken.getJWTClaimsSet().getIssueTime().toInstant();
        Instant nbf = signedToken.getJWTClaimsSet().getNotBeforeTime().toInstant();
        Instant exp = signedToken.getJWTClaimsSet().getExpirationTime().toInstant();
        assertEquals(iat, nbf, "nbf does not equal iat");
        assertEquals(Duration.ofMinutes(lifetimeMinutes), Duration.between(iat, exp), "Token lifetime changed");
        assertEquals(INITIAL_TIME, iat, "The issuer did not use the controlled clock");
    }

    void assertClaimEntropy(String claim, int minimumBits) throws Exception {
        assertEquals("jti", claim, "The entropy-bearing claim changed");
        String jti = signedToken.getJWTClaimsSet().getJWTID();
        assertTrue(decodedBase64UrlLength(jti) * 8 >= minimumBits, "jti entropy is too small");
        assertFalse(jti.contains(installationId.toString()), "jti exposes installation identity");
    }

    void assertNoAuthorizationGrant() throws Exception {
        Set<String> claims = signedToken.getJWTClaimsSet().getClaims().keySet();
        for (String forbidden : List.of(
                "role", "roles", "permission", "permissions", "scope", "authorities", "entitlements")) {
            assertFalse(claims.contains(forbidden), "Token contains authorization grant " + forbidden);
        }
        assertEquals(
                Set.of("iss", "sub", "aud", "iat", "nbf", "exp", "jti"),
                claims,
                "The token contains claims outside the exact identity profile");
    }

    void assertSuccessfulExchangeHal(String mediaType) {
        assertEquals(200, successfulExchange.status(), "Successful exchange status changed");
        assertEquals(mediaType, successfulExchange.mediaType(), "Successful exchange media type changed");
        assertEquals("no-store", successfulExchange.headers().getFirst(HttpHeaders.CACHE_CONTROL), "Success is cacheable");
        JsonNode response = json(successfulExchange.body());
        assertEquals(
                Set.of("access_token", "token_type", "expires_in", "_links"),
                fieldNames(response),
                "HAL token representation shape changed");
        assertEquals(1, occurrences(successfulExchange.body(), "access_token"), "Response represents more than one token");
        assertTrue(response.path("_links").path("self").isObject(), "Successful result is not represented as HAL");
    }

    void exchangeKnownAndUnknownWrong(
            String remoteAddress,
            String secretMember,
            String knownUsername,
            String unknownUsername) {
        assertEquals("secret", secretMember, "Wrong-secret member changed");
        actualVerificationBaseline = verifier.actualVerifications();
        dummyVerificationBaseline = verifier.dummyVerifications();
        knownWrongResponse = post(discoveredExchangeUri, remoteAddress, knownUsername, WRONG_SECRET, Map.of(), "application/json");
        unknownWrongResponse = post(discoveredExchangeUri, remoteAddress, unknownUsername, WRONG_SECRET, Map.of(), "application/json");
    }

    void assertIndistinguishableFailures(int status) {
        assertEquals(status, knownWrongResponse.status(), "Known-user rejection status changed");
        assertEquals(status, unknownWrongResponse.status(), "Unknown-user rejection status changed");
        assertEquals(knownWrongResponse.mediaType(), unknownWrongResponse.mediaType(), "Failure media types differ");
        assertEquals(knownWrongResponse.headers(), unknownWrongResponse.headers(), "Failure headers differ");
        assertEquals(knownWrongResponse.body(), unknownWrongResponse.body(), "Failure bodies differ");
        JsonNode problem = json(knownWrongResponse.body());
        assertEquals(Set.of("type", "title", "status"), fieldNames(problem), "401 is not generic RFC 9457");
        assertEquals(
                "urn:magrathea-git:problem:authentication-failed",
                problem.path("type").asText(),
                "Generic 401 uses an unsafe or unstable problem type");
        assertEquals(
                "Bearer",
                knownWrongResponse.headers().getFirst(HttpHeaders.WWW_AUTHENTICATE),
                "Generic 401 lacks the standards-compliant bearer challenge");
        assertFalse(problem.has("detail"), "Generic 401 contains detail");
    }

    void assertKnownVerification() {
        assertEquals(actualVerificationBaseline + 1, verifier.actualVerifications(), "Known username skipped stored-PHC verification");
        assertTrue(
                verifier.actualThreads().stream().allMatch(name -> name.startsWith("local-login-argon2id-")),
                "Stored-PHC verification left its dedicated bounded scheduler");
        assertTrue(
                repository.lookupThreads().stream().allMatch(name -> name.startsWith("local-login-sqlite-")),
                "Credential lookup left its dedicated bounded scheduler");
    }

    void assertDummyVerification() {
        assertEquals(dummyVerificationBaseline + 1, verifier.dummyVerifications(), "Unknown username skipped dummy Argon2id verification");
        assertTrue(
                verifier.dummyThreads().stream().allMatch(name -> name.startsWith("local-login-argon2id-")),
                "Dummy verification left its dedicated bounded scheduler");
    }

    void sendFiveCanonicalPairFailures(
            String username,
            int windowMinutes,
            String firstAddress,
            String equivalentAddress) {
        assertEquals(15, windowMinutes, "Rolling window changed");
        for (int attempt = 0; attempt < 5; attempt++) {
            String address = attempt % 2 == 0 ? firstAddress : equivalentAddress;
            Map<String, String> spoofed = Map.of(
                    "Forwarded", "for=198.51.100." + (attempt + 1),
                    "X-Forwarded-For", "203.0.113." + (attempt + 1));
            canonicalPairFailures.add(post(
                    discoveredExchangeUri,
                    address,
                    username,
                    WRONG_SECRET,
                    spoofed,
                    "application/json"));
        }
    }

    void assertSpoofingWasIgnored(String forwarded, String xForwardedFor) {
        assertEquals("Forwarded", forwarded, "Forwarded header name changed");
        assertEquals("X-Forwarded-For", xForwardedFor, "X-Forwarded-For header name changed");
        assertTrue(
                canonicalPairFailures.stream().allMatch(response -> response.status() == 401),
                "A spoofed forwarding header changed a direct-peer decision");
    }

    void assertFiveFailuresConsumedPair(int status, String address, String username)
            throws Exception {
        assertEquals(5, canonicalPairFailures.size(), "Canonical pair request count changed");
        assertTrue(canonicalPairFailures.stream().allMatch(response -> response.status() == status), "One of the first five failures was not generic 401");
        assertEquals(5L, failureCount(address, username), "Equivalent IPv6 spellings did not share one durable pair");
        assertAtomicConcurrentFailureRegistration();
    }

    private void assertAtomicConcurrentFailureRegistration() throws Exception {
        String remoteAddress = "192.0.2.70";
        for (int failure = 0; failure < 4; failure++) {
            HttpExchange rejected = post(
                    discoveredExchangeUri,
                    remoteAddress,
                    EXPECTED_USERNAME,
                    WRONG_SECRET,
                    Map.of(),
                    MediaType.APPLICATION_JSON_VALUE);
            assertEquals(401, rejected.status(), "Concurrent limiter fixture was not rejected");
        }

        verifier.releaseTwoActualVerificationsTogether();
        HttpExchange first;
        HttpExchange second;
        try (var requests = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<HttpExchange> firstRequest = requests.submit(() -> post(
                    discoveredExchangeUri,
                    remoteAddress,
                    EXPECTED_USERNAME,
                    WRONG_SECRET,
                    Map.of(),
                    MediaType.APPLICATION_JSON_VALUE));
            Future<HttpExchange> secondRequest = requests.submit(() -> post(
                    discoveredExchangeUri,
                    remoteAddress,
                    EXPECTED_USERNAME,
                    WRONG_SECRET,
                    Map.of(),
                    MediaType.APPLICATION_JSON_VALUE));
            first = completed(firstRequest);
            second = completed(secondRequest);
        }

        List<Integer> statuses = java.util.stream.Stream.of(first, second)
                .map(HttpExchange::status)
                .sorted()
                .toList();
        assertEquals(
                List.of(401, 429),
                statuses,
                "Atomic final registration did not admit exactly the fifth failure");
        assertEquals(
                5L,
                failureCount(remoteAddress, EXPECTED_USERNAME),
                "Concurrent bad requests persisted more than five pair failures");
    }

    private static <T> T completed(Future<T> future) throws Exception {
        try {
            return future.get(15, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof Exception checked) {
                throw checked;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException(cause);
        }
    }

    void assertIndependentPairs(String username, String remoteAddress) throws SQLException {
        HttpExchange usernamePair = post(discoveredExchangeUri, "2001:db8::44", username, WRONG_SECRET, Map.of(), "application/json");
        HttpExchange addressPair = post(discoveredExchangeUri, remoteAddress, EXPECTED_USERNAME, WRONG_SECRET, Map.of(), "application/json");
        assertEquals(401, usernamePair.status(), "Case-distinct username did not have an independent allowance");
        assertEquals(401, addressPair.status(), "Distinct direct address did not have an independent allowance");
        assertEquals(1L, failureCount("2001:db8::44", username), "Case-distinct username pair was not isolated");
        assertEquals(1L, failureCount(remoteAddress, EXPECTED_USERNAME), "Distinct direct-address pair was not isolated");
        assertEquals(5L, failureCount("2001:db8::44", EXPECTED_USERNAME), "Independent failures changed the limited pair");
    }

    void reopenLimiter(String remoteAddress, String username) {
        assertEquals("2001:db8::44", remoteAddress, "Reopen pair address changed");
        assertEquals(EXPECTED_USERNAME, username, "Reopen pair username changed");
        reopenRepository();
    }

    void assertSixthAndLaterLimited(int status) {
        int verificationsBeforeLimitedRequests = verifier.actualVerifications();
        HttpExchange sixth = post(discoveredExchangeUri, "2001:db8::44", EXPECTED_USERNAME, WRONG_SECRET, Map.of("Forwarded", "for=192.0.2.200"), "application/json");
        HttpExchange later = post(discoveredExchangeUri, "2001:0db8:0:0:0:0:0:44", EXPECTED_USERNAME, WRONG_SECRET, Map.of("X-Forwarded-For", "192.0.2.201"), "application/json");
        limitedResponses.add(sixth);
        limitedResponses.add(later);
        assertTrue(limitedResponses.stream().allMatch(response -> response.status() == status), "Sixth or later attempt was not limited");
        assertEquals(sixth.body(), later.body(), "Generic 429 body changed between attempts");
        assertEquals(
                verificationsBeforeLimitedRequests,
                verifier.actualVerifications(),
                "A limited attempt reached credential verification");

        clock.advance(Duration.ofMinutes(14).plusSeconds(59));
        HttpExchange stillLimited = post(discoveredExchangeUri, "2001:db8::44", EXPECTED_USERNAME, WRONG_SECRET, Map.of(), "application/json");
        limitedResponses.add(stillLimited);
        assertEquals(status, stillLimited.status(), "Limiter opened before the oldest failure left the window");
        clock.advance(Duration.ofSeconds(2));
        HttpExchange afterWindow = post(discoveredExchangeUri, "2001:db8::44", EXPECTED_USERNAME, WRONG_SECRET, Map.of(), "application/json");
        assertEquals(401, afterWindow.status(), "Limiter did not reopen after the oldest failure left the rolling window");
    }

    void assertRetryAfter(int status, String header) {
        for (HttpExchange limited : limitedResponses) {
            assertEquals(status, limited.status(), "Retry-After appeared on a non-429 response");
            String value = limited.headers().getFirst(header);
            assertNotNull(value, "Retry-After is absent");
            long seconds = Long.parseLong(value);
            assertTrue(seconds > 0 && seconds <= 900, "Retry-After is outside the remaining rolling window");
            JsonNode problem = json(limited.body());
            assertEquals(
                    Set.of("type", "title", "status"),
                    fieldNames(problem),
                    "429 is not generic RFC 9457");
            assertEquals(
                    "urn:magrathea-git:problem:login-rate-limited",
                    problem.path("type").asText(),
                    "Generic 429 uses an unsafe or unstable problem type");
            assertFalse(problem.has("detail"), "Generic 429 contains detail");
        }
        assertEquals("900", limitedResponses.getFirst().headers().getFirst(header), "Initial Retry-After is not the exact remaining delay");
    }

    void assertReopenAndForwardingDidNotPartition() {
        assertEquals(429, limitedResponses.getFirst().status(), "Store reopen reset the canonical pair");
        assertEquals(429, limitedResponses.get(1).status(), "Forwarded-address change partitioned the pair");
    }

    void authenticatePairAfterFourFailures(String remoteAddress, String username) {
        assertEquals(
                401,
                post(discoveredExchangeUri, "2001:db8::44", "LOCAL.ADMIN", WRONG_SECRET, Map.of(), "application/json").status(),
                "Case-distinct isolation fixture was not rejected generically");
        assertEquals(
                401,
                post(discoveredExchangeUri, "2001:db8::45", EXPECTED_USERNAME, WRONG_SECRET, Map.of(), "application/json").status(),
                "Address-distinct isolation fixture was not rejected generically");
        for (int failure = 0; failure < 4; failure++) {
            HttpExchange rejected = post(discoveredExchangeUri, remoteAddress, username, WRONG_SECRET, Map.of(), "application/json");
            assertEquals(401, rejected.status(), "One of four pre-success failures was not accepted into the allowance");
        }
        pairSuccess = post(discoveredExchangeUri, remoteAddress, username, VALID_SECRET, Map.of(), "application/json");
    }

    void assertSuccessClearsOnlyPair(String remoteAddress, String username) throws SQLException {
        assertEquals(200, pairSuccess.status(), "Valid credential before the limit did not authenticate");
        assertEquals(0L, failureCount(remoteAddress, username), "Success did not clear its exact pair");
        assertEquals(1L, failureCount("2001:db8::44", "LOCAL.ADMIN"), "Success cleared a case-distinct pair");
        assertEquals(1L, failureCount("2001:db8::45", EXPECTED_USERNAME), "Success cleared a direct-address-distinct pair");
        reopenRepository();
        assertEquals(0L, failureCount(remoteAddress, username), "Pair clearing was not durable across reopen");
        HttpExchange afterReopen = post(discoveredExchangeUri, remoteAddress, username, WRONG_SECRET, Map.of(), "application/json");
        assertEquals(401, afterReopen.status(), "Cleared pair did not regain its first-failure allowance");
    }

    void assertInboundSecretsNotCopied() throws IOException {
        assertNoSecretExposure();
        for (HttpExchange exchange : exchanges) {
            JsonNode body = json(exchange.body());
            assertFalse(body.has("secret"), "A response represents an inbound secret member");
        }
    }

    void assertNoSessionState(String sessionType) {
        assertEquals("HttpSession", sessionType, "Session boundary wording changed");
        for (HttpExchange exchange : exchanges) {
            assertTrue(exchange.headers().get(HttpHeaders.SET_COOKIE) == null, "Exchange created a cookie");
            assertFalse(exchange.body().toLowerCase().contains("refresh_token"), "Exchange created a refresh token");
        }
    }

    void assertNoOAuthEndpoints() {
        List<RouteProbe> denied = List.of(
                new RouteProbe("POST", "/oauth/token", "{}"),
                new RouteProbe("GET", "/oauth/authorize", null),
                new RouteProbe("GET", "/login", null),
                new RouteProbe("GET", "/login/oauth2/code/local", null),
                new RouteProbe("GET", "/.well-known/openid-configuration", null),
                new RouteProbe("POST", "/local-admin/initialize", "{}"),
                new RouteProbe("POST", "/api/local-admin/initialize", "{}"),
                new RouteProbe("POST", "/register", "{}"),
                new RouteProbe("POST", "/api/register", "{}"),
                new RouteProbe("GET", "/unrelated-review-probe", null),
                new RouteProbe("GET", LocalCredentialExchangeHttpAdapter.EXCHANGE_PATH, null),
                new RouteProbe("POST", LocalCredentialExchangeHttpAdapter.DISCOVERY_PATH, "{}"));
        ProductionSurface surface = productionSurface(denied);
        for (HttpExchange response : surface.denied()) {
            assertEquals(401, response.status(), "A non-bootstrap route was admitted at " + response.uri());
            assertEquals(
                    "Bearer",
                    response.headers().getFirst(HttpHeaders.WWW_AUTHENTICATE),
                    "A denied production route lacked a bearer challenge at " + response.uri());
            assertTrue(response.body().isEmpty(), "A denied route exposed an application response");
            assertTrue(
                    response.headers().getFirst(HttpHeaders.LOCATION) == null,
                    "A denied route redirected to an alternate login surface");
        }

        HttpExchange exactExchange = surface.exactExchange();
        assertEquals(401, exactExchange.status(), "The exact discovered POST route was not delegated");
        assertEquals(
                "urn:magrathea-git:problem:authentication-failed",
                json(exactExchange.body()).path("type").asText(),
                "The production security surface intercepted the exact credential-exchange route");
        assertFalse(exactExchange.body().contains(WRONG_SECRET), "Production exchange disclosed a rejected secret");
    }

    @Override
    public void close() throws IOException {
        closeProductionComponents();
        if (dataDirectory != null && Files.exists(dataDirectory)) {
            try (var paths = Files.walk(dataDirectory)) {
                paths.sorted((left, right) -> right.compareTo(left)).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException failure) {
                        throw new IllegalStateException(failure);
                    }
                });
            }
        }
    }

    private void assembleProductionPath() {
        sqliteRepository = new SqliteLocalCredentialExchangeRepository(dataDirectory, 2, 32);
        repository = new ObservedRepository(sqliteRepository);
        productionVerifier = new Argon2idLocalCredentialVerifier(2, 32);
        verifier = new ObservedVerifier(productionVerifier);
        signingKeyStore = new InstallationSigningKeyStore(dataDirectory);
        tokenIssuer = new Es256LocalAccessTokenIssuer(installationId, signingKeyStore, 1, 8);
        rebuildAdapter();
    }

    private void rebuildAdapter() {
        ExchangeLocalCredentialUseCase useCase = new LocalCredentialExchangeService(
                repository, verifier, tokenIssuer, clock);
        httpAdapter = new LocalCredentialExchangeHttpAdapter(useCase, publicOrigin);
    }

    private void reopenRepository() {
        sqliteRepository.close();
        sqliteRepository = new SqliteLocalCredentialExchangeRepository(dataDirectory, 2, 32);
        repository = new ObservedRepository(sqliteRepository);
        rebuildAdapter();
    }

    private HttpExchange runtimeGet(String path) {
        try (URLClassLoader bootstrapLoader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader())) {
            Class<?> applicationType = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            return runRuntimeGet(application, path);
        } catch (ReflectiveOperationException | IOException failure) {
            throw new IllegalStateException("Production bootstrap classes are unavailable", failure);
        }
    }

    private HttpExchange runRuntimeGet(SpringApplication application, String path) {
        configureProductionApplication(application);
        try (ConfigurableApplicationContext context = application.run()) {
            Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
            assertNotNull(port, "The reactive runtime did not publish its local server port");
            assertNotNull(
                    context.getBean(ExchangeLocalCredentialUseCase.class),
                    "Bootstrap did not assemble the credential-exchange use case");
            URI requestUri = URI.create("http://127.0.0.1:" + port + path);
            HttpResponse<String> response = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(requestUri).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            HttpHeaders headers = new HttpHeaders();
            response.headers().map().forEach(headers::put);
            HttpExchange exchange = new HttpExchange(
                    requestUri, response.statusCode(), headers, response.body());
            exchanges.add(exchange);
            return exchange;
        } catch (IOException failure) {
            throw new IllegalStateException("Real WebFlux discovery request failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Real WebFlux discovery request was interrupted", failure);
        }
    }

    private ProductionSurface productionSurface(List<RouteProbe> deniedProbes) {
        try (URLClassLoader bootstrapLoader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader())) {
            Class<?> applicationType = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            configureProductionApplication(application);
            try (ConfigurableApplicationContext context = application.run()) {
                Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
                assertNotNull(port, "The reactive runtime did not publish its local server port");
                List<HttpExchange> denied = deniedProbes.stream()
                        .map(probe -> runtimeExchange(port, probe))
                        .toList();
                String body = "{\"username\":\"missing.admin\",\"secret\":\""
                        + WRONG_SECRET
                        + "\"}";
                HttpExchange exact = runtimeExchange(
                        port,
                        new RouteProbe(
                                "POST",
                                LocalCredentialExchangeHttpAdapter.EXCHANGE_PATH,
                                body));
                return new ProductionSurface(denied, exact);
            }
        } catch (ReflectiveOperationException | IOException failure) {
            throw new IllegalStateException("Production security surface is unavailable", failure);
        }
    }

    private HttpExchange runtimeExchange(int port, RouteProbe probe) {
        URI uri = URI.create("http://127.0.0.1:" + port + probe.path());
        HttpRequest.BodyPublisher publisher = probe.body() == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(probe.body(), StandardCharsets.UTF_8);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .method(probe.method(), publisher);
        if (probe.body() != null) {
            request.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        }
        try {
            HttpResponse<String> response = HttpClient.newHttpClient().send(
                    request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            HttpHeaders headers = new HttpHeaders();
            response.headers().map().forEach(headers::put);
            HttpExchange exchange = new HttpExchange(
                    uri, response.statusCode(), headers, response.body());
            exchanges.add(exchange);
            return exchange;
        } catch (IOException failure) {
            throw new IllegalStateException("Production route probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Production route probe was interrupted", failure);
        }
    }

    private void configureProductionApplication(SpringApplication application) {
        application.setDefaultProperties(Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry("magrathea.local-authentication.public-origin", publicOrigin.toASCIIString()),
                Map.entry("magrathea.local-authentication.data-directory", dataDirectory.toString()),
                Map.entry("magrathea.local-authentication.installation-id", installationId.toString()),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "16"),
                Map.entry("magrathea.local-authentication.credential-verification.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.credential-verification.queue-cap", "16"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "8")));
    }

    private static URL bootstrapClassesUrl() throws java.net.MalformedURLException {
        Path root = Path.of("").toAbsolutePath().normalize();
        if (!Files.isDirectory(root.resolve("bootstrap-application"))) {
            root = root.getParent();
        }
        return root.resolve("bootstrap-application/target/classes").toUri().toURL();
    }

    private HttpExchange post(
            URI target,
            String remoteAddress,
            String username,
            String secret,
            Map<String, String> headers,
            String mediaType) {
        rejectedSecrets.add(secret.equals(VALID_SECRET) ? WRONG_SECRET : secret);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("secret", secret);
        WebTestClient.RequestBodySpec request = client(remoteAddress)
                .post()
                .uri(target)
                .contentType(MediaType.parseMediaType(mediaType));
        headers.forEach(request::header);
        return capture(target, request.bodyValue(body).exchange().expectBody().returnResult());
    }

    private WebTestClient client(String remoteAddress) {
        WebHandler routes = RouterFunctions.toWebHandler(httpAdapter.routes());
        InetSocketAddress peer;
        try {
            peer = new InetSocketAddress(InetAddress.getByName(remoteAddress), 44321);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Invalid acceptance peer address", failure);
        }
        WebHandler directPeer = exchange -> routes.handle(exchange.mutate()
                .request(new ServerHttpRequestDecorator(exchange.getRequest()) {
                    @Override
                    public InetSocketAddress getRemoteAddress() {
                        return peer;
                    }
                })
                .build());
        return WebTestClient.bindToWebHandler(directPeer).configureClient().build();
    }

    private HttpExchange capture(URI uri, EntityExchangeResult<byte[]> result) {
        String body = new String(
                Optional.ofNullable(result.getResponseBody()).orElseGet(() -> new byte[0]),
                StandardCharsets.UTF_8);
        HttpExchange captured = new HttpExchange(
                uri,
                result.getStatus().value(),
                new HttpHeaders(result.getResponseHeaders()),
                body);
        exchanges.add(captured);
        return captured;
    }

    private void assertSecureSigningStorage() {
        Path material = signingKeyStore.materialPath();
        assertFalse(Files.isSymbolicLink(material), "Signing material is a symlink");
        try {
            assertEquals(OWNER_FILE_PERMISSIONS, Files.getPosixFilePermissions(material), "Signing material is not owner-only");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
        InstallationSigningKeyStore reopened = new InstallationSigningKeyStore(dataDirectory);
        assertEquals(signingKeyStore.material().kid(), reopened.material().kid(), "Stored key version was not stable");
        assertTrue(
                Arrays.equals(signingKeyStore.material().publicKey().getEncoded(), reopened.material().publicKey().getEncoded()),
                "Stored P-256 public key changed on reopen");
        assertEquals(256, reopened.material().publicKey().getParams().getCurve().getField().getFieldSize(), "Signing key is not P-256");
        assertCompetingKeyInitialization();
        assertSigningMaterialTamperIsRefused(material);

        Path symlinkDirectory = null;
        try {
            symlinkDirectory = Files.createTempDirectory("req-auth-002-key-symlink-");
            Files.setPosixFilePermissions(symlinkDirectory, OWNER_DIRECTORY_PERMISSIONS);
            Files.createSymbolicLink(
                    symlinkDirectory.resolve(InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME),
                    material);
            try {
                new InstallationSigningKeyStore(symlinkDirectory);
                throw new AssertionError("A symlinked signing-material file was accepted");
            } catch (LocalAdministratorInfrastructureException expectedRefusal) {
                // Production storage follows no signing-material symlink.
            }
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } finally {
            if (symlinkDirectory != null) {
                try (var paths = listIfPresent(symlinkDirectory)) {
                    paths.sorted((left, right) -> right.compareTo(left)).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException failure) {
                            throw new IllegalStateException(failure);
                        }
                    });
                }
            }
        }
    }

    private void assertCompetingKeyInitialization() {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("req-auth-002-key-race-");
            Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS);
            CyclicBarrier start = new CyclicBarrier(2);
            InstallationSigningKeyStore first;
            InstallationSigningKeyStore second;
            Path target = directory;
            try (var constructors = Executors.newVirtualThreadPerTaskExecutor()) {
                Future<InstallationSigningKeyStore> firstStore = constructors.submit(() -> {
                    await(start, "First key-store constructor did not rendezvous");
                    return new InstallationSigningKeyStore(target);
                });
                Future<InstallationSigningKeyStore> secondStore = constructors.submit(() -> {
                    await(start, "Second key-store constructor did not rendezvous");
                    return new InstallationSigningKeyStore(target);
                });
                first = completed(firstStore);
                second = completed(secondStore);
            }
            assertEquals(
                    first.material().kid(),
                    second.material().kid(),
                    "Competing key initialization activated different key versions");
            assertTrue(
                    Arrays.equals(
                            first.material().publicKey().getEncoded(),
                            second.material().publicKey().getEncoded()),
                    "Competing key initialization activated different public keys");
            try (var paths = Files.list(directory)) {
                assertEquals(
                        List.of(InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME),
                        paths.map(path -> path.getFileName().toString()).sorted().toList(),
                        "Competing key initialization left multiple or temporary material files");
            }
        } catch (Exception failure) {
            throw new IllegalStateException("Competing key initialization evidence failed", failure);
        } finally {
            deleteTree(directory);
        }
    }

    private void assertSigningMaterialTamperIsRefused(Path validMaterial) {
        Path mismatchDirectory = null;
        Path wrongCurveDirectory = null;
        Path tamperedDirectory = null;
        try {
            KeyPairGenerator p256 = KeyPairGenerator.getInstance("EC");
            p256.initialize(new ECGenParameterSpec("secp256r1"));
            KeyPair unrelatedP256 = p256.generateKeyPair();
            mismatchDirectory = signingFixtureDirectory("req-auth-002-key-mismatch-");
            writeSigningFixture(
                    mismatchDirectory,
                    signingKeyStore.material().kid(),
                    signingKeyStore.material().privateKey(),
                    (ECPublicKey) unrelatedP256.getPublic());
            assertSigningStoreRefused(
                    mismatchDirectory,
                    "A non-corresponding P-256 public key was accepted");

            KeyPairGenerator p384 = KeyPairGenerator.getInstance("EC");
            p384.initialize(new ECGenParameterSpec("secp384r1"));
            KeyPair wrongCurve = p384.generateKeyPair();
            wrongCurveDirectory = signingFixtureDirectory("req-auth-002-key-wrong-curve-");
            writeSigningFixture(
                    wrongCurveDirectory,
                    signingKeyStore.material().kid(),
                    (ECPrivateKey) wrongCurve.getPrivate(),
                    (ECPublicKey) wrongCurve.getPublic());
            assertSigningStoreRefused(
                    wrongCurveDirectory,
                    "A non-P-256 signing key was accepted");

            tamperedDirectory = signingFixtureDirectory("req-auth-002-key-tamper-");
            byte[] tampered = Files.readAllBytes(validMaterial);
            tampered[tampered.length - 1] ^= 1;
            Path tamperedMaterial = tamperedDirectory.resolve(
                    InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME);
            Files.write(tamperedMaterial, tampered);
            Files.setPosixFilePermissions(tamperedMaterial, OWNER_FILE_PERMISSIONS);
            Arrays.fill(tampered, (byte) 0);
            assertSigningStoreRefused(
                    tamperedDirectory,
                    "Tampered signing material was accepted");
        } catch (java.security.GeneralSecurityException | IOException failure) {
            throw new IllegalStateException("Signing-material validation evidence failed", failure);
        } finally {
            deleteTree(mismatchDirectory);
            deleteTree(wrongCurveDirectory);
            deleteTree(tamperedDirectory);
        }
    }

    private static Path signingFixtureDirectory(String prefix) throws IOException {
        Path directory = Files.createTempDirectory(prefix);
        Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS);
        return directory;
    }

    private static void writeSigningFixture(
            Path directory,
            String kid,
            ECPrivateKey privateKey,
            ECPublicKey publicKey) throws IOException {
        byte[] privateBytes = privateKey.getEncoded();
        byte[] publicBytes = publicKey.getEncoded();
        Path material = directory.resolve(InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME);
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeInt(1);
            output.writeUTF(kid);
            output.writeInt(privateBytes.length);
            output.write(privateBytes);
            output.writeInt(publicBytes.length);
            output.write(publicBytes);
            output.flush();
            Files.write(material, bytes.toByteArray());
            Files.setPosixFilePermissions(material, OWNER_FILE_PERMISSIONS);
        } finally {
            Arrays.fill(privateBytes, (byte) 0);
            Arrays.fill(publicBytes, (byte) 0);
        }
    }

    private static void assertSigningStoreRefused(Path directory, String message) {
        try {
            new InstallationSigningKeyStore(directory);
            throw new AssertionError(message);
        } catch (LocalAdministratorInfrastructureException expectedRefusal) {
            // Production key loading failed closed.
        }
    }

    private static void await(CyclicBarrier barrier, String message) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(message, failure);
        } catch (BrokenBarrierException | TimeoutException failure) {
            throw new IllegalStateException(message, failure);
        }
    }

    private static void deleteTree(Path directory) {
        if (directory == null) {
            return;
        }
        try (var paths = listIfPresent(directory)) {
            paths.sorted((left, right) -> right.compareTo(left)).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException failure) {
                    throw new IllegalStateException(failure);
                }
            });
        }
    }

    private long failureCount(String remoteAddress, String username) throws SQLException {
        String canonical = new works.magrathea.git.identity.access.domain.DirectRemoteIpAddress(remoteAddress).canonicalKey();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath());
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT COUNT(*) FROM local_login_failure
                        WHERE direct_remote_ip = ? AND username = ? COLLATE BINARY
                        """)) {
            statement.setString(1, canonical);
            statement.setString(2, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new AssertionError("Limiter count query returned no row");
                }
                return result.getLong(1);
            }
        }
    }

    private Path databasePath() {
        return dataDirectory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME);
    }

    private static void assertExactPhc(String credential) {
        Matcher matcher = EXACT_PHC.matcher(credential);
        assertTrue(matcher.matches(), "Credential does not use the exact Argon2id v19 PHC profile");
        assertEquals(16, Base64.getDecoder().decode(matcher.group(1)).length, "Argon2id salt length changed");
        assertEquals(32, Base64.getDecoder().decode(matcher.group(2)).length, "Argon2id output length changed");
    }

    private static JsonNode json(String body) {
        try {
            return body.isEmpty() ? JSON.createObjectNode() : JSON.readTree(body);
        } catch (RuntimeException failure) {
            throw new AssertionError("HTTP body is not JSON", failure);
        }
    }

    private static Set<String> fieldNames(JsonNode object) {
        return Set.copyOf(object.propertyNames());
    }

    private static int decodedBase64UrlLength(String value) {
        return Base64.getUrlDecoder().decode(value).length;
    }

    private static int occurrences(String text, String needle) {
        int count = 0;
        for (int at = text.indexOf(needle); at >= 0; at = text.indexOf(needle, at + needle.length())) {
            count++;
        }
        return count;
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int index = 0; index <= haystack.length - needle.length; index++) {
            for (int offset = 0; offset < needle.length; offset++) {
                if (haystack[index + offset] != needle[offset]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static java.util.stream.Stream<Path> listIfPresent(Path directory) {
        try {
            if (!Files.exists(directory)) {
                return java.util.stream.Stream.empty();
            }
            return Files.walk(directory);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private void closeProductionComponents() {
        if (sqliteRepository != null) {
            sqliteRepository.close();
            sqliteRepository = null;
        }
        if (productionVerifier != null) {
            productionVerifier.close();
            productionVerifier = null;
        }
        if (tokenIssuer != null) {
            tokenIssuer.close();
            tokenIssuer = null;
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertNotNull(Object value, String message) {
        assertTrue(value != null, message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private record RouteProbe(String method, String path, String body) {
    }

    private record ProductionSurface(
            List<HttpExchange> denied, HttpExchange exactExchange) {
    }

    private record HttpExchange(URI uri, int status, HttpHeaders headers, String body) {
        String mediaType() {
            MediaType contentType = headers.getContentType();
            return contentType == null ? null : contentType.toString();
        }
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> instant;

        private MutableClock(Instant initial) {
            instant = new AtomicReference<>(initial);
        }

        void advance(Duration duration) {
            instant.updateAndGet(current -> current.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) {
                throw new IllegalArgumentException("Acceptance clock is fixed to UTC");
            }
            return this;
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }

    private static final class ObservedVerifier implements LocalCredentialVerificationPort {
        private final LocalCredentialVerificationPort delegate;
        private final AtomicInteger actual = new AtomicInteger();
        private final AtomicInteger dummy = new AtomicInteger();
        private final List<String> actualThreads =
                Collections.synchronizedList(new ArrayList<>());
        private final List<String> dummyThreads =
                Collections.synchronizedList(new ArrayList<>());
        private final AtomicReference<CyclicBarrier> verificationCheck =
                new AtomicReference<>();

        private ObservedVerifier(LocalCredentialVerificationPort delegate) {
            this.delegate = delegate;
        }

        @Override
        public Mono<Boolean> verify(char[] presentedSecret, String credentialPhc) {
            return delegate.verify(presentedSecret, credentialPhc).doOnNext(ignored -> {
                actual.incrementAndGet();
                actualThreads.add(Thread.currentThread().getName());
                awaitVerificationCheck();
            });
        }

        @Override
        public Mono<Boolean> verifyAgainstDummyCredential(char[] presentedSecret) {
            return delegate.verifyAgainstDummyCredential(presentedSecret).doOnNext(ignored -> {
                dummy.incrementAndGet();
                dummyThreads.add(Thread.currentThread().getName());
            });
        }

        void releaseTwoActualVerificationsTogether() {
            if (!verificationCheck.compareAndSet(null, new CyclicBarrier(2))) {
                throw new IllegalStateException("A verification check is already active");
            }
        }

        private void awaitVerificationCheck() {
            CyclicBarrier check = verificationCheck.get();
            if (check == null) {
                return;
            }
            try {
                check.await(10, TimeUnit.SECONDS);
                verificationCheck.compareAndSet(check, null);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Concurrent verification was interrupted", failure);
            } catch (BrokenBarrierException | TimeoutException failure) {
                throw new IllegalStateException("Concurrent verification did not rendezvous", failure);
            }
        }

        int actualVerifications() {
            return actual.get();
        }

        int dummyVerifications() {
            return dummy.get();
        }

        List<String> actualThreads() {
            return List.copyOf(actualThreads);
        }

        List<String> dummyThreads() {
            return List.copyOf(dummyThreads);
        }
    }

    private static final class ObservedRepository implements LocalCredentialExchangeRepository {
        private final LocalCredentialExchangeRepository delegate;
        private final List<String> lookupThreads =
                Collections.synchronizedList(new ArrayList<>());

        private ObservedRepository(LocalCredentialExchangeRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Mono<Optional<LocalCredentialRecord>> findByExactUsername(String username) {
            return delegate.findByExactUsername(username)
                    .doOnNext(ignored -> lookupThreads.add(Thread.currentThread().getName()));
        }

        @Override
        public Mono<LocalLoginRollingLimiter.AttemptDecision> decisionAt(
                LocalLoginAttemptKey key, Instant attemptAt) {
            return delegate.decisionAt(key, attemptAt);
        }

        @Override
        public Mono<LocalLoginRollingLimiter.AttemptDecision> registerFailure(
                LocalLoginAttemptKey key, Instant failureAt) {
            return delegate.registerFailure(key, failureAt);
        }

        @Override
        public Mono<Void> clearFailures(LocalLoginAttemptKey key) {
            return delegate.clearFailures(key);
        }

        List<String> lookupThreads() {
            return List.copyOf(lookupThreads);
        }
    }
}
