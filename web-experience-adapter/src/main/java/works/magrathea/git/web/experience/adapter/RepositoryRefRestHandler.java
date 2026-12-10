package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.BranchActivity;
import works.magrathea.git.git.repository.application.RefProtectionPort.RefPolicy;
import works.magrathea.git.git.repository.application.RefProtectionPort.Rules;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.AnnotatedTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BornDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DetachedHead;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.SymbolicDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchDivergence;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.RepositoryRefDiscoveryResult;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.TagInventoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchIntegrationFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagObjectSelection;
import works.magrathea.git.git.repository.application.GovernedTagControls;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Controls;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.TagInventoryResult;

/**
 * Thin WebFlux adapter for stable-ID repository reference discovery ({@code REQ-WEB-030}).
 *
 * <p>The route follows {@code extract -> delegate -> response}. It extracts one authenticated
 * principal, UUID, and two exact positive query windows, delegates once to
 * {@link StableRepositoryRefDiscoveryUseCase}, and maps the immutable application result to HAL.
 * The use case coordinates the catalog-detail context ACL, its separate fresh stable-ID ACL, and
 * UUID-only hosted Git. This adapter contains no Git, authorization, persistence, or
 * reference-selection policy.</p>
 *
 * <p>One {@link Mono} emits one bounded combined response. Production chains do not call
 * {@code block}, {@code subscribe}, or collect an unbounded publisher.</p>
 */
public final class RepositoryRefRestHandler {

    public static final String REFS_ROUTE = "/api/repositories/{repositoryId}/refs";
    public static final String BRANCHES_ROUTE = "/api/repositories/{repositoryId}/branches";
    public static final String TAGS_ROUTE = "/api/repositories/{repositoryId}/tags";

    static final String REFS_TEMPLATE = "/api/repositories/%s/refs";
    static final String BRANCHES_TEMPLATE = "/api/repositories/%s/branches";
    static final String TAGS_TEMPLATE = "/api/repositories/%s/tags";
    static final String TREE_TEMPLATE = "/api/repositories/%s/tree";
    static final String COMMITS_TEMPLATE = "/api/repositories/%s/commits";
    static final String DETAIL_TEMPLATE = "/api/repositories/%s";

    private static final Pattern EXACT_POSITIVE_INTEGER = Pattern.compile("[1-9][0-9]*");
    private static final MediaType HAL_JSON = MediaType.parseMediaType("application/hal+json");
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final StableRepositoryRefDiscoveryUseCase discovery;
    private final Supplier<UUID> problemInstanceIds;
    private final Optional<RepositoryTagMutations> tagMutations;
    private final Optional<RepositoryBranchCreation> branchCreation;
    private final Optional<RepositoryDefaultBranch> defaultBranch;
    private final Optional<GovernedTagControls> governedTags;
    private final Optional<RepositoryFileEdit> fileEdit;

    public RepositoryRefRestHandler(
            URI publicOrigin,
            StableRepositoryRefDiscoveryUseCase discovery) {
        this(publicOrigin, discovery, UUID::randomUUID);
    }

    /** Deterministic problem-instance seam for response-level acceptance fixtures. */
    public RepositoryRefRestHandler(
            URI publicOrigin,
            StableRepositoryRefDiscoveryUseCase discovery,
            Supplier<UUID> problemInstanceIds) {
        this(publicOrigin, discovery, problemInstanceIds, Optional.empty(), Optional.empty(), Optional.empty());
    }

    public RepositoryRefRestHandler(URI publicOrigin, StableRepositoryRefDiscoveryUseCase discovery,
            Supplier<UUID> problemInstanceIds, Optional<RepositoryTagMutations> tagMutations,
            Optional<GovernedTagControls> governedTags, Optional<RepositoryBranchCreation> branchCreation) {
        this(publicOrigin, discovery, problemInstanceIds, tagMutations, governedTags, branchCreation, Optional.empty());
    }

    public RepositoryRefRestHandler(URI publicOrigin, StableRepositoryRefDiscoveryUseCase discovery,
            Supplier<UUID> problemInstanceIds, Optional<RepositoryTagMutations> tagMutations,
            Optional<GovernedTagControls> governedTags, Optional<RepositoryBranchCreation> branchCreation,
            Optional<RepositoryFileEdit> fileEdit) {
        this(publicOrigin, discovery, problemInstanceIds, tagMutations, governedTags, branchCreation, fileEdit, Optional.empty());
    }

