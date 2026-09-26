package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ProfilePreviewPort;
import works.magrathea.git.governance.repository.application.ProfilePreviewPort.ProfilePreview;
import works.magrathea.git.governance.repository.application.ConformanceReportPort;
import works.magrathea.git.governance.repository.application.ConformanceReportPort.ConformanceReport;
import works.magrathea.git.governance.repository.application.PolicyHistoryPort;
import works.magrathea.git.governance.repository.application.PolicyHistoryPort.PolicyHistory;
import works.magrathea.git.governance.repository.application.SemanticDiffPort;
import works.magrathea.git.governance.repository.application.SemanticDiffPort.UpgradeDiff;

/**
 * Builds the Policy panel preview endpoint at {@code /api/repositories/{namespace}/{name}/policy-panel/preview}.
 *
 * <p>Accepts profile family and version as query parameters, checks authorization via
 * {@link PolicyPanelAuthorizationPort}, delegates to {@link ProfilePreviewPort} to read
 * the immutable profile definition, and returns a HAL representation with preview data.
 * Adapters follow {@code extract -> delegate -> response}: this handler extracts the
 * principal identity and query parameters, delegates to the authorization and preview ports,
 * then builds the filtered HAL representation.</p>
 *
 * <p>The preview endpoint does NOT create, bind, or make the repository writable. It is a
 * read-only query of the governance profile definition.</p>
 *
 * <p><b>Status: {@code implemented-not-e2e-validated}, and not composed in the v0.1 runtime.</b>
 * ADR-0017 keeps every governance surface out of the first {@code VANILLA} release and requires the v0.1
 * SPA and API to emit no Governance or Policy link, so no {@code @Bean}, {@code @Configuration}, or
 * {@code src/main} constructor registers this handler; {@code PolicyPanelSteps.createHandler()} in
 * acceptance glue is the only caller, which is why its evidence is in-process.
 *
 * <p>Security enforcement lives in the filter chain, never in this adapter. Each endpoint ends in
 * {@code switchIfEmpty(<success response>)} after the principal and authorization chain, so a request that
 * yields no principal still receives the panel representation. That is deliberate: security is a layer in
 * front of the feature, and the feature must keep working when the layer is absent. An adapter that
 * invented its own 401 or 403 would be hardcoding security into the feature.</p>
 *
 * <p>Three boundaries are tracked under R-104 in
 * {@code docs/arc42/11-risks-and-technical-debt.adoc} and belong to the governed release, not to early
 * composition:</p>
 * <ul>
 *   <li><b>Provisional repository identity.</b> {@link #provisionalRepositoryId(String)} stands in for the
 *   stable repository identity that the repository boundaries require resolving before authorization.</li>
 *   <li><b>Placeholder upgrade-preview route body.</b> {@code buildUpgradePreviewResponse} returns a static
 *   document; {@code upgradePreview(...)} is the real semantic-diff path and acceptance calls it in-process.</li>
 *   <li><b>No production authorization implementation.</b> {@link PolicyPanelAuthorizationPort} has no
 *   {@code src/main} implementation; acceptance supplies a permissive lambda. A real implementation is a
 *   decision delegate, and request-level enforcement stays with the filter chain.</li>
 * </ul>
 *
 * <p>Separately, these panel paths match no {@code authenticated()} rule in either production
 * {@code SecurityWebFilterChain}, so they fall to {@code anyExchange().denyAll()}. That coupling and the
 * absence of any open mode are recorded under R-105.</p>
 */
public final class PolicyPanelHandler {

    static final String PREVIEW_REL = "urn:magrathea-git:rel:policy-panel-preview";
    static final String UPGRADE_PREVIEW_REL = "urn:magrathea-git:rel:policy-panel-upgrade-preview";
    static final String CONFORMANCE_REL = "urn:magrathea-git:rel:policy-panel-conformance";
    static final String HISTORY_REL = "urn:magrathea-git:rel:policy-panel-history";

    private final URI publicOrigin;
    private final PolicyPanelAuthorizationPort authorizationPort;
    private final ProfilePreviewPort profilePreviewPort;
    private final SemanticDiffPort semanticDiffPort;
    private final ConformanceReportPort conformanceReportPort;
    private final PolicyHistoryPort policyHistoryPort;

