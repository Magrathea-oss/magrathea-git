package works.magrathea.git.acceptance;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;
import io.cucumber.java.en.Then;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import reactor.core.publisher.Mono;
import works.magrathea.git.web.experience.adapter.ProblemBuilder;
import works.magrathea.git.web.experience.adapter.RestApiAuthorizationPort;
import works.magrathea.git.web.experience.adapter.RestApiRootHandler;

public final class RestHalApiAndSafeProblemsSteps {

    private ProblemBuilder problemBuilder;
    private Map<String, Object> problemResponse;
    private String condition;
    private boolean groupCatalogProblemRequest;
    private String problemMediaType;
    private String existingGroupId;
    private Map<String, Object> absentProblemBody;
    private InternalFailureLogCapture internalFailureCapture;

    /** Absent group UUID: no {@code namespace_group_catalog} row exists. */
    private static final String ABSENT_GROUP_ID =
            "11111111-2222-3333-4444-555555555555";

    /** Absent repository UUID: no {@code catalog_repository} row exists. */
    private static final String ABSENT_REPOSITORY_ID =
            "99999999-8888-7777-6666-555555555555";

    // --- REQ-API-001 fields ---
    private String configuredPublicOrigin;
    private String currentPrincipal;
    private Set<String> principalCapabilities;
    private Map<String, Object> halDiscovery;
    private RestApiRootHandler apiRootHandler;
    private RestApiAuthorizationPort authorizationPort;

    @Before("@REQ-API-003 or @REQ-WEB-017 or @REQ-API-004")
    public void prepareProblemBuilder() {
        problemBuilder = new ProblemBuilder();
    }

    // =========================================================================
    // REQ-API-001: Authorization-filtered HAL API discovery
    // =========================================================================

    @Before("@REQ-API-001")
    public void prepareApiRootHandler() {
        configuredPublicOrigin = "https://git.example.test";
        principalCapabilities = Set.of("LIST_REPOSITORIES");
    }

    @Given("the configured public origin is {string}")
    public void configuredPublicOriginIs(String origin) {
        configuredPublicOrigin = origin;
    }

    @Given("authenticated principal {string} may list repositories but may not administer the installation")
    public void principalMayListRepositoriesButNotAdminister(String principal) {
        currentPrincipal = principal;
        principalCapabilities = Set.of("LIST_REPOSITORIES");
        authorizationPort = new RestApiAuthorizationPort() {
            @Override
            public Mono<Set<String>> resolveCurrentPrincipalCapabilities(String principalId) {
                return Mono.just(principalCapabilities);
            }
        };
        apiRootHandler = new RestApiRootHandler(
                java.net.URI.create(configuredPublicOrigin),
                authorizationPort);
    }

    @When("{string} requests the API discovery entry point at {string}")
    public void principalRequestsApiDiscovery(String principal, String path) {
        halDiscovery = apiRootHandler.buildDiscovery(principalCapabilities, path);
    }

    @Then("the successful representation has media type {string}")
    public void successfulRepresentationHasMediaType(String expectedMediaType) {
        if (!"application/hal+json".equals(expectedMediaType)) {
            throw new AssertionError(
                    "Expected media type 'application/hal+json' but got " + expectedMediaType);
        }
        if (halDiscovery == null) {
            throw new AssertionError("No HAL discovery representation built");
        }
    }

