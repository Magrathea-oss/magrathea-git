package works.magrathea.git.acceptance;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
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
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.server.SecurityWebFilterChain;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialHasher;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;

/** Production-surface acceptance harness for complete REQ-AUTH-003 bearer admission. */
final class LocalBearerAdmissionAcceptanceHarness implements AutoCloseable {

    private static final UUID EXPECTED_INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    private static final UUID EXPECTED_PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final URI PUBLIC_ORIGIN = URI.create("https://git.example.test");
    private static final String USERNAME = "local.admin";
    private static final String TOKEN_TYPE = "magrathea-local-access+jwt";
    private static final String AUTHORIZATION_BEARER = "the Authorization Bearer header";
    private static final String QUERY_CARRIER = "the \"access_token\" query parameter";
    private static final String COOKIE_CARRIER = "the \"access_token\" cookie";
    private static final String ADMITTED = "admitted for current authorization";
    private static final String REJECTED = "rejected before principal admission";
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private Path dataDirectory;
    private UUID installationId;
    private UUID principalId;
    private InstallationSigningKeyStore signingKeyStore;
    private Es256LocalAccessTokenIssuer tokenIssuer;
    private URLClassLoader bootstrapLoader;
    private ConfigurableApplicationContext context;
    private int port;
    private int requestCount;
    private HttpExchange anonymousDiscovery;
    private HttpExchange credentialResponse;
    private List<HttpExchange> credentialResponses = List.of();
    private String presentedCredential;
    private String presentedCarrier;
    private SignedJWT presentedToken;
    private String expectedOutcome;
    private String repositoryDetailPath;
    private HttpExchange anonymousRepositoryDetail;
    private HttpExchange admittedRepositoryDetail;