    public PolicyPanelHandler(
            URI publicOrigin,
            PolicyPanelAuthorizationPort authorizationPort,
            ProfilePreviewPort profilePreviewPort,
            SemanticDiffPort semanticDiffPort,
            ConformanceReportPort conformanceReportPort,
            PolicyHistoryPort policyHistoryPort) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.authorizationPort = Objects.requireNonNull(
                authorizationPort, "authorizationPort");
        this.profilePreviewPort = Objects.requireNonNull(
                profilePreviewPort, "profilePreviewPort");
        this.semanticDiffPort = Objects.requireNonNull(
                semanticDiffPort, "semanticDiffPort");
        this.conformanceReportPort = Objects.requireNonNull(
                conformanceReportPort, "conformanceReportPort");
        this.policyHistoryPort = Objects.requireNonNull(
                policyHistoryPort, "policyHistoryPort");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET("/api/repositories/{namespace}/{name}/policy-panel/preview",
                        this::handlePreview)
                .GET("/api/repositories/{namespace}/{name}/policy-panel/upgrade-preview",
                        this::handleUpgradePreview)
                .GET("/api/repositories/{namespace}/{name}/policy-panel/conformance",
                        this::handleConformance)
                .GET("/api/repositories/{namespace}/{name}/policy-panel/history",
                        this::handleHistory)
                .build();
    }

    private Mono<ServerResponse> handlePreview(ServerRequest request) {
        String namespace = request.pathVariable("namespace");
        String name = request.pathVariable("name");
        String canonicalPath = namespace + "/" + name;
        String family = request.queryParam("family").orElse("");
        String version = request.queryParam("version").orElse("");
        if (family.isBlank() || version.isBlank()) {
            return ServerResponse.badRequest().bodyValue(Map.of(
                    "type", "urn:magrathea-git:problem:invalid-request-shape",
                    "title", "Invalid Request Shape",
                    "status", 400,
                    "detail", "family and version query parameters are required"));
        }

        return request.principal()
                .flatMap(principal -> authorizationPort.mayPreviewPolicy(
                        principal.getName(), canonicalPath)
                        .flatMap(authorized -> {
                            if (!authorized) {
                                return ServerResponse.status(403).bodyValue(Map.of(
                                        "type", "urn:magrathea-git:problem:forbidden",
                                        "title", "Forbidden",
                                        "status", 403,
                                        "detail",
                                        "Principal may not preview policy for this repository"));
                            }
                            return buildPreviewResponse(canonicalPath, family, version);
                        }))
                .switchIfEmpty(buildPreviewResponse(canonicalPath, family, version)); // open by design; the filter enforces
    }

    private Mono<ServerResponse> handleUpgradePreview(ServerRequest request) {
        String namespace = request.pathVariable("namespace");
        String name = request.pathVariable("name");
        String canonicalPath = namespace + "/" + name;
        String family = request.queryParam("family").orElse("");
        String version = request.queryParam("version").orElse("");
        if (family.isBlank() || version.isBlank()) {
            return ServerResponse.badRequest().bodyValue(Map.of(
                    "type", "urn:magrathea-git:problem:invalid-request-shape",
                    "title", "Invalid Request Shape",
                    "status", 400,
                    "detail", "family and version query parameters are required"));
        }
        String currentFamily = request.queryParam("currentFamily").orElse("");
        String currentVersion = request.queryParam("currentVersion").orElse("");
        String currentHash = request.queryParam("currentHash").orElse("");
        if (currentFamily.isBlank() || currentVersion.isBlank() || currentHash.isBlank()) {
            return ServerResponse.badRequest().bodyValue(Map.of(
                    "type", "urn:magrathea-git:problem:invalid-request-shape",
                    "title", "Invalid Request Shape",
                    "status", 400,
                    "detail", "currentFamily, currentVersion, and currentHash query parameters are required"));
        }
        return request.principal()
                .flatMap(principal -> authorizationPort.mayPreviewPolicy(
                        principal.getName(), canonicalPath)
                        .flatMap(authorized -> {
                            if (!authorized) {
                                return ServerResponse.status(403).bodyValue(Map.of(
                                        "type", "urn:magrathea-git:problem:forbidden",
                                        "title", "Forbidden",
                                        "status", 403,
                                        "detail",
                                        "Principal may not preview policy for this repository"));
                            }
                            return buildUpgradePreviewResponse(canonicalPath, family, version);
                        }))
                .switchIfEmpty(buildUpgradePreviewResponse(canonicalPath, family, version)); // open by design; the filter enforces
    }

    /**
     * Provisional stand-in for the stable repository identity, used while this handler is not composed in
     * the runtime. The repository boundaries require resolving the stable repository identity before
     * authorization; R-104 tracks replacing this derivation with that resolution when the governed release
     * is planned.
     *
     * @param canonicalPath namespace and repository name as {@code namespace/name}
     * @return a path-derived identifier that is not the stable repository identity
     */
    private static String provisionalRepositoryId(String canonicalPath) {
        return canonicalPath.replace('/', '-');
    }
    private Mono<ServerResponse> buildUpgradePreviewResponse(
            String canonicalPath, String family, String version) {
        URI previewUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/upgrade-preview"
                        + "?family=" + family + "&version=" + version);
        // PLACEHOLDER route body (R-104). This returns a static document because the route performs
        // no binding lookup; upgradePreview(...) is the real semantic-diff path and acceptance glue
        // calls it in-process with full parameters. Composition must delegate to the ports instead of
        // returning this document, and status activation stays unavailable until the candidate hash and
        // semantic diff are acknowledged.
        return ServerResponse.ok()
                .contentType(MediaType.parseMediaType("application/hal+json"))
                .bodyValue(Map.of(
                        "_links", Map.of(
                                "self", Map.of(
                                        "href", previewUri.toASCIIString(),
                                        "templated", false)),
                        "status", "upgrade-preview-requires-binding"));
    }

    private Mono<ServerResponse> buildConformanceResponse(
            String repositoryId, String candidateHash) {
        URI conformanceUri = publicOrigin.resolve(
                "/api/repositories/" + repositoryId + "/policy-panel/conformance"
                        + "?candidateHash=" + candidateHash);
        return conformanceReportPort.evaluate(repositoryId, candidateHash)
                .map(report -> buildConformanceHalRepresentation(report, conformanceUri))
                .flatMap(hal -> ServerResponse.ok()
                        .contentType(MediaType.parseMediaType("application/hal+json"))
                        .bodyValue(hal))
                .switchIfEmpty(ServerResponse.status(404).bodyValue(Map.of(
                        "type", "urn:magrathea-git:problem:resource-not-found",
                        "title", "Resource Not Found",
                        "status", 404,
                        "detail", "Repository governance data not found")));
    }

    private Mono<ServerResponse> buildHistoryResponse(String repositoryId) {
        URI historyUri = publicOrigin.resolve(
                "/api/repositories/" + repositoryId + "/policy-panel/history");
        return policyHistoryPort.history(repositoryId)
                .map(history -> buildHistoryHalRepresentation(history, historyUri))
                .flatMap(hal -> ServerResponse.ok()
                        .contentType(MediaType.parseMediaType("application/hal+json"))
                        .bodyValue(hal))
                .switchIfEmpty(ServerResponse.status(404).bodyValue(Map.of(
                        "type", "urn:magrathea-git:problem:resource-not-found",
                        "title", "Resource Not Found",
                        "status", 404,
                        "detail", "Repository governance data not found")));
    }

    private Mono<ServerResponse> handleConformance(ServerRequest request) {
        String namespace = request.pathVariable("namespace");
        String name = request.pathVariable("name");
        String canonicalPath = namespace + "/" + name;
        String repositoryId = provisionalRepositoryId(canonicalPath);
        String candidateHash = request.queryParam("candidateHash").orElse("");
        if (candidateHash.isBlank()) {
            return ServerResponse.badRequest().bodyValue(Map.of(
                    "type", "urn:magrathea-git:problem:invalid-request-shape",
                    "title", "Invalid Request Shape",
                    "status", 400,
                    "detail", "candidateHash query parameter is required"));
        }
        return request.principal()
                .flatMap(principal -> authorizationPort.mayPreviewPolicy(
                        principal.getName(), canonicalPath)
                        .flatMap(authorized -> {
                            if (!authorized) {
                                return ServerResponse.status(403).bodyValue(Map.of(
                                        "type", "urn:magrathea-git:problem:forbidden",
                                        "title", "Forbidden",
                                        "status", 403,
                                        "detail",
                                        "Principal may not preview policy for this repository"));
                            }
                            return buildConformanceResponse(repositoryId, candidateHash);
                        }))
                .switchIfEmpty(buildConformanceResponse(repositoryId, candidateHash)); // open by design; the filter enforces
    }

    private Mono<ServerResponse> handleHistory(ServerRequest request) {
        String namespace = request.pathVariable("namespace");
        String name = request.pathVariable("name");
        String canonicalPath = namespace + "/" + name;
        String repositoryId = provisionalRepositoryId(canonicalPath);
        return request.principal()
                .flatMap(principal -> authorizationPort.mayPreviewPolicy(
                        principal.getName(), canonicalPath)
                        .flatMap(authorized -> {
                            if (!authorized) {
                                return ServerResponse.status(403).bodyValue(Map.of(
                                        "type", "urn:magrathea-git:problem:forbidden",
                                        "title", "Forbidden",
                                        "status", 403,
                                        "detail",
                                        "Principal may not preview policy for this repository"));
                            }
                            return buildHistoryResponse(repositoryId);
                        }))
                .switchIfEmpty(buildHistoryResponse(repositoryId)); // open by design; the filter enforces
    }

    private Mono<ServerResponse> buildPreviewResponse(
            String canonicalPath, String family, String version) {
        URI previewUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/preview"
                        + "?family=" + family + "&version=" + version);
        return profilePreviewPort.preview(family, version)
                .map(preview -> buildHalRepresentation(preview, previewUri))
                .flatMap(hal -> ServerResponse.ok()
                        .contentType(MediaType.parseMediaType("application/hal+json"))
                        .bodyValue(hal))
                .switchIfEmpty(ServerResponse.status(404).bodyValue(Map.of(
                        "type", "urn:magrathea-git:problem:resource-not-found",
                        "title", "Resource Not Found",
                        "status", 404,
                        "detail", "Governance profile not found")));
    }

    /**
     * Build a HAL representation for a profile preview, accessible from acceptance tests
     * without HTTP.
     *
     * @param preview   the profile preview data
     * @param previewUri the URI for this preview
     * @return the HAL {@code Map<String, Object>}
     */
    public Map<String, Object> buildHalRepresentation(ProfilePreview preview, URI previewUri) {
        Objects.requireNonNull(preview, "preview");
        Objects.requireNonNull(previewUri, "previewUri");
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(previewUri);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("refs", preview.refs());
        body.put("topology", preview.topology());
        body.put("provenance", preview.provenance());
        body.put("schemaCompatibility", preview.schemaCompatibility());
        body.put("compilerCompatibility", preview.compilerCompatibility());
        body.put("semanticHash", preview.semanticHash());
        body.put("bootstrapRequirements", preview.bootstrapRequirements());
        body.put("familyPermanence", preview.familyPermanence());
        body.put("created", false);
        body.put("bound", false);
        body.put("writable", false);

        Map<String, Object> representation = new LinkedHashMap<>(hal.build());
        representation.putAll(body);
        return Map.copyOf(representation);
    }

    /**
     * Preview a profile by family and version, used directly by acceptance test steps.
     *
     * @param canonicalPath the canonical repository path
     * @param family        the profile family
     * @param version       the profile version
     * @return a {@code Mono} emitting the preview HAL representation
     */
    public Mono<Map<String, Object>> preview(
            String canonicalPath, String family, String version) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        URI previewUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/preview"
                        + "?family=" + family + "&version=" + version);
        return profilePreviewPort.preview(family, version)
                .map(preview -> buildHalRepresentation(preview, previewUri));
    }

    /**
     * Upgrade preview used directly by acceptance test steps.
     *
     * @param canonicalPath        the canonical repository path
     * @param currentFamily        the current binding family
     * @param currentVersion       the current binding version
     * @param currentHash          the current binding semantic hash
     * @param candidateFamily      the candidate profile family
     * @param candidateVersion     the candidate profile version
     * @param candidateHash        the candidate profile semantic hash
     * @return a {@code Mono} emitting the upgrade diff HAL representation
     */
    public Mono<Map<String, Object>> upgradePreview(
            String canonicalPath,
            String currentFamily,
            String currentVersion,
            String currentHash,
            String candidateFamily,
            String candidateVersion,
            String candidateHash) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(currentFamily, "currentFamily");
        Objects.requireNonNull(currentVersion, "currentVersion");
        Objects.requireNonNull(currentHash, "currentHash");
        Objects.requireNonNull(candidateFamily, "candidateFamily");
        Objects.requireNonNull(candidateVersion, "candidateVersion");
        Objects.requireNonNull(candidateHash, "candidateHash");
        URI previewUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/upgrade-preview"
                        + "?family=" + candidateFamily + "&version=" + candidateVersion);
        String repositoryId = provisionalRepositoryId(canonicalPath);
        return semanticDiffPort.diff(
                repositoryId,
                currentFamily, currentVersion, currentHash,
                candidateFamily, candidateVersion, candidateHash)
                .map(diff -> buildUpgradeHalRepresentation(diff, previewUri));
    }

    /**
     * View conformance report, used directly by acceptance test steps.
     */
    public Mono<Map<String, Object>> viewConformance(
            String canonicalPath, String candidateHash) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(candidateHash, "candidateHash");
        String repositoryId = provisionalRepositoryId(canonicalPath);
        URI conformanceUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/conformance"
                        + "?candidateHash=" + candidateHash);
        return conformanceReportPort.evaluate(repositoryId, candidateHash)
                .map(report -> buildConformanceHalRepresentation(report, conformanceUri));
    }

    /**
     * View policy history, used directly by acceptance test steps.
     */
    public Mono<Map<String, Object>> viewHistory(String canonicalPath) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        String repositoryId = provisionalRepositoryId(canonicalPath);
        URI historyUri = publicOrigin.resolve(
                "/api/repositories/" + canonicalPath + "/policy-panel/history");
        return policyHistoryPort.history(repositoryId)
                .map(history -> buildHistoryHalRepresentation(history, historyUri));
    }

    private Map<String, Object> buildUpgradeHalRepresentation(UpgradeDiff diff, URI previewUri) {
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(previewUri);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sourceVersion", diff.sourceVersion());
        body.put("sourceHash", diff.sourceHash());
        body.put("candidateVersion", diff.candidateVersion());
        body.put("candidateHash", diff.candidateHash());
        body.put("changedProtections", diff.changedProtections());
        body.put("changedPreconditions", diff.changedPreconditions());
        body.put("lifecycleEffects", diff.lifecycleEffects());
        body.put("impactOnCurrentWork", diff.impactOnCurrentWork());
        body.put("activationAvailable", false);
        body.put("acknowledgementRequired", true);
        Map<String, Object> representation = new LinkedHashMap<>(hal.build());
        representation.putAll(body);
        return Map.copyOf(representation);
    }

    private Map<String, Object> buildConformanceHalRepresentation(
            ConformanceReport report, URI conformanceUri) {
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(conformanceUri);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("evaluatedHash", report.evaluatedHash());
        body.put("repositorySnapshot", report.repositorySnapshot());
        body.put("violations", report.violations().stream().map(v -> Map.of(
                "code", v.code(),
                "message", v.message(),
                "remediation", v.remediation())).toList());
        body.put("stale", report.stale());
        body.put("stalenessReason", report.stalenessReason());
        Map<String, Object> representation = new LinkedHashMap<>(hal.build());
        representation.putAll(body);
        return Map.copyOf(representation);
    }

    private Map<String, Object> buildHistoryHalRepresentation(
            PolicyHistory history, URI historyUri) {
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(historyUri);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bindingEntries", history.bindingEntries().stream().map(e -> Map.of(
                "family", e.family(),
                "version", e.version(),
                "semanticHash", e.semanticHash(),
                "bindingRevision", e.bindingRevision(),
                "actor", e.actor(),
                "reason", e.reason(),
                "outcome", e.outcome())).toList());
        body.put("policyDecisions", history.policyDecisions().stream().map(d -> Map.of(
                "profileFamily", d.profileFamily(),
                "profileVersion", d.profileVersion(),
                "profileHash", d.profileHash(),
                "oldObjectId", d.oldObjectId(),
                "newObjectId", d.newObjectId(),
                "actor", d.actor(),
                "timestamp", d.timestamp())).toList());
        Map<String, Object> representation = new LinkedHashMap<>(hal.build());
        representation.putAll(body);
        return Map.copyOf(representation);
    }
}