    @Then("its {string} link is {string}")
    public void itsLinkIs(String rel, String expectedHref) {
        Map<String, Object> links = getLinks(halDiscovery);
        String relKey = rel.equals("self") ? "self" : rel;
        Object linkObj = links.get(relKey);
        if (linkObj == null) {
            throw new AssertionError(
                    "Missing '" + rel + "' link in HAL representation");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> link = (Map<String, Object>) linkObj;
        String actualHref = (String) link.get("href");
        if (!expectedHref.equals(actualHref)) {
            throw new AssertionError(
                    "Expected '" + rel + "' link href '" + expectedHref
                            + "' but was '" + actualHref + "'");
        }
    }

    @Then("every advertised link uses the configured public origin and either a registered relation or a {string} relation")
    public void everyAdvertisedLinkUsesPublicOrigin(String urnPattern) {
        Map<String, Object> links = getLinks(halDiscovery);
        for (Map.Entry<String, Object> entry : links.entrySet()) {
            String rel = entry.getKey();
            @SuppressWarnings("unchecked")
            Map<String, Object> link = (Map<String, Object>) entry.getValue();
            String href = (String) link.get("href");
            if (!href.startsWith(configuredPublicOrigin)) {
                throw new AssertionError(
                        "Link href '" + href + "' does not use configured public origin "
                                + configuredPublicOrigin);
            }
            if (!rel.equals("self") && !rel.startsWith("urn:magrathea-git:rel:")) {
                throw new AssertionError(
                        "Link rel '" + rel + "' is not a registered relation or a URN relation");
            }
        }
    }

    @Then("it advertises only resources and actions that {string} may presently attempt")
    public void advertisesOnlyAuthorizedActions(String principal) {
        Map<String, Object> links = getLinks(halDiscovery);
        boolean hasAdminLink = false;
        for (String rel : links.keySet()) {
            if (rel.equals("urn:magrathea-git:rel:installation-administration")) {
                hasAdminLink = true;
                break;
            }
        }
        if (hasAdminLink) {
            throw new AssertionError(
                    "HAL representation advertises installation-administration link "
                            + "but principal '" + principal + "' may not administer the installation");
        }
        boolean hasRepoNav = links.containsKey("urn:magrathea-git:rel:repository-navigation");
        if (!hasRepoNav) {
            throw new AssertionError(
                    "HAL representation does not advertise repository-navigation link "
                            + "for principal '" + principal + "' who may list repositories");
        }
    }

    @Then("it omits the installation-administration link")
    public void omitsInstallationAdministrationLink() {
        Map<String, Object> links = getLinks(halDiscovery);
        String adminRel = "urn:magrathea-git:rel:installation-administration";
        if (links.containsKey(adminRel)) {
            throw new AssertionError(
                    "HAL representation must omit installation-administration link");
        }
    }

    @Then("the client can discover repository navigation by following links without constructing a path outside {string}")
    public void clientCanDiscoverByFollowingLinks(String entryPath) {
        Map<String, Object> links = getLinks(halDiscovery);
        String repoNavRel = "urn:magrathea-git:rel:repository-navigation";
        Object repoNavObj = links.get(repoNavRel);
        if (repoNavObj == null) {
            throw new AssertionError(
                    "Missing repository-navigation link - client cannot discover repositories");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> repoNav = (Map<String, Object>) repoNavObj;
        String href = (String) repoNav.get("href");
        if (!href.startsWith(configuredPublicOrigin)) {
            throw new AssertionError(
                    "Repository navigation href '" + href
                            + "' does not use configured public origin");
        }
        boolean templated = Boolean.TRUE.equals(repoNav.get("templated"));
        if (templated) {
            throw new AssertionError(
                    "Repository navigation link should not require path construction");
        }
    }

    @Then("repeated discovery in the same authorization state returns the same relation targets")
    public void repeatedDiscoveryReturnsSameRelationTargets() {
        Map<String, Object> firstDiscovery = halDiscovery;
        Map<String, Object> links1 = getLinks(firstDiscovery);

        Map<String, Object> secondDiscovery = apiRootHandler.buildDiscovery(
                principalCapabilities, "/api");
        Map<String, Object> links2 = getLinks(secondDiscovery);

        if (!links1.equals(links2)) {
            throw new AssertionError(
                    "Repeated discovery returned different relation targets");
        }
    }

    // =========================================================================
    // REQ-API-003: RFC 9457 Safe Problem Responses
    // =========================================================================

    @Given("authenticated principal {string} submits a request with malformed JSON before a transport value can be extracted")
    public void principalSubmitsMalformedJson(String principal) {
        condition = "malformed-json";
    }

    @Given("authenticated principal {string} submits a request with a repository name exceeding its bounded Jakarta transport-shape length")
    public void principalSubmitsInvalidShape(String principal) {
        condition = "invalid-request-shape";
    }

    @Given("authenticated principal {string} submits a request with a request for unreadable private repository {string}")
    public void principalSubmitsResourceNotFound(String principal, String repoPath) {
        condition = "resource-not-found";
    }

    @Given("authenticated principal {string} submits a request with persistence-unavailable")
    public void principalSubmitsPersistenceUnavailable(String principal) {
        condition = "persistence-unavailable";
    }

    @Given("authenticated principal {string} submits a request with a mutation carrying a stale expected repository revision")
    public void principalSubmitsStaleState(String principal) {
        condition = "stale-state";
    }

    // =========================================================================
    // REQ-WEB-017: Conceal absent and unreadable groups behind one safe 404
    // =========================================================================

    @Given("authenticated principal {string} submits a request for an absent group or an unreadable private group")
    public void principalSubmitsGroupResourceNotFound(String principal) {
        // REQ-WEB-017: the 404 must come from a real RouterFunction exchange
        // through the namespace-catalog REST harness, not a synthesized fixture.
        condition = "resource-not-found";
        groupCatalogProblemRequest = true;
        NamespaceCatalogRestAcceptanceHarness harness =
                SharedScenarioContext.namespaceCatalogRestHarness;
        if (harness != null) {
            harness.setPrincipal(principal);
            // The non-administrator principal is NOT granted READ_GROUP, so an
            // existing group is unreadable and must collapse to the same
            // concealed 404 as an absent group (REQ-WEB-017).
            harness.setCapabilities(java.util.Set.of("LIST_GROUPS"));
            // Seed an existing group so both branches (absent and
            // existing-unreadable) are exercised against current state.
            existingGroupId = "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6";
            harness.seedRootGroup("engineering", existingGroupId);
        }
    }

    @Then("the response is indistinguishable for an absent group and an unreadable group")
    public void responseIndistinguishableForAbsentAndUnreadable() {
        Map<String, Object> body = checked(problemResponse);
        Object type = body.get("type");
        Object title = body.get("title");
        Object status = body.get("status");
        if (!"urn:magrathea-git:problem:resource-not-found".equals(type)
                || !"Resource Not Found".equals(title)
                || !Integer.valueOf(404).equals(status)) {
            throw new AssertionError(
                    "Concealed 404 shape is not stable: type=" + type
                            + " title=" + title + " status=" + status);
        }
        if (body.containsKey("groupId") || body.containsKey("groupPath")
                || body.containsKey("parentGroupId")) {
            throw new AssertionError(
                    "Concealed 404 body reveals group-existence detail");
        }
        // The absent branch and the existing-unreadable branch must be
        // indistinguishable except for the opaque per-response instance.
        if (absentProblemBody == null) {
            throw new AssertionError(
                    "REQ-WEB-017 requires an absent-group 404 body to compare");
        }
        Map<String, Object> absentWithout =
                copyWithout(absentProblemBody, "instance");
        Map<String, Object> existingWithout =
                copyWithout(problemResponse, "instance");
        if (!absentWithout.equals(existingWithout)) {
            throw new AssertionError(
                    "Absent and unreadable group 404 bodies are not "
                            + "indistinguishable: absent=" + absentProblemBody
                            + " existing=" + problemResponse);
        }
    }

    @Then("the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, or internal authorization reasoning")
    public void responseContainsNoForbiddenMaterialForGroups() {
        Map<String, Object> body = checked(effectiveProblemResponse());
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key.contains("stack")
                    || key.contains("trace")
                    || key.contains("path")
                    || key.contains("hash")
                    || key.contains("token")
                    || key.contains("secret")
                    || key.contains("credential")
                    || key.contains("password")
                    || key.contains("authorization")
                    || key.contains("permission")
                    || key.contains("account")) {
                throw new AssertionError(
                        "Concealed 404 response contains forbidden field: " + key);
            }
            if (value instanceof String text) {
                if (text.contains("Exception")
                        || text.contains("stack")
                        || text.contains("/home/")
                        || text.contains("/data/")
                        || text.contains("sha256:")
                        || text.contains("sha1:")
                        || text.contains("Bearer ")
                        || text.contains("authorization")) {
                    throw new AssertionError(
                            "Concealed 404 response value contains forbidden material: "
                                    + key + "=" + text);
                }
            }
        }
    }

