package works.magrathea.git.analytics.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.analytics.application.RepositoryLanguageObservations.ObservedRepository;
import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;

/** Measures and refreshes the Analytics projection from authorized, immutable Git inventories. */
public final class RepositoryLanguageAnalytics {
    public static final String ALGORITHM = "language-bytes-v1";
    private static final Map<String, String> BY_EXTENSION = Map.ofEntries(
            Map.entry("java", "Java"), Map.entry("kt", "Kotlin"), Map.entry("kts", "Kotlin"),
            Map.entry("js", "JavaScript"), Map.entry("mjs", "JavaScript"), Map.entry("cjs", "JavaScript"),
            Map.entry("jsx", "JavaScript"), Map.entry("ts", "TypeScript"), Map.entry("tsx", "TypeScript"),
            Map.entry("py", "Python"), Map.entry("rs", "Rust"), Map.entry("go", "Go"),
            Map.entry("c", "C"), Map.entry("cpp", "C++"), Map.entry("cc", "C++"), Map.entry("cxx", "C++"),
            Map.entry("hpp", "C++"), Map.entry("cs", "C#"), Map.entry("swift", "Swift"),
            Map.entry("rb", "Ruby"), Map.entry("php", "PHP"), Map.entry("sh", "Shell"), Map.entry("bash", "Shell"),
            Map.entry("html", "HTML"), Map.entry("htm", "HTML"), Map.entry("css", "CSS"),
            Map.entry("scala", "Scala"), Map.entry("sql", "SQL"), Map.entry("lua", "Lua"),
            Map.entry("dart", "Dart"), Map.entry("r", "R"));
    private static final Map<String, String> BY_FILENAME = Map.of("dockerfile", "Dockerfile",
            "containerfile", "Dockerfile", "makefile", "Makefile", "gnumakefile", "Makefile");
    private static final Map<String, String> BY_NAME = java.util.stream.Stream.concat(
                    BY_EXTENSION.values().stream(), BY_FILENAME.values().stream())
            .distinct().collect(java.util.stream.Collectors.toUnmodifiableMap(s -> s.toLowerCase(Locale.ROOT), s -> s));

    private final StableRepositoryBrowsingUseCases git;
    private final Scheduler scheduler;
    private final Clock clock;
    private final RepositoryLanguageObservations observations = new RepositoryLanguageObservations();

    public RepositoryLanguageAnalytics(StableRepositoryBrowsingUseCases git, Scheduler scheduler, Clock clock) {
        this.git = Objects.requireNonNull(git);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.clock = Objects.requireNonNull(clock);
    }

    public Mono<Report> measure(String principal, UUID repositoryId) {
        return Mono.defer(() -> {
            var before = observations.current(repositoryId);
            return capture(principal, repositoryId)
                    .map(report -> observations.recordRead(principal, before, report, clock.instant()));
        });
    }

    public Mono<Void> refreshObserved() {
        return Mono.defer(() -> Flux.fromIterable(observations.nextBatch(clock.instant()))
                .concatMap(this::refresh, 1).then());
    }

    private Mono<Void> refresh(ObservedRepository entry) {
        String principal = entry.principal();
        UUID repositoryId = entry.report().repositoryId();
        return git.defaultBranchSourceSelection(principal, repositoryId)
                .flatMap(read -> entry.report().describes(read.snapshot()) ? Mono.empty()
                        : capture(principal, repositoryId)
                                .doOnNext(report -> observations.publish(entry, report, clock.instant())).then())
                .onErrorResume(failure -> {
                    if (failure instanceof RepositoryBrowsingException rejected
                            && rejected.reason() == RepositoryBrowsingException.Reason.ACCESS_DENIED) {
                        observations.forget(entry);
                    }
                    return Mono.empty();
                });
    }

    private Mono<Report> capture(String principal, UUID repositoryId) {
        return git.defaultBranchSource(principal, repositoryId).publishOn(scheduler)
                .map(read -> {
                    var source = read.snapshot();
                    return observations.matching(source.selection(), statusOf(source), clock.instant())
                            .orElseGet(() -> measure(source));
                });
    }

    private Report measure(GitSourceInventory source) {
        Optional<Distribution> distribution = Optional.empty();
        if (source.status() == GitSourceInventory.Status.COMPLETE) {
            var totals = new HashMap<String, Long>();
            long classified = 0;
            for (var file : source.files()) {
                String name = language(file);
                if (name == null || file.bytes() == 0) continue;
                classified = Math.addExact(classified, file.bytes());
                totals.merge(name, file.bytes(), Math::addExact);
            }
            var languages = totals.entrySet().stream().map(entry -> new Language(entry.getKey(), entry.getValue()))
                    .sorted(Comparator.comparingLong(Language::bytes).reversed().thenComparing(Language::name)).toList();
            distribution = Optional.of(new Distribution(classified, languages));
        }
        return new Report(source.repositoryId(), source.branch(), source.commitId(), clock.instant(), statusOf(source), distribution);
    }

    private static Status statusOf(GitSourceInventory source) {
        return switch (source.status()) {
            case UNBORN -> Status.NO_COMMITS;
            case COMPLETE -> Status.MEASURED;
            case LIMIT_REACHED -> Status.LIMIT_REACHED;
        };
    }

    private static String language(GitSourceInventory.File file) {
        var attributes = file.attributes();
        if ("false".equalsIgnoreCase(attributes.get("linguist-detectable"))
                || Boolean.parseBoolean(attributes.get("linguist-vendored"))
                || Boolean.parseBoolean(attributes.get("linguist-generated"))
                || Boolean.parseBoolean(attributes.get("linguist-documentation"))) return null;
        String override = attributes.get("linguist-language");
        if (override != null) return BY_NAME.get(override.toLowerCase(Locale.ROOT));
        String name = file.path().substring(file.path().lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        return dot > 0 ? BY_EXTENSION.get(name.substring(dot + 1)) : BY_FILENAME.get(name);
    }

    public record Language(String name, long bytes) {}
    public enum Status { NO_COMMITS, MEASURED, LIMIT_REACHED }
    public record Distribution(long classifiedBytes, List<Language> languages) {
        public Distribution { languages = List.copyOf(languages); }
    }
    public record Report(UUID repositoryId, String branch, Optional<String> commitId, Instant computedAt,
            Status status, Optional<Distribution> distribution) {
        boolean describes(GitSourceInventory.Selection selection) {
            return repositoryId.equals(selection.repositoryId()) && branch.equals(selection.branch()) && commitId.equals(selection.commitId());
        }
    }
}