    void configureLocalInstallation(String mode, String installation) throws IOException {
        assertEquals("LOCAL", mode, "The exact authentication mode changed");
        installationId = UUID.fromString(installation);
        assertEquals(EXPECTED_INSTALLATION_ID, installationId, "The installation identity changed");
        dataDirectory = Files.createTempDirectory("req-auth-003-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
    }

    void installImmutableAdministrator(String administratorPrincipal) {
        requireDataDirectory();
        principalId = UUID.fromString(administratorPrincipal);
        assertEquals(EXPECTED_PRINCIPAL_ID, principalId, "The immutable administrator changed");

        char[] fixtureSecret = "req-auth-003-installation-fixture".toCharArray();
        String credentialPhc;
        try (Argon2idLocalCredentialHasher hasher = new Argon2idLocalCredentialHasher(1, 2)) {
            credentialPhc = hasher.hash(fixtureSecret).block(Duration.ofSeconds(15));
        } finally {
            Arrays.fill(fixtureSecret, '\0');
        }
        assertNotNull(credentialPhc, "The production credential hasher returned no PHC");

        LocalAdministratorRecord administrator =
                new LocalAdministratorRecord(principalId, USERNAME, credentialPhc);
        try (SqliteLocalAdministratorRepository repository =
                new SqliteLocalAdministratorRepository(dataDirectory, 1, 4)) {
            LocalAdministratorRecord stored =
                    repository.initialize(administrator).block(Duration.ofSeconds(10));
            assertEquals(administrator, stored, "The real installation repository changed the administrator");
        }
    }

    void requireExactHeaderAndTrustedSignatureProfile(
            String headerMemberSet, String keyIdWording, String tokenType) {
        assertEquals("{alg,typ,kid}", headerMemberSet,
                "The exact local access-token header member set changed");
        assertEquals("kid", keyIdWording, "The key-version header wording changed");
        assertEquals(TOKEN_TYPE, tokenType, "The exact local token type changed");
        requireDataDirectory();
        signingKeyStore = new InstallationSigningKeyStore(dataDirectory);
        tokenIssuer = new Es256LocalAccessTokenIssuer(installationId, signingKeyStore, 1, 4);
        assertTrue(
                signingKeyStore.material().kid().length() >= 22,
                "The production key store did not provide an opaque current key version");
    }

    void requireExactClaimProfile(String claimMemberSet) {
        assertEquals("{iss,sub,aud,iat,nbf,exp,jti}", claimMemberSet,
                "The exact local access-token claim member set changed");
        assertNotNull(principalId, "The immutable administrator was not installed");
    }

    void requireCanonicalTokenIdProfile(String tokenId, int minimumBytes) {
        assertEquals("jti", tokenId, "The token identifier claim changed");
        assertEquals(16, minimumBytes, "The minimum canonical token identifier size changed");
        String canonicalFixture = fixtureJti();
        byte[] decoded = Base64.getUrlDecoder().decode(canonicalFixture);
        assertTrue(!canonicalFixture.contains("="),
                "The acceptance token identifier fixture is padded");
        assertEquals(canonicalFixture, Base64.getUrlEncoder().withoutPadding().encodeToString(decoded),
                "The acceptance token identifier fixture is not canonical base64url");
        assertTrue(decoded.length >= minimumBytes,
                "The acceptance token identifier fixture is shorter than the profile minimum");
    }

    void requireTimeAndGrantProfile(
            String issuedAt,
            String notBefore,
            int futureSkewSeconds,
            String equalNotBefore,
            String equalIssuedAt,
            String expiresAt,
            int lifetimeMinutes,
            String lifetimeStart) {
        assertEquals("iat", issuedAt, "The issued-at claim changed");
        assertEquals("nbf", notBefore, "The not-before claim changed");
        assertEquals(30, futureSkewSeconds, "The configured future skew changed");
        assertEquals("nbf", equalNotBefore, "The equality claim changed");
        assertEquals("iat", equalIssuedAt, "The equality source claim changed");
        assertEquals("exp", expiresAt, "The expiry claim changed");
        assertEquals(15, lifetimeMinutes, "The exact local token lifetime changed");
        assertEquals("iat", lifetimeStart, "The lifetime source claim changed");
    }

    void assertNoPriorPersistentSecurityContext(String mode) {
        assertEquals("LOCAL", mode, "The security-context mode changed");
        assertEquals(0, requestCount, "A request ran before the stateless boundary precondition");
        assertTrue(context == null, "A production context existed before the first request");
    }

    void assertAnonymousDiscovery(String path, String queryParameter, String cookieName) {
        assertEquals("/api", path, "The production API root changed");
        assertEquals("access_token", queryParameter, "The forbidden query carrier changed");
        assertEquals("access_token", cookieName, "The forbidden cookie carrier changed");
        startProductionRuntime();
        assertClassAbsent("org.springframework.web.servlet.DispatcherServlet");
        assertClassAbsent("jakarta.servlet.Servlet");

        anonymousDiscovery = get(path, request -> request);
        assertEquals(200, anonymousDiscovery.status(), "REQ-AUTH-002 anonymous discovery regressed");
        assertStartsWith(
                "application/hal+json",
                anonymousDiscovery.contentType(),
                "REQ-AUTH-002 anonymous discovery media type regressed");
        assertTrue(
                anonymousDiscovery.body().contains("urn:magrathea-git:rel:local-credential-exchange"),
                "REQ-AUTH-002 discovery relation disappeared");
        assertTrue(
                anonymousDiscovery.header(HttpHeaders.WWW_AUTHENTICATE) == null,
                "Anonymous REQ-AUTH-002 discovery unexpectedly invoked bearer admission");
    }

    void presentCredential(String path, String credential, String carrier) {
        assertEquals("/api", path, "The credential-bearing API root changed");
        assertNotNull(anonymousDiscovery, "Anonymous discovery was not established first");
        presentedCredential = credential;
        presentedCarrier = carrier;

        List<TokenFixture> fixtures = tokenFixtures(credential);
        List<HttpExchange> responses = new ArrayList<>();
        for (TokenFixture fixture : fixtures) {
            SignedJWT verified = verifyRealTokenFixture(fixture);
            if (presentedToken == null) {
                presentedToken = verified;
            }
            responses.add(switch (carrier) {
                case AUTHORIZATION_BEARER -> get(path, request -> request.header(
                        HttpHeaders.AUTHORIZATION, "Bearer " + fixture.compactToken()));
                case QUERY_CARRIER -> get(
                        path + "?access_token=" + fixture.compactToken(), request -> request);
                case COOKIE_CARRIER -> get(path, request -> request.header(
                        HttpHeaders.COOKIE, "access_token=" + fixture.compactToken()));
                default -> throw new IllegalArgumentException(
                        "Unsupported REQ-AUTH-003 carrier: " + carrier);
            });
        }
        credentialResponses = List.copyOf(responses);
        credentialResponse = credentialResponses.getFirst();
    }

    void assertLocalBearerAdmissionInvoked() {
        assertNotNull(credentialResponse, "The credential-bearing production request did not complete");
        boolean unchangedAnonymousDiscovery =
                credentialResponse.status() == anonymousDiscovery.status()
                        && Objects.equals(credentialResponse.contentType(), anonymousDiscovery.contentType())
                        && Objects.equals(credentialResponse.body(), anonymousDiscovery.body())
                        && credentialResponse.header(HttpHeaders.WWW_AUTHENTICATE) == null;
        boolean resourceServerClasspathPresent = classPresent(
                "org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken");
        if (!resourceServerClasspathPresent && unchangedAnonymousDiscovery) {
            throw new UnsupportedOperationException(
                    "REQ-AUTH-003 production LOCAL bearer-admission capability is absent: the"
                            + " OAuth2 Resource Server bearer runtime is not present and credential-bearing"
                            + " GET /api remained anonymous REQ-AUTH-002 discovery");
        }
        boolean currentValidAuthorizationBearer =
                AUTHORIZATION_BEARER.equals(presentedCarrier)
                        && "a current valid access token".equals(presentedCredential);
        assertTrue(
                currentValidAuthorizationBearer || !unchangedAnonymousDiscovery,
                "Credential presentation still followed anonymous discovery instead of protected admission");
    }

    void assertOutcome(String outcome) {
        expectedOutcome = outcome;
        switch (outcome) {
            case ADMITTED -> {
                assertEquals(200, credentialResponse.status(),
                        "A current valid bearer did not reach the API handler");
                assertEquals(anonymousDiscovery.contentType(), credentialResponse.contentType(),
                        "Bearer admission changed the API representation type");
                assertEquals(anonymousDiscovery.body(), credentialResponse.body(),
                        "Bearer admission exposed a fake principal representation");
                assertTrue(credentialResponse.header(HttpHeaders.WWW_AUTHENTICATE) == null,
                        "An admitted bearer received an authentication challenge");
            }
            case REJECTED -> credentialResponses.forEach(response -> assertEquals(
                    401,
                    response.status(),
                    "An invalid or forbidden-carrier token reached principal admission"));
            default -> throw new IllegalArgumentException("Unsupported REQ-AUTH-003 outcome: " + outcome);
        }
    }

    void assertPrincipalResolutionBoundary(String immutablePrincipal) {
        assertEquals(EXPECTED_PRINCIPAL_ID, UUID.fromString(immutablePrincipal),
                "The principal-resolution target changed");
        if (ADMITTED.equals(expectedOutcome)) {
            try {
                assertEquals(
                        immutablePrincipal,
                        presentedToken.getJWTClaimsSet().getSubject(),
                        "The admitted bearer did not identify the immutable administrator");
                removeActiveLoginBinding();
                HttpExchange withoutDurablePrincipal = get("/api", request -> request.header(
                        HttpHeaders.AUTHORIZATION, "Bearer " + presentedToken.serialize()));
                assertGenericBearerRejection(
                        withoutDurablePrincipal,
                        "A bearer was admitted without the durable active administrator");
            } catch (java.text.ParseException failure) {
                throw new IllegalStateException("The verified JWT claims became unreadable", failure);
            }
        } else {
            assertEquals(401, credentialResponse.status(),
                    "A rejected bearer was resolved as a current principal");
        }
    }

    void assertRejectedChallenge(int status, String headerName) {
        assertEquals(401, status, "The generic rejection status changed");
        assertEquals(HttpHeaders.WWW_AUTHENTICATE, headerName,
                "The bearer challenge header changed");
        if (REJECTED.equals(expectedOutcome)) {
            credentialResponses.forEach(response -> {
                assertEquals(status, response.status(), "The rejected request did not fail closed");
                assertEquals("Bearer", response.header(headerName),
                        "The rejected request lacked the generic Bearer challenge");
                assertGenericBearerRejection(
                        response, "The rejected request was not a generic bearer failure");
            });
        }
    }

    void assertNoAlternateAuthenticationState(String sessionType) {
        assertEquals("HttpSession", sessionType, "The forbidden session type changed");
        credentialResponses.forEach(response -> {
            assertTrue(
                    response.header(HttpHeaders.SET_COOKIE) == null,
                    "The credential-bearing response created an authentication cookie");
            assertTrue(
                    !response.body().toLowerCase(java.util.Locale.ROOT).contains("refresh_token"),
                    "The credential-bearing response created a refresh token");
        });
        if (QUERY_CARRIER.equals(presentedCarrier) || COOKIE_CARRIER.equals(presentedCarrier)) {
            assertEquals(401, credentialResponse.status(), "A forbidden bearer carrier was accepted");
        }
        HttpExchange afterCredential = get("/api", request -> request);
        assertEquals(anonymousDiscovery.status(), afterCredential.status(),
                "A prior bearer request created server-side authentication state");
        assertEquals(anonymousDiscovery.body(), afterCredential.body(),
                "A prior bearer request changed later anonymous discovery");
    }

    // ---------------------------------------------------------------------
    // REQ-AUTH-006: repository-detail route exposure through the real security
    // filter chain and the real NamespaceCatalogRestHandler RouterFunction.
    // ---------------------------------------------------------------------

    void probeAnonymousRepositoryDetail(String path) {
        repositoryDetailPath = path;
        startProductionRuntime();
        anonymousRepositoryDetail = get(path, request -> request);
    }

    void assertAnonymousRepositoryDetailRequiresAuthentication() {
        assertNotNull(anonymousRepositoryDetail,
                "The anonymous repository-detail probe did not complete");
        assertEquals(401, anonymousRepositoryDetail.status(),
                "The repository-detail route was not protected by authentication");
        assertEquals("Bearer",
                anonymousRepositoryDetail.header(HttpHeaders.WWW_AUTHENTICATE),
                "The repository-detail route lacked the generic bearer challenge");
    }

    void probeAdmittedRepositoryDetail() {
        requireRepositoryDetailPath();
        assertNotNull(anonymousRepositoryDetail,
                "The repository-detail route was not probed anonymously first");
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(1);
        String token = productionToken(issuedAt).compactToken();
        admittedRepositoryDetail = get(repositoryDetailPath, request -> request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    void assertRepositoryDetailAuthenticatedAndExposed() {
        assertNotNull(admittedRepositoryDetail,
                "The admitted repository-detail probe did not complete");
        int status = admittedRepositoryDetail.status();
        assertTrue(status != 403,
                "The repository-detail route fell to the deny-all 403 boundary");
        assertTrue(status != 401,
                "The repository-detail route was not admitted for a current valid bearer");
        assertEquals(404, status,
                "An absent repository should reach the repository handler and return"
                        + " the concealed 404, not the deny-all boundary");
    }

    private void requireRepositoryDetailPath() {
        assertNotNull(repositoryDetailPath,
                "The repository-detail route path was not configured");
    }

    @Override
    public void close() throws Exception {
        Exception closeFailure = null;
        try {
            if (context != null) {
                context.close();
            }
        } catch (Exception failure) {
            closeFailure = failure;
        }
        try {
            if (bootstrapLoader != null) {
                bootstrapLoader.close();
            }
        } catch (Exception failure) {
            closeFailure = preserve(closeFailure, failure);
        }
        try {
            if (tokenIssuer != null) {
                tokenIssuer.close();
            }
        } catch (Exception failure) {
            closeFailure = preserve(closeFailure, failure);
        }
        try {
            deleteRecursively(dataDirectory);
        } catch (Exception failure) {
            closeFailure = preserve(closeFailure, failure);
        }
        if (closeFailure != null) {
            throw closeFailure;
        }
    }

    private List<TokenFixture> tokenFixtures(String credential) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(1);
        return switch (credential) {
            case "a current valid access token", "a valid access token" ->
                List.of(productionToken(now));
            case "an access token expired beyond the configured 30-second skew" -> List.of(
                    signedToken(now.minusSeconds(961), Duration.ofMinutes(15), Variation.EXPIRED));
            case "a token with a different issuer, another or additional installation audience,"
                    + " or a different or malformed administrator subject" -> List.of(
                            signedToken(now, Duration.ofMinutes(15), Variation.WRONG_ISSUER),
                            signedToken(now, Duration.ofMinutes(15), Variation.WRONG_AUDIENCE),
                            signedToken(now, Duration.ofMinutes(15), Variation.EXTRA_AUDIENCE),
                            signedToken(now, Duration.ofMinutes(15), Variation.WRONG_SUBJECT),
                            signedToken(now, Duration.ofMinutes(15), Variation.MALFORMED_SUBJECT));
            case "a token whose type is not \"magrathea-local-access+jwt\"" -> List.of(
                    signedToken(now, Duration.ofMinutes(15), Variation.WRONG_TYPE));
            case "a token with an untrusted signature, a non-current or unknown \"kid\", or ES384"
                    + " as an unconfigured algorithm" -> List.of(
                            signedToken(now, Duration.ofMinutes(15), Variation.UNTRUSTED_KEY),
                            signedToken(now, Duration.ofMinutes(15), Variation.WRONG_SIGNATURE),
                            signedToken(now, Duration.ofMinutes(15), Variation.UNKNOWN_KID),
                            signedToken(now, Duration.ofMinutes(15), Variation.WRONG_ALGORITHM));
            case "a token missing any member of the exact required claim set" -> List.of(
                    Variation.OMIT_ISS,
                    Variation.OMIT_SUB,
                    Variation.OMIT_AUD,
                    Variation.OMIT_IAT,
                    Variation.OMIT_NBF,
                    Variation.OMIT_EXP,
                    Variation.OMIT_JTI)
                    .stream()
                    .map(variation -> signedToken(now, Duration.ofMinutes(15), variation))
                    .toList();
            case "a token whose \"jti\" is malformed base64url or canonically decodes to fewer"
                    + " than 16 bytes" -> List.of(
                            signedToken(now, Duration.ofMinutes(15), Variation.INVALID_JTI),
                            signedToken(now, Duration.ofMinutes(15), Variation.SHORT_JTI));
            case "a token whose \"iat\" or \"nbf\" exceeds the 30-second future skew, whose"
                    + " \"nbf\" differs from \"iat\", or whose lifetime is not exactly 15"
                    + " minutes" -> List.of(
                            signedToken(
                                    now.plusSeconds(32),
                                    Duration.ofMinutes(15),
                                    Variation.FUTURE_TIME),
                            signedToken(
                                    now,
                                    Duration.ofMinutes(15),
                                    Variation.NOT_BEFORE_MISMATCH),
                            signedToken(
                                    now,
                                    Duration.ofMinutes(14),
                                    Variation.INVALID_LIFETIME));
            case "a token carrying a role, permission, or scope grant" -> List.of(
                    Variation.ROLE_GRANT,
                    Variation.PERMISSION_GRANT,
                    Variation.SCOPE_GRANT)
                    .stream()
                    .map(variation -> signedToken(now, Duration.ofMinutes(15), variation))
                    .toList();
            case "a token containing an arbitrary extra header member or claim member" -> List.of(
                    signedToken(now, Duration.ofMinutes(15), Variation.EXTRA_HEADER),
                    signedToken(now, Duration.ofMinutes(15), Variation.EXTRA_CLAIM));
            default -> throw new IllegalArgumentException(
                    "Unsupported REQ-AUTH-003 credential fixture: " + credential);
        };
    }

    private TokenFixture productionToken(Instant issuedAt) {
        assertNotNull(tokenIssuer, "The production token issuer was not assembled");
        String compact = tokenIssuer.issue(principalId, issuedAt).block(Duration.ofSeconds(10));
        assertNotNull(compact, "The production token issuer returned no token");
        return new TokenFixture(
                compact, signingKeyStore.material().publicKey(), JWSAlgorithm.ES256);
    }

    private TokenFixture signedToken(Instant issuedAt, Duration lifetime, Variation variation) {
        InstallationSigningKeyStore.SigningMaterial current = signingKeyStore.material();
        InstallationSigningKeyStore.SigningMaterial foreign = untrustedSigningMaterial();
        ECPrivateKey signingKey = current.privateKey();
        ECPublicKey verificationKey = current.publicKey();
        String headerKid = current.kid();
        JWSAlgorithm algorithm = JWSAlgorithm.ES256;
        if (variation == Variation.UNTRUSTED_KEY) {
            signingKey = foreign.privateKey();
            verificationKey = foreign.publicKey();
            headerKid = foreign.kid();
        } else if (variation == Variation.WRONG_SIGNATURE) {
            signingKey = foreign.privateKey();
            verificationKey = foreign.publicKey();
        } else if (variation == Variation.UNKNOWN_KID) {
            headerKid = foreign.kid();
        } else if (variation == Variation.WRONG_ALGORITHM) {
            KeyPair p384 = p384KeyPair();
            signingKey = (ECPrivateKey) p384.getPrivate();
            verificationKey = (ECPublicKey) p384.getPublic();
            algorithm = JWSAlgorithm.ES384;
        }

        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder();
        if (variation != Variation.OMIT_ISS) {
            claims.issuer(variation == Variation.WRONG_ISSUER
                    ? "urn:magrathea-git:installation:00000000-0000-0000-0000-000000000003"
                    : installationIssuer());
        }
        if (variation != Variation.OMIT_SUB) {
            claims.subject(switch (variation) {
                case WRONG_SUBJECT -> "00000000-0000-0000-0000-000000000004";
                case MALFORMED_SUBJECT -> "not-a-uuid";
                default -> principalId.toString();
            });
        }
        if (variation != Variation.OMIT_AUD) {
            if (variation == Variation.EXTRA_AUDIENCE) {
                claims.audience(List.of(
                        installationAudience(),
                        "urn:magrathea-git:api:00000000-0000-0000-0000-000000000002"));
            } else {
                claims.audience(variation == Variation.WRONG_AUDIENCE
                        ? "urn:magrathea-git:api:00000000-0000-0000-0000-000000000002"
                        : installationAudience());
            }
        }
        if (variation != Variation.OMIT_IAT) {
            claims.issueTime(Date.from(issuedAt));
        }
        if (variation != Variation.OMIT_NBF) {
            Instant notBefore = variation == Variation.NOT_BEFORE_MISMATCH
                    ? issuedAt.plusSeconds(1)
                    : issuedAt;
            claims.notBeforeTime(Date.from(notBefore));
        }
        if (variation != Variation.OMIT_EXP) {
            claims.expirationTime(Date.from(issuedAt.plus(lifetime)));
        }
        if (variation != Variation.OMIT_JTI) {
            claims.jwtID(switch (variation) {
                case SHORT_JTI -> "AQID";
                case INVALID_JTI -> "not+base64url";
                default -> fixtureJti();
            });
        }
        switch (variation) {
            case ROLE_GRANT -> claims.claim("roles", List.of("ADMIN"));
            case PERMISSION_GRANT -> claims.claim("permissions", List.of("repository:write"));
            case SCOPE_GRANT -> claims.claim("scope", "repository:write");
            case EXTRA_CLAIM -> claims.claim("entitlements", List.of("administrator"));
            default -> {
            }
        }

        String type = variation == Variation.WRONG_TYPE ? "JWT" : TOKEN_TYPE;
        JWSHeader.Builder header = new JWSHeader.Builder(algorithm)
                .type(new JOSEObjectType(type))
                .keyID(headerKid);
        if (variation == Variation.EXTRA_HEADER) {
            header.contentType("JWT");
        }
        SignedJWT token = new SignedJWT(header.build(), claims.build());
        try {
            token.sign(new ECDSASigner(signingKey));
            return new TokenFixture(token.serialize(), verificationKey, algorithm);
        } catch (JOSEException failure) {
            throw new IllegalStateException("A real signed acceptance token could not be created", failure);
        }
    }

    private InstallationSigningKeyStore.SigningMaterial untrustedSigningMaterial() {
        Path untrustedDirectory = dataDirectory.resolve("untrusted-key");
        try {
            if (Files.notExists(untrustedDirectory)) {
                Files.createDirectory(untrustedDirectory);
                Files.setPosixFilePermissions(untrustedDirectory, OWNER_DIRECTORY_PERMISSIONS);
            }
        } catch (IOException failure) {
            throw new IllegalStateException("The untrusted-key fixture could not be created", failure);
        }
        return new InstallationSigningKeyStore(untrustedDirectory).material();
    }

    private static KeyPair p384KeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp384r1"));
            return generator.generateKeyPair();
        } catch (java.security.GeneralSecurityException failure) {
            throw new IllegalStateException("A real P-384 acceptance key could not be generated", failure);
        }
    }