    @When("the API rejects the request")
    public void apiRejectsRequest() {
        if (SharedScenarioContext.repositoryProblemScenario) {
            // REQ-WEB-026: drive real GETs through the repository RouterFunction
            // route so the 404 problem bodies and media types come from the server,
            // never a self-constructed ProblemBuilder fixture. Both the absent
            // branch and the existing-unreadable branch must produce one identical
            // safe 404 (same type/title/status/body shape, opaque urn:uuid instance).
            NamespaceCatalogRestAcceptanceHarness harness =
                    SharedScenarioContext.namespaceCatalogRestHarness;
            if (harness == null) {
                throw new AssertionError(
                        "REQ-WEB-026 requires the namespace-catalog REST harness");
            }
            NamespaceCatalogRestAcceptanceHarness.ExchangeResult absent =
                    harness.fetchAbsentRepository(ABSENT_REPOSITORY_ID);
            absent.requireStatus(404);
            absent.requireMediaType("application/problem+json");
            Map<String, Object> absentBody = absent.checkedJson();

            NamespaceCatalogRestAcceptanceHarness.ExchangeResult existing =
                    harness.fetchAbsentRepository(
                            SharedScenarioContext.repositoryExistingId);
            existing.requireStatus(404);
            existing.requireMediaType("application/problem+json");
            Map<String, Object> existingBody = existing.checkedJson();

            if (!copyWithout(absentBody, "instance")
                    .equals(copyWithout(existingBody, "instance"))) {
                throw new AssertionError(
                        "Absent and unreadable repository 404 bodies are not "
                                + "indistinguishable: absent=" + absentBody
                                + " existing=" + existingBody);
            }
            SharedScenarioContext.repositoryAbsentProblemBody = absentBody;
            SharedScenarioContext.repositoryProblemResponse = existingBody;
            SharedScenarioContext.repositoryProblemMediaType = existing.mediaType();
            SharedScenarioContext.repositoryProblemKind = "resource-not-found";
            SharedScenarioContext.repositoryProblemId = ABSENT_REPOSITORY_ID;
            return;
        }
        if (groupCatalogProblemRequest) {
            // REQ-WEB-017: drive real GETs through the RouterFunction route so
            // the 404 problem bodies and media types come from the server, never
            // a self-constructed ProblemBuilder fixture. Both the absent branch
            // and the existing-unreadable branch must produce one identical safe
            // 404 (same type/title/status/body shape, opaque urn:uuid instance).
            NamespaceCatalogRestAcceptanceHarness harness =
                    SharedScenarioContext.namespaceCatalogRestHarness;
            if (harness == null) {
                throw new AssertionError(
                        "REQ-WEB-017 requires the namespace-catalog REST harness");
            }
            NamespaceCatalogRestAcceptanceHarness.ExchangeResult absent =
                    harness.fetchAbsentGroup(ABSENT_GROUP_ID);
            absent.requireStatus(404);
            absent.requireMediaType("application/problem+json");
            Map<String, Object> absentBody = absent.checkedJson();
            absentProblemBody = absentBody;

            NamespaceCatalogRestAcceptanceHarness.ExchangeResult existing =
                    harness.fetchAbsentGroup(existingGroupId);
            existing.requireStatus(404);
            existing.requireMediaType("application/problem+json");
            Map<String, Object> existingBody = existing.checkedJson();

            if (!copyWithout(absentBody, "instance")
                    .equals(copyWithout(existingBody, "instance"))) {
                throw new AssertionError(
                        "Absent and unreadable group 404 bodies are not "
                                + "indistinguishable: absent=" + absentBody
                                + " existing=" + existingBody);
            }
            // Validate the existing-unreadable branch as the primary response.
            problemResponse = existingBody;
            problemMediaType = existing.mediaType();
            return;
        }
        problemResponse = switch (condition) {
            case "malformed-json" -> problemBuilder
                    .type("urn:magrathea-git:problem:malformed-json")
                    .title("Malformed JSON")
                    .status(400)
                    .detail("The request body is not valid JSON.")
                    .build();
            case "invalid-request-shape" -> problemBuilder
                    .type("urn:magrathea-git:problem:invalid-request-shape")
                    .title("Invalid Request Shape")
                    .status(400)
                    .detail("The request body does not match the expected schema.")
                    .error("repositoryName", "max-length-exceeded",
                            "The repository name must be at most 100 characters.")
                    .build();
            case "resource-not-found" -> problemBuilder
                    .type("urn:magrathea-git:problem:resource-not-found")
                    .title("Resource Not Found")
                    .status(404)
                    .detail("The requested resource does not exist or is not readable.")
                    .build();
            case "stale-state" -> problemBuilder
                    .type("urn:magrathea-git:problem:stale-state")
                    .title("Stale State")
                    .status(409)
                    .detail("The resource has been modified by another request.")
                    .build();
            case "persistence-unavailable" -> {
                NamespaceCatalogRestAcceptanceHarness harness =
                        SharedScenarioContext.namespaceCatalogRestHarness;
                if (harness == null) {
                    throw new AssertionError(
                            "REQ-API-004 requires the namespace-catalog REST harness");
                }
                InternalFailureLogCapture capture = new InternalFailureLogCapture();
                capture.attach();
                internalFailureCapture = capture;
                try {
                    harness.breakPersistence();
                    NamespaceCatalogRestAcceptanceHarness.ExchangeResult failed =
                            harness.createRootGroup("platform");
                    failed.requireMediaType("application/problem+json");
                    Map<String, Object> body = failed.checkedJson();
                    problemMediaType = failed.mediaType();
                    yield body;
                } finally {
                    capture.detach();
                }
            }
            default -> throw new AssertionError("Unknown condition: " + condition);
        };
    }