    public RepositoryRefRestHandler(URI publicOrigin, StableRepositoryRefDiscoveryUseCase discovery,
            Supplier<UUID> problemInstanceIds, Optional<RepositoryTagMutations> tagMutations,
            Optional<GovernedTagControls> governedTags, Optional<RepositoryBranchCreation> branchCreation,
            Optional<RepositoryFileEdit> fileEdit, Optional<RepositoryDefaultBranch> defaultBranch) {
        this.fileEdit = Objects.requireNonNull(fileEdit);
        this.branchCreation = Objects.requireNonNull(branchCreation);
        this.defaultBranch = Objects.requireNonNull(defaultBranch);
        this.governedTags = Objects.requireNonNull(governedTags);
        this.tagMutations = Objects.requireNonNull(tagMutations);
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.discovery = Objects.requireNonNull(discovery, "discovery");
        this.problemInstanceIds = Objects.requireNonNull(
                problemInstanceIds, "problemInstanceIds");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException("An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(REFS_ROUTE, request -> discoverRefs(request, false))
                .GET(BRANCHES_ROUTE, request -> discoverRefs(request, true))
                .GET(TAGS_ROUTE, this::discoverTags)
                .build();
    }

    private Mono<ServerResponse> discoverTags(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> {
                    var query = new TagInventoryQuery(principalId, repositoryId(request),
                            requiredPositiveInteger(request, "tagLimit"), optionalParameter(request, "q"),
                            optionalParameter(request, "cursor").map(RefSearchCursor::parse),
                            switch (optionalParameter(request, "order").orElse("name")) {
                                case "name" -> TagOrder.NAME;
                                case "version-desc" -> TagOrder.VERSION_DESC;
                                case "date-desc" -> TagOrder.DATE_DESC;
                                default -> throw new IllegalArgumentException("Unknown tag order");
                            }, new TagObjectSelection(optionalParameter(request, "mergedInto"), optionalParameter(request, "pointsAt")));
                    return discovery.discoverTags(query).flatMap(result -> tagMutations
                            .map(create -> create.available(principalId, query.repositoryId()))
                            .orElseGet(() -> Mono.just(false))
                            .flatMap(available -> available
                                    ? Mono.just(tagInventoryRepresentation(query, result, true, Optional.empty()))
                                    : governedTags.map(control -> control.allowedTagNames(principalId, query.repositoryId()))
                                            .orElseGet(Mono::empty).map(Optional::of).defaultIfEmpty(Optional.empty())
                                            .map(names -> tagInventoryRepresentation(query, result, false, names))));
                })
                .flatMap(body -> ServerResponse.ok().contentType(HAL_JSON).cacheControl(CacheControl.noStore()).bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Map<String, Object> tagInventoryRepresentation(TagInventoryQuery query, TagInventoryResult result,
            boolean mayWrite, Optional<Set<String>> governedNames) {
        var page = result.page();
        var policy = result.tagPolicy();
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin).self(tagInventoryUri(query, query.continuation()));
        if (mayWrite) {
            var target = URI.create(TAGS_TEMPLATE.formatted(query.repositoryId()));
            hal.urnLink("create-lightweight-tag", target);
            hal.urnLink("create-annotated-tag", target);
            hal.urnTemplateLink("delete-tag", target, "ref", "expectedObjectId");
            hal.urnTemplateLink("tag-audit", URI.create(RepositoryTagAuditRestHandler.TEMPLATE.formatted(query.repositoryId())), "before");
        }
        var permittedNames = governedNames.orElseGet(Set::of).stream()
                .filter(name -> name.length() <= RepositoryTagMutations.MAX_NAME_LENGTH && !name.startsWith("-"))
                .sorted().toList();
        governedNames.ifPresent(names -> {
            var command = URI.create(TAGS_TEMPLATE.formatted(query.repositoryId()) + "/governed");
            hal.urnTemplateLink("governed-tag-audit", URI.create(command + "/audit"), "before");
            if (!permittedNames.isEmpty()) {
                hal.urnLink("governed-create-lightweight-tag", command);
                hal.urnLink("governed-create-annotated-tag", command);
            }
            if (!names.isEmpty()) hal.urnTemplateLink("governed-delete-tag", command, "ref", "expectedObjectId");
        });
        result.previousPage().ifPresent(cursor -> hal.link("prev", tagInventoryUri(query, Optional.of(cursor))));
        result.nextPage().ifPresent(cursor -> hal.link("next", tagInventoryUri(query, Optional.of(cursor))));
        var items = page.tags().items().stream().map(entry -> {
            Map<String, Object> row = new LinkedHashMap<>(tagRepresentation(entry.tag()));
            var rules = policy.refs().get(entry.tag().exactRef());
            if (rules != null) row.put("policy", refRules(rules));
            if (governedNames.orElseGet(Set::of).contains(entry.tag().shortName())) row.put("governedDeleteAvailable", true);
            entry.annotation().ifPresent(annotation -> {
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("message", annotation.message());
                metadata.put("signaturePresent", annotation.signaturePresent());
                annotation.taggedAt().ifPresent(time -> metadata.put("taggedAt", time.toString()));
                row.put("annotation", Map.copyOf(metadata));
            });
            return Map.copyOf(row);
        }).toList();
        Map<String, Object> body = new LinkedHashMap<>(hal.build());
        governedNames.ifPresent(names -> body.put("permittedTagNames", permittedNames));
        body.put("repositoryId", page.repositoryId().toString());
        body.put("canonicalPath", result.canonicalPath());
        body.put("tagPolicy", wire(policy.status()));
        body.put("capturedAt", page.capturedAt().toString());
        body.put("page", page.searchPage().pageIndex() + 1);
        body.put("order", tagOrderWire(page.order()));
        page.selection().mergedInto().ifPresent(commit -> body.put("mergedInto", commit));
        page.selection().pointsAt().ifPresent(object -> body.put("pointsAt", object));
        body.put("tags", Map.of("limit", page.tags().configuredLimit(), "hasMore", page.tags().hasMore(), "items", items));
        query.nameContains().ifPresent(term -> body.put("query", term));
        return Map.copyOf(body);
    }

    private static URI tagInventoryUri(TagInventoryQuery query, Optional<RefSearchCursor> continuation) {
        var uri = UriComponentsBuilder.fromPath(String.format(TAGS_TEMPLATE, query.repositoryId()))
                .queryParam("tagLimit", query.tagLimit());
        if (query.order() != TagOrder.NAME) uri.queryParam("order", tagOrderWire(query.order()));
        query.selection().mergedInto().ifPresent(commit -> uri.queryParam("mergedInto", commit));
        query.selection().pointsAt().ifPresent(object -> uri.queryParam("pointsAt", object));
        return refPageUri(uri, query.nameContains(), continuation);
    }

    private static String tagOrderWire(TagOrder order) {
        return switch (order) {
            case NAME -> "name";
            case VERSION_DESC -> "version-desc";
            case DATE_DESC -> "date-desc";
        };
    }

    private Mono<ServerResponse> discoverRefs(ServerRequest request, boolean branchesOnly) {
        return principalId(request)
                .flatMap(principalId -> {
                    UUID repositoryId = repositoryId(request);
                    int branchLimit = requiredPositiveInteger(request, "branchLimit");
                    int tagLimit = branchesOnly ? 1 : requiredPositiveInteger(request, "tagLimit");
                    Optional<String> nameContains = optionalParameter(request, "q");
                    Optional<RefSearchCursor> continuation = optionalParameter(request, "cursor").map(RefSearchCursor::parse);
                    var activity = new BranchActivity.Search(optionalParameter(request, "activity")
                            .map(RepositoryRefRestHandler::activityFilter).orElse(BranchActivity.Filter.ALL),
                            optionalParameter(request, "activityAsOf").map(RepositoryRefRestHandler::activityDate));
                    var integration = optionalParameter(request, "integration")
                            .map(RepositoryRefRestHandler::integrationFilter).orElse(BranchIntegrationFilter.ALL);
                    return discovery.discover(new DiscoverRefsByIdQuery(
                                    principalId,
                                    repositoryId,
                                    branchLimit,
                                    tagLimit,
                                    nameContains,
                                    continuation,
                                    branchesOnly, activity, integration))
                            .flatMap(result -> branchCreation.filter(creation -> branchesOnly)
                                    .map(creation -> creation.controls(principalId, repositoryId)).orElseGet(Mono::empty)
                                    .map(Optional::of).defaultIfEmpty(Optional.empty())
                                    .flatMap(controls -> Mono.zip(
                                            firstFileAvailable(principalId, result, !branchesOnly
                                                    && nameContains.isEmpty() && continuation.isEmpty()),
                                            defaultBranchAvailable(principalId, repositoryId, branchesOnly, controls),
                                            (firstFile, changeDefault) -> representation(result, branchLimit, tagLimit, nameContains,
                                                    continuation, branchesOnly, controls, firstFile, changeDefault))));
                })
                .flatMap(body -> {
                    var response = ServerResponse.ok().contentType(HAL_JSON);
                    if (branchesOnly || fileEdit.isPresent()) response.cacheControl(CacheControl.noStore());
                    return response.bodyValue(body);
                })
                .onErrorResume(this::problemResponse);
    }

    private Mono<Boolean> firstFileAvailable(String principal, RepositoryRefDiscoveryResult result, boolean wholeInventory) {
        return fileEdit.filter(edit -> wholeInventory).map(edit -> edit.initialFileAvailable(principal, result.snapshot()))
                .orElseGet(() -> Mono.just(false));
    }

    private Mono<Boolean> defaultBranchAvailable(String principal, UUID repository, boolean branchesOnly,
            Optional<Controls> branchControls) {
        return defaultBranch.filter(ignored -> branchesOnly)
                .map(useCase -> useCase.available(principal, repository).defaultIfEmpty(false))
                .orElseGet(() -> Mono.just(branchControls.filter(controls -> controls.mode() == Mode.VANILLA).isPresent()));
    }

    private Map<String, Object> representation(
            RepositoryRefDiscoveryResult discoveryResult,
            int branchLimit,
            int tagLimit,
            Optional<String> nameContains,
            Optional<RefSearchCursor> continuation,
            boolean branchesOnly, Optional<Controls> branchControls, boolean firstFileAvailable, boolean defaultBranchAvailable) {
        RepositoryRefSnapshot snapshot = discoveryResult.snapshot();
        var activity = discoveryResult.page().activity();
        var integration = discoveryResult.page().integration();
        UUID repositoryId = snapshot.repositoryId();
        String id = repositoryId.toString();
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(concreteRefsUri(id, branchLimit, tagLimit, nameContains, continuation, branchesOnly, activity, integration))
                .urnLink("code-tree", URI.create(String.format(TREE_TEMPLATE, id)))
                .urnLink("commits", URI.create(String.format(COMMITS_TEMPLATE, id)))
                .urnLink("repository-detail", URI.create(String.format(DETAIL_TEMPLATE, id)));
        if (firstFileAvailable) {
            hal.urnLink("create-first-file", URI.create(RepositoryFileEditRestHandler.INITIALIZE_TEMPLATE.formatted(id)));
            hal.urnLink("upload-first-file", URI.create(RepositoryFileUploadRestHandler.INITIAL_TEMPLATE.formatted(id)));
        }
        if (branchesOnly) {
            hal.urnTemplateLink("branch-pull-requests",
                    URI.create(PullRequestRestHandler.BRANCH_PULL_REQUESTS_TEMPLATE.formatted(id)),
                    "sourceRef", "sourceTip", "after");
        }
        branchControls.ifPresent(controls -> {
            boolean governed = controls.mode() == Mode.GOVERNED;
            var commands = URI.create(BRANCHES_TEMPLATE.formatted(id)
                    + (governed ? RepositoryBranchCreationRestHandler.GOVERNED_SUFFIX : ""));
            hal.urnLink(governed ? "governed-create-branch" : "create-branch", commands);
            if (snapshot.head() instanceof BornDefaultRef) {
                hal.urnTemplateLink(governed ? "governed-delete-merged-branch" : "delete-merged-branch",
                        commands, "ref", "expectedObjectId", "defaultRef", "expectedDefaultObjectId");
            }
        });
        if (defaultBranchAvailable && snapshot.head() instanceof SymbolicDefaultRef) {
            hal.urnLink("change-default-branch", URI.create(RepositoryDefaultBranchRestHandler.TEMPLATE.formatted(id)));
        }
        discoveryResult.previousPage().ifPresent(page -> hal.link("prev",
                concreteRefsUri(id, branchLimit, tagLimit, nameContains, Optional.of(page), branchesOnly, activity, integration)));
        discoveryResult.nextPage().ifPresent(page -> hal.link("next",
                concreteRefsUri(id, branchLimit, tagLimit, nameContains, Optional.of(page), branchesOnly, activity, integration)));
        Map<String, Object> built = hal.build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", id);
        result.put("canonicalPath", discoveryResult.canonicalPath());
        switch (snapshot.head()) {
            case SymbolicDefaultRef branch -> result.put("defaultBranch", defaultBranch(branch));
            case DetachedHead detached -> result.put("detachedHead", Map.of("fullCommitOid", detached.targetObjectId()));
        }
        branchControls.filter(controls -> controls.mode() == Mode.GOVERNED)
                .ifPresent(controls -> result.put("permittedBranchNames", controls.permittedNames().stream().sorted().toList()));
        result.put("branches", branchPage(snapshot, discoveryResult.page().divergenceByTip(),
                discoveryResult.branchPolicy().map(RefPolicy::refs).orElseGet(Map::of),
                activity.map(BranchActivity.Window::byTip).orElseGet(Map::of)));
        activity.ifPresent(window -> {
            result.put("activity", wire(window.filter()));
            result.put("activityAsOf", window.asOf().toString());
        });
        discoveryResult.branchPolicy().ifPresent(policy -> result.put("branchPolicy", wire(policy.status())));
        if (branchesOnly) {
            result.put("capturedAt", discoveryResult.page().capturedAt().toString());
            result.put("integration", wire(integration));
        } else {
            result.put("tags", tagPage(snapshot));
        }
        nameContains.ifPresent(query -> result.put("query", query));
        discoveryResult.page().searchPage().ifPresent(page -> result.put("page", page.pageIndex() + 1));
        result.put("_links", built.get("_links"));
        return Map.copyOf(result);
    }

    private URI concreteRefsUri(String repositoryId, int branchLimit, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, boolean branchesOnly, Optional<BranchActivity.Window> activity,
            BranchIntegrationFilter integration) {
        var uri = UriComponentsBuilder.fromPath(String.format(branchesOnly ? BRANCHES_TEMPLATE : REFS_TEMPLATE, repositoryId))
                .queryParam("branchLimit", branchLimit);
        if (!branchesOnly) uri.queryParam("tagLimit", tagLimit);
        activity.filter(window -> window.filter() != BranchActivity.Filter.ALL).ifPresent(window -> {
            uri.queryParam("activity", wire(window.filter()));
            if (continuation.isPresent()) uri.queryParam("activityAsOf", window.asOf().toString());
        });
        if (integration != BranchIntegrationFilter.ALL) uri.queryParam("integration", wire(integration));
        return refPageUri(uri, nameContains, continuation);
    }

    private static BranchIntegrationFilter integrationFilter(String filter) {
        return switch (filter) {
            case "all" -> BranchIntegrationFilter.ALL;
            case "merged" -> BranchIntegrationFilter.MERGED;
            case "unmerged" -> BranchIntegrationFilter.UNMERGED;
            default -> throw new IllegalArgumentException("Unknown branch integration filter");
        };
    }

    private static BranchActivity.Filter activityFilter(String filter) {
        return switch (filter) {
            case "all" -> BranchActivity.Filter.ALL;
            case "active" -> BranchActivity.Filter.ACTIVE;
            case "stale" -> BranchActivity.Filter.STALE;
            default -> throw new IllegalArgumentException("Unknown branch activity filter");
        };
    }

    private static LocalDate activityDate(String value) {
        try {
            if (value.length() != 10) throw new IllegalArgumentException("Expected a UTC activity date");
            return LocalDate.parse(value);
        } catch (DateTimeParseException invalid) {
            throw new IllegalArgumentException("Expected a UTC activity date", invalid);
        }
    }

    private static URI refPageUri(UriComponentsBuilder uri, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation) {
        nameContains.ifPresent(query -> uri.queryParam("q", "{term}"));
        continuation.ifPresent(cursor -> uri.queryParam("cursor", cursor.encode()));
        return nameContains.map(query -> uri.encode().buildAndExpand(query).toUri())
                .orElseGet(() -> uri.build().toUri());
    }

    private static Optional<String> optionalParameter(ServerRequest request, String name) {
        List<String> values = request.queryParams().get(name);
        if (values == null) return Optional.empty();
        if (values.size() != 1) throw new IllegalArgumentException(name + " must appear once");
        return Optional.of(values.getFirst());
    }

    private static Map<String, Object> defaultBranch(SymbolicDefaultRef branch) {
        String exactRef = branch.exactRef();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", exactRef);
        result.put("shortName", shortBranchName(exactRef));
        if (branch instanceof BornDefaultRef born) {
            result.put("fullCommitOid", born.targetObjectId());
        }
        return Map.copyOf(result);
    }

    private static Map<String, Object> branchPage(RepositoryRefSnapshot snapshot, Map<String, BranchDivergence> distances,
            Map<String, Rules> policies, Map<String, BranchActivity> activities) {
        String defaultRef = snapshot.head().symbolicBranch().orElse("");
        List<Map<String, Object>> items = snapshot.branches().items().stream()
                .map(branch -> branchRepresentation(
                        branch,
                        defaultRef, distances.get(branch.targetObjectId()),
                        policies.get(branch.exactRef()), activities.get(branch.targetObjectId())))
                .toList();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("limit", snapshot.branches().configuredLimit());
        page.put("hasMore", snapshot.branches().hasMore());
        page.put("items", items);
        return Map.copyOf(page);
    }

    private static Map<String, Object> branchRepresentation(
            LocalBranchRef branch, String defaultRef, BranchDivergence distance, Rules policy, BranchActivity activity) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", branch.exactRef());
        result.put("shortName", branch.shortName());
        result.put("fullCommitOid", branch.targetObjectId());
        result.put("default", branch.exactRef().equals(defaultRef));
        if (policy != null) result.put("policy", refRules(policy));
        if (activity != null) {
            var data = new LinkedHashMap<String, Object>();
            data.put("status", wire(activity.status()));
            activity.committedAt().ifPresent(date -> data.put("committedAt", date.toString()));
            result.put("activity", Map.copyOf(data));
        }
        if (distance != null) {
            var divergence = new LinkedHashMap<String, Object>();
            divergence.put("status", distance.status().name().toLowerCase(Locale.ROOT).replace('_', '-'));
            distance.ahead().ifPresent(count -> divergence.put("ahead", count));
            distance.behind().ifPresent(count -> divergence.put("behind", count));
            result.put("divergence", Map.copyOf(divergence));
        }
        return Map.copyOf(result);
    }