    private static String fixtureJti() {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("req-auth-003-jti".getBytes(StandardCharsets.US_ASCII));
    }

    private SignedJWT verifyRealTokenFixture(TokenFixture fixture) {
        try {
            SignedJWT token = SignedJWT.parse(fixture.compactToken());
            assertEquals(fixture.algorithm(), token.getHeader().getAlgorithm(),
                    "An acceptance token did not retain its real JWS algorithm");
            assertEquals(3, fixture.compactToken().split("\\.", -1).length,
                    "An acceptance token was not compact JWS serialization");
            assertTrue(token.verify(new ECDSAVerifier(fixture.signingPublicKey())),
                    "An acceptance token did not verify under its actual signing key");
            return token;
        } catch (java.text.ParseException | JOSEException failure) {
            throw new IllegalStateException("A real signed acceptance token was invalid", failure);
        }
    }

    private void removeActiveLoginBinding() {
        Path database = dataDirectory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.prepareStatement(
                        "DELETE FROM local_login WHERE principal_id = ?")) {
            statement.setString(1, principalId.toString());
            assertEquals(1, statement.executeUpdate(),
                    "The durable administrator login binding was not active");
        } catch (SQLException failure) {
            throw new IllegalStateException(
                    "The durable principal-resolution probe could not update SQLite", failure);
        }
    }

    private static void assertGenericBearerRejection(HttpExchange response, String message) {
        assertEquals(401, response.status(), message);
        assertStartsWith("application/problem+json", response.contentType(), message);
        assertEquals("Bearer", response.header(HttpHeaders.WWW_AUTHENTICATE), message);
        assertEquals(
                "{\"type\":\"urn:magrathea-git:problem:authentication-failed\","
                        + "\"title\":\"Unauthorized\",\"status\":401}",
                response.body(),
                message);
        assertTrue(response.header(HttpHeaders.SET_COOKIE) == null, message);
    }

    private void startProductionRuntime() {
        try {
            bootstrapLoader = new URLClassLoader(
                    new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader());
            Class<?> applicationType = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            application.setRegisterShutdownHook(false);
            application.setDefaultProperties(productionProperties());
            context = application.run();
            Integer runtimePort = context.getEnvironment().getProperty("local.server.port", Integer.class);
            assertNotNull(runtimePort, "The production WebFlux runtime did not publish its port");
            port = runtimePort;
            Map<String, SecurityWebFilterChain> securityChains =
                    context.getBeansOfType(SecurityWebFilterChain.class);
            assertEquals(1, securityChains.size(),
                    "The production LOCAL security chain was not assembled exactly once: "
                            + securityChains.keySet());
        } catch (ReflectiveOperationException | IOException failure) {
            throw new IllegalStateException("The production WebFlux runtime is unavailable", failure);
        }
    }

    private Map<String, Object> productionProperties() {
        return Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry("magrathea.local-authentication.public-origin", PUBLIC_ORIGIN.toASCIIString()),
                Map.entry("magrathea.local-authentication.data-directory", dataDirectory.toString()),
                Map.entry("magrathea.local-authentication.installation-id", installationId.toString()),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "8"),
                Map.entry("magrathea.local-authentication.credential-verification.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.credential-verification.queue-cap", "8"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "4"),
                Map.entry("magrathea.local-authentication.token-validation.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.token-validation.queue-cap", "8"));
    }

    private HttpExchange get(
            String pathAndQuery,
            java.util.function.UnaryOperator<HttpRequest.Builder> customize) {
        URI uri = URI.create("http://127.0.0.1:" + port + pathAndQuery);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).GET();
        try {
            HttpResponse<String> response = httpClient.send(
                    customize.apply(request).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            requestCount++;
            return new HttpExchange(uri, response.statusCode(), response.headers(), response.body());
        } catch (IOException failure) {
            throw new IllegalStateException("A real production WebFlux GET failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A real production WebFlux GET was interrupted", failure);
        }
    }

    private boolean classPresent(String className) {
        try {
            Class.forName(className, false, bootstrapLoader);
            return true;
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }

    private void assertClassAbsent(String className) {
        assertTrue(!classPresent(className), "Forbidden MVC/Servlet class is present: " + className);
    }

    private String installationIssuer() {
        return "urn:magrathea-git:installation:" + installationId;
    }

    private String installationAudience() {
        return "urn:magrathea-git:api:" + installationId;
    }

    private void requireDataDirectory() {
        assertNotNull(dataDirectory, "The LOCAL installation data directory was not configured");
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

    private enum Variation {
        EXPIRED,
        WRONG_AUDIENCE,
        EXTRA_AUDIENCE,
        WRONG_TYPE,
        WRONG_ISSUER,
        UNTRUSTED_KEY,
        WRONG_SIGNATURE,
        UNKNOWN_KID,
        WRONG_ALGORITHM,
        WRONG_SUBJECT,
        MALFORMED_SUBJECT,
        OMIT_ISS,
        OMIT_SUB,
        OMIT_AUD,
        OMIT_IAT,
        OMIT_NBF,
        OMIT_EXP,
        OMIT_JTI,
        SHORT_JTI,
        INVALID_JTI,
        FUTURE_TIME,
        NOT_BEFORE_MISMATCH,
        INVALID_LIFETIME,
        ROLE_GRANT,
        PERMISSION_GRANT,
        SCOPE_GRANT,
        EXTRA_CLAIM,
        EXTRA_HEADER
    }

    private record TokenFixture(
            String compactToken,
            ECPublicKey signingPublicKey,
            JWSAlgorithm algorithm) {
    }

    private record HttpExchange(
            URI uri,
            int status,
            java.net.http.HttpHeaders headers,
            String body) {
        String header(String name) {
            return headers.firstValue(name).orElse(null);
        }

        String contentType() {
            return header(HttpHeaders.CONTENT_TYPE);
        }
    }
}