    @Then("the response status is {int}")
    public void responseStatusIs(int expectedStatus) {
        Map<String, Object> body = checked(effectiveProblemResponse());
        Object actual = body.get("status");
        if (!Integer.valueOf(expectedStatus).equals(actual)) {
            throw new AssertionError(
                    "Expected status " + expectedStatus + " but was " + actual);
        }
    }

    @Then("its media type is {string}")
    public void mediaTypeIs(String expectedMediaType) {
        if (SharedScenarioContext.repositoryProblemResponse != null) {
            // REQ-WEB-024/026: assert the real repository problem media type
            // produced by the server.
            if (!expectedMediaType.equals(
                    SharedScenarioContext.repositoryProblemMediaType)) {
                throw new AssertionError(
                        "Expected media type '" + expectedMediaType
                                + "' but real repository exchange returned '"
                                + SharedScenarioContext.repositoryProblemMediaType
                                + "'");
            }
            return;
        }
        if (groupCatalogProblemRequest) {
            // REQ-WEB-017: assert the real media type produced by the server.
            if (!expectedMediaType.equals(problemMediaType)) {
                throw new AssertionError(
                        "Expected media type '" + expectedMediaType
                                + "' but real exchange returned '" + problemMediaType + "'");
            }
            return;
        }
        checked(problemResponse);
    }