    private static Map<String, Object> refRules(Rules policy) {
        var rules = new LinkedHashMap<String, Object>();
        rules.put("directPush", policy.directPushPermitted() ? "permitted" : "blocked");
        policy.pullRequestMerge().ifPresent(merge -> rules.put("pullRequestMerge", Map.of(
                "requiredApprovals", merge.requiredApprovals(), "requiredChecks", merge.requiredChecks(),
                "strategies", merge.strategies().stream().map(RepositoryRefRestHandler::wire).toList())));
        return Map.copyOf(rules);
    }

    private static String wire(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static Map<String, Object> tagPage(RepositoryRefSnapshot snapshot) {
        List<Map<String, Object>> items = snapshot.tags().items().stream()
                .map(RepositoryRefRestHandler::tagRepresentation)
                .toList();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("limit", snapshot.tags().configuredLimit());
        page.put("hasMore", snapshot.tags().hasMore());
        page.put("items", items);
        return Map.copyOf(page);
    }

    static Map<String, Object> tagRepresentation(TagRef tag) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", tag.exactRef());
        result.put("shortName", tag.shortName());
        result.put("form", tag.target() instanceof AnnotatedTarget
                ? "annotated"
                : "lightweight");
        result.put("fullDirectOid", tag.target().directObjectId());
        result.put("fullPeeledOid", tag.target().peeledTargetObjectId());
        result.put("peeledType", tag.target().peeledTargetKind()
                .name()
                .toLowerCase(Locale.ROOT));
        return Map.copyOf(result);
    }