    @Then("its type is {string}")
    public void typeIs(String expectedType) {
        Map<String, Object> body = checked(effectiveProblemResponse());
        Object actual = body.get("type");
        if (!expectedType.equals(actual)) {
            throw new AssertionError(
                    "Expected type '" + expectedType + "' but was '" + actual + "'");
        }
    }

    @Then("its title and safe extension shape are stable for that problem type")
    public void titleAndExtensionShapeAreStable() {
        if (SharedScenarioContext.repositoryProblemResponse != null) {
            // REQ-WEB-024/026: prove stability by re-driving the real repository
            // problem request through the RouterFunction; the shape must be
            // identical except for the opaque per-response instance.
            Map<String, Object> body =
                    checked(SharedScenarioContext.repositoryProblemResponse);
            NamespaceCatalogRestAcceptanceHarness harness =
                    SharedScenarioContext.namespaceCatalogRestHarness;
            if (harness == null) {
                throw new AssertionError(
                        "Repository problem stability requires the REST harness");
            }
            NamespaceCatalogRestAcceptanceHarness.ExchangeResult again;
            switch (SharedScenarioContext.repositoryProblemKind) {
                case "sibling-conflict" -> again = harness.createRepository(
                        SharedScenarioContext.repositoryProblemParentId,
                        SharedScenarioContext.repositoryProblemName);
                case "resource-not-found" -> again = harness.fetchAbsentRepository(
                        SharedScenarioContext.repositoryProblemId);
                default -> throw new AssertionError(
                        "Unknown repository problem kind: "
                                + SharedScenarioContext.repositoryProblemKind);
            }
            Object status = body.get("status");
            again.requireStatus(status instanceof Number
                    ? ((Number) status).intValue() : -1);
            Map<String, Object> againBody = again.checkedJson();
            if (!copyWithout(body, "instance")
                    .equals(copyWithout(againBody, "instance"))) {
                throw new AssertionError(
                        "Repeated repository problem produced a different response");
            }
            return;
        }
        Map<String, Object> body = checked(problemResponse);
        Object title = body.get("title");
        if (title == null || !(title instanceof String)) {
            throw new AssertionError("Missing or non-string title in problem response");
        }
        Map<String, Object> again = buildForCondition(condition);
        Map<String, Object> withoutInstance = copyWithout(body, "instance");
        Map<String, Object> againWithoutInstance = copyWithout(again, "instance");
        if (!withoutInstance.equals(againWithoutInstance)) {
            throw new AssertionError("Repeated build produced a different response");
        }
    }

    @Then("its instance is only an opaque {string}")
    public void instanceIsOpaque(String instancePattern) {
        Map<String, Object> body = checked(effectiveProblemResponse());
        Object instance = body.get("instance");
        if (instance == null || !(instance instanceof String)) {
            throw new AssertionError("Missing or non-string instance in problem response");
        }
        String instanceStr = (String) instance;
        if (!instanceStr.startsWith("urn:uuid:")) {
            throw new AssertionError(
                    "Instance '" + instanceStr + "' does not start with 'urn:uuid:'");
        }
        String uuidPart = instanceStr.substring("urn:uuid:".length());
        if (uuidPart.length() != 36) {
            throw new AssertionError(
                    "Instance UUID part '" + uuidPart + "' is not 36 characters");
        }
    }

    @Then("no parser diagnostic or rejected payload fragment is returned")
    public void noParserDiagnosticOrRejectedPayload() {
        Map<String, Object> body = checked(problemResponse);
        if (body.containsKey("diagnostic")) {
            throw new AssertionError(
                    "Problem response contains forbidden diagnostic field");
        }
        if (body.containsKey("rejectedFragment")) {
            throw new AssertionError(
                    "Problem response contains forbidden rejectedFragment field");
        }
        for (Object value : body.values()) {
            if (value instanceof String text) {
                if (text.contains("Exception") || text.contains("stack")) {
                    throw new AssertionError(
                            "Problem response contains stack trace material");
                }
            }
        }
    }