    private static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .filter(principal -> !principal.isBlank())
                .switchIfEmpty(Mono.error(new AuthenticationRequiredException()));
    }

    private static UUID repositoryId(ServerRequest request) {
        try {
            return UUID.fromString(request.pathVariable("repositoryId"));
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("repository is absent or not readable");
        }
    }

    private static int requiredPositiveInteger(ServerRequest request, String name) {
        List<String> values = request.queryParams().get(name);
        if (values == null || values.size() != 1
                || !EXACT_POSITIVE_INTEGER.matcher(values.getFirst()).matches()) {
            throw new IllegalArgumentException(
                    name + " must be exactly one positive decimal integer");
        }
        try {
            return Integer.parseInt(values.getFirst());
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(
                    name + " exceeds the supported positive integer range", failure);
        }
    }

    private Mono<ServerResponse> problemResponse(Throwable error) {
        if (error instanceof AuthenticationRequiredException) {
            return problem(
                    HttpStatus.UNAUTHORIZED,
                    "urn:magrathea-git:problem:authentication-failed",
                    "Unauthorized",
                    "Authentication is required.",
                    true);
        }
        if (isConcealedDenial(error)) {
            return problem(
                    HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.",
                    false);
        }
        if (error instanceof IllegalArgumentException) {
            return problem(
                    HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the reference-discovery schema.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REQUEST_LIMIT_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:reference-window-limit-exceeded",
                    "Reference Window Limit Exceeded",
                    "A requested reference window exceeds its configured bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.BRANCH_INTEGRATION_LIMIT_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:branch-integration-limit-exceeded",
                    "Branch Integration Limit Exceeded",
                    "Git history exceeds the work limit for checking branch integration.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_LIMIT_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:repository-ref-limit-exceeded",
                    "Repository Ref Limit Exceeded",
                    "The repository exceeds its admitted reference bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.TAG_PEEL_DEPTH_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:tag-peel-depth-exceeded",
                    "Tag Peel Depth Exceeded",
                    "An annotated tag exceeds its admitted peel-depth bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.TAG_OBJECT_TOO_LARGE)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:tag-object-too-large",
                    "Tag Object Too Large",
                    "An annotated tag object exceeds its admitted size bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_STATE_CHANGED)) {
            return problem(
                    HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:concurrent-change",
                    "Concurrent Change",
                    "Repository reference state changed during discovery.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.SNAPSHOT_OBJECT_UNAVAILABLE)) {
            return problem(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:snapshot-object-unavailable",
                    "Git Snapshot Unavailable",
                    "Git could not read an object required for this revision.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE)) {
            return problem(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:storage-unavailable",
                    "Storage Unavailable",
                    "Repository storage is temporarily unavailable.",
                    false);
        }
        if (isInvalidHostedRefState(error)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:invalid-repository-ref-state",
                    "Invalid Repository Ref State",
                    "Repository reference state cannot be represented safely.",
                    false);
        }
        return internalError(error);
    }

    /**
     * Maps an unexpected failure to the same sanitized internal problem and
     * writes the correlated operator-facing record ({@link
     * InternalFailureRecord}); the response carries no internals.
     */
    private Mono<ServerResponse> internalError(Throwable error) {
        Map<String, Object> body = new ProblemBuilder(problemInstanceIds)
                .type("urn:magrathea-git:problem:internal-error")
                .title("Internal Error")
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .detail("The request could not be completed.")
                .build();
        InternalFailureRecord.record(body, error);
        return ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .bodyValue(body);
    }

    private static boolean isConcealedDenial(Throwable error) {
        return error instanceof ResourceNotFoundException
                || isReason(error, RepositoryBrowsingException.Reason.ACCESS_DENIED)
                || isReason(error, RepositoryBrowsingException.Reason.SELECTED_COMMIT_NOT_FOUND)
                || isReason(error, RepositoryBrowsingException.Reason.SELECTED_OBJECT_NOT_FOUND);
    }

    private static boolean isInvalidHostedRefState(Throwable error) {
        return isReason(error, RepositoryBrowsingException.Reason.INVALID_HEAD)
                || isReason(error, RepositoryBrowsingException.Reason.INVALID_REF)
                || isReason(error, RepositoryBrowsingException.Reason.MISSING_OBJECT);
    }

    private static boolean isReason(
            Throwable error, RepositoryBrowsingException.Reason reason) {
        return error instanceof RepositoryBrowsingException browsing
                && browsing.reason() == reason;
    }

    private Mono<ServerResponse> problem(
            HttpStatus status,
            String type,
            String title,
            String detail,
            boolean authenticate) {
        Map<String, Object> body = new ProblemBuilder(problemInstanceIds)
                .type(type)
                .title(title)
                .status(status.value())
                .detail(detail)
                .build();
        ServerResponse.BodyBuilder response = ServerResponse.status(status)
                .contentType(APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore());
        if (authenticate) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.bodyValue(body);
    }

    private static String shortBranchName(String exactRef) {
        String prefix = "refs/heads/";
        if (!exactRef.startsWith(prefix) || exactRef.length() == prefix.length()) {
            throw new IllegalStateException("Symbolic default is not a local branch");
        }
        return exactRef.substring(prefix.length());
    }

    private static final class AuthenticationRequiredException extends RuntimeException {
        private AuthenticationRequiredException() {
            super("authentication is required");
        }
    }
}