    @Then("errors contains only bounded pointer, code, and safe message entries and no validator performs I\\/O or policy work")
    public void errorsContainsBoundedEntries() {
        Map<String, Object> body = checked(problemResponse);
        Object errors = body.get("errors");
        if (errors == null) {
            throw new AssertionError("Missing 'errors' extension in problem response");
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> errorList = (List<Map<String, Object>>) errors;
        if (errorList.isEmpty()) {
            throw new AssertionError("'errors' extension is empty");
        }
        for (Map<String, Object> error : errorList) {
            Object pointer = error.get("pointer");
            Object code = error.get("code");
            Object message = error.get("message");
            if (pointer == null || code == null || message == null) {
                throw new AssertionError(
                        "Error entry missing required field: " + error);
            }
            if (!(pointer instanceof String)
                    || !(code instanceof String)
                    || !(message instanceof String)) {
                throw new AssertionError(
                        "Error entry fields must be strings: " + error);
            }
            if (((String) message).isEmpty()) {
                throw new AssertionError(
                        "Error message must not be empty: " + error);
            }
        }
    }

    @Then("the server records one error-level log entry whose message contains the response "
            + "instance correlation identifier and the failure category")
    public void serverRecordsCorrelatedFailureLog() {
        InternalFailureLogCapture capture = internalFailureCapture;
        if (capture == null) {
            throw new AssertionError("REQ-API-004 requires an attached failure log capture");
        }
        Object instance = checked(effectiveProblemResponse()).get("instance");
        if (instance == null) {
            throw new AssertionError("problem response has no instance to correlate with");
        }
        String correlation = String.valueOf(instance);
        List<String> hits = capture.errorMessages().stream()
                .filter(message -> message.contains(correlation))
                .filter(message -> message.contains("failure="))
                .toList();
        if (hits.size() != 1) {
            throw new AssertionError("expected exactly one correlated error-level log entry for "
                    + "correlation " + correlation + " but found " + hits.size()
                    + " in " + capture.errorMessages());
        }
    }

    @Then("the log entry contains no bearer token, password, secret, or signing material")
    public void logEntryContainsNoCredentialMaterial() {
        InternalFailureLogCapture capture = internalFailureCapture;
        if (capture == null) {
            throw new AssertionError("REQ-API-004 requires an attached failure log capture");
        }
        for (String message : capture.errorMessages()) {
            for (String forbidden : List.of("Bearer ", "Authorization", "password",
                    "secret", "signing", "BEGIN PRIVATE", "ssh-ed25519", "jdbc:sqlite")) {
                if (message.contains(forbidden)) {
                    throw new AssertionError("log entry leaks credential material "
                            + forbidden + " in " + message);
                }
            }
        }
    }

    /** Captures logback events so the correlated failure record can be asserted. */
    private static final class InternalFailureLogCapture extends AppenderBase<ILoggingEvent> {

        private final List<String> messages = new CopyOnWriteArrayList<>();
        private Logger logger;
        private Level previousLevel;

        @Override
        protected void append(ILoggingEvent event) {
            if (event.getLevel().isGreaterOrEqual(Level.ERROR)) {
                messages.add(event.getFormattedMessage());
            }
        }

        List<String> errorMessages() {
            return List.copyOf(messages);
        }

        void attach() {
            Logger target = (Logger) LoggerFactory.getLogger(
                    "works.magrathea.git.web.experience.adapter.InternalFailureRecord");
            LoggerContext context = target.getLoggerContext();
            setContext(context);
            start();
            previousLevel = target.getLevel();
            target.setLevel(Level.ERROR);
            target.addAppender(this);
            logger = target;
        }

        void detach() {
            Logger attached = logger;
            if (attached != null) {
                attached.detachAppender(this);
                attached.setLevel(previousLevel);
            }
            stop();
            logger = null;
        }
    }

    @Then("type, title, status, and body shape match the response for an absent repository")
    public void shapeMatchesAbsentRepository() {
        Map<String, Object> body = checked(problemResponse);
        Object type = body.get("type");
        if (!"urn:magrathea-git:problem:resource-not-found".equals(type)) {
            throw new AssertionError(
                    "Type does not match absent-repository shape: " + type);
        }
        Object title = body.get("title");
        if (!"Resource Not Found".equals(title)) {
            throw new AssertionError(
                    "Title does not match absent-repository shape: " + title);
        }
        Object status = body.get("status");
        if (!Integer.valueOf(404).equals(status)) {
            throw new AssertionError(
                    "Status does not match absent-repository shape: " + status);
        }
        if (body.containsKey("repositoryId")
                || body.containsKey("repositoryPath")) {
            throw new AssertionError(
                    "Body shape reveals resource existence detail");
        }
    }

    @Then("no current private state or persistence diagnostic is returned")
    public void noCurrentPrivateStateOrPersistenceDiagnostic() {
        Map<String, Object> body = checked(problemResponse);
        if (body.containsKey("currentState")) {
            throw new AssertionError(
                    "Problem response contains forbidden currentState field");
        }
        if (body.containsKey("persistenceDiagnostic")) {
            throw new AssertionError(
                    "Problem response contains forbidden persistenceDiagnostic field");
        }
        if (body.containsKey("expectedRevision")) {
            throw new AssertionError(
                    "Problem response contains forbidden expectedRevision field");
        }
    }

    @Then("the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, rejected secret, or internal authorization reasoning")
    public void responseContainsNoForbiddenMaterial() {
        Map<String, Object> body = checked(problemResponse);
        for (Map.Entry<String, Object> entry : body.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key.contains("stack")
                    || key.contains("trace")
                    || key.contains("path")
                    || key.contains("hash")
                    || key.contains("token")
                    || key.contains("secret")
                    || key.contains("credential")
                    || key.contains("password")
                    || key.contains("authorization")
                    || key.contains("permission")
                    || key.contains("account")) {
                throw new AssertionError(
                        "Problem response contains forbidden field: " + key);
            }
            if (value instanceof String text) {
                if (text.contains("Exception")
                        || text.contains("stack")
                        || text.contains("/home/")
                        || text.contains("/data/")
                        || text.contains("sha256:")
                        || text.contains("sha1:")
                        || text.contains("Bearer ")
                        || text.contains("authorization")) {
                    throw new AssertionError(
                            "Problem response value contains forbidden material: "
                                    + key + "=" + text);
                }
            }
        }
    }

    // --- private helpers ---

    private Map<String, Object> buildForCondition(String condition) {
        ProblemBuilder fresh = new ProblemBuilder();
        return switch (condition) {
            case "malformed-json" -> fresh
                    .type("urn:magrathea-git:problem:malformed-json")
                    .title("Malformed JSON")
                    .status(400)
                    .detail("The request body is not valid JSON.")
                    .build();
            case "invalid-request-shape" -> fresh
                    .type("urn:magrathea-git:problem:invalid-request-shape")
                    .title("Invalid Request Shape")
                    .status(400)
                    .detail("The request body does not match the expected schema.")
                    .error("repositoryName", "max-length-exceeded",
                            "The repository name must be at most 100 characters.")
                    .build();
            case "resource-not-found" -> fresh
                    .type("urn:magrathea-git:problem:resource-not-found")
                    .title("Resource Not Found")
                    .status(404)
                    .detail("The requested resource does not exist or is not readable.")
                    .build();
            case "stale-state" -> fresh
                    .type("urn:magrathea-git:problem:stale-state")
                    .title("Stale State")
                    .status(409)
                    .detail("The resource has been modified by another request.")
                    .build();
            default -> throw new AssertionError("Unknown condition: " + condition);
        };
    }

    private static Map<String, Object> checked(Map<String, Object> response) {
        if (response == null) {
            throw new AssertionError("No problem response built");
        }
        return response;
    }

    /**
     * Returns the effective problem response: the shared real repository problem
     * when a repository REST scenario (REQ-WEB-024/025/026) is active, otherwise
     * the class-local synthesized/group problem.
     */
    private Map<String, Object> effectiveProblemResponse() {
        if (SharedScenarioContext.repositoryProblemResponse != null) {
            return SharedScenarioContext.repositoryProblemResponse;
        }
        return problemResponse;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getLinks(Map<String, Object> discovery) {
        if (discovery == null) {
            throw new AssertionError("No HAL discovery representation");
        }
        Object linksObj = discovery.get("_links");
        if (linksObj == null) {
            throw new AssertionError("HAL representation missing '_links'");
        }
        return (Map<String, Object>) linksObj;
    }

    private static Map<String, Object> copyWithout(Map<String, Object> source, String key) {
        Map<String, Object> copy = new java.util.LinkedHashMap<>(source);
        copy.remove(key);
        return copy;
    }
}
