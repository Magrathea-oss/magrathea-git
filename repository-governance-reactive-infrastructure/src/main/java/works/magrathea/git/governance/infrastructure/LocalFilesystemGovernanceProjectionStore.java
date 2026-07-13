package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.repository.application.GovernanceAuthoritySnapshot;
import works.magrathea.git.governance.repository.application.ProjectionRebuildReceipt;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReplaceDisposableGovernanceProjectionsPort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveDisposableGovernanceProjectionPort;

/** Disposable local-filesystem governance views rebuilt only from verified private authority. */
public final class LocalFilesystemGovernanceProjectionStore implements
        ReplaceDisposableGovernanceProjectionsPort,
        ResolveDisposableGovernanceProjectionPort,
        AutoCloseable {

    private static final String MANIFEST = "projection.manifest";

    private final Path projectionDirectory;
    private final Scheduler scheduler;

    public LocalFilesystemGovernanceProjectionStore(Path projectionDirectory) {
        this.projectionDirectory = projectionDirectory;
        this.scheduler = Schedulers.newBoundedElastic(2, 64, "governance-projection");
    }

    @Override
    public Mono<ProjectionRebuildReceipt> replaceWith(GovernanceAuthoritySnapshot verifiedAuthority) {
        return blocking(() -> replaceSynchronously(verifiedAuthority));
    }

    @Override
    public Mono<PublishedProfileVersion> resolveProjectedProfile(String family, String version) {
        return blocking(() -> decodeProfile(readRequired(
                projectionDirectory.resolve(profilePath(family, version)))));
    }

    @Override
    public Mono<RepositoryProfileBinding> resolveProjectedBinding(String repositoryId) {
        return blocking(() -> decodeBinding(readRequired(
                projectionDirectory.resolve(bindingCurrentPath(repositoryId)))));
    }

    @Override
    public Mono<String> projectionManifestHash() {
        return blocking(() -> hash(readRequired(projectionDirectory.resolve(MANIFEST))));
    }

    private ProjectionRebuildReceipt replaceSynchronously(GovernanceAuthoritySnapshot authority)
            throws IOException {
        Path parent = projectionDirectory.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path staging = parent.resolve(projectionDirectory.getFileName() + ".staging");
        Path previous = parent.resolve(projectionDirectory.getFileName() + ".previous");
        deleteRecursively(staging);
        deleteRecursively(previous);
        Files.createDirectories(staging);

        List<String> manifestLines = new ArrayList<>();
        List<PublishedProfileVersion> profiles = authority.profiles().stream()
                .sorted(Comparator.comparing(PublishedProfileVersion::family)
                        .thenComparing(PublishedProfileVersion::version))
                .toList();
        for (PublishedProfileVersion profile : profiles) {
            String encoded = encodeProfile(profile);
            writeAtomically(staging.resolve(profilePath(profile.family(), profile.version())), encoded);
            manifestLines.add("profile=" + safe(profile.family()) + "/" + safe(profile.version())
                    + "/" + profile.semanticHash());
        }

        Map<String, RepositoryProfileBinding> currentBindings = new HashMap<>();
        List<RepositoryProfileBinding> bindings = authority.bindings().stream()
                .sorted(Comparator.comparing(RepositoryProfileBinding::repositoryId)
                        .thenComparingLong(RepositoryProfileBinding::revision))
                .toList();
        for (RepositoryProfileBinding binding : bindings) {
            String encoded = encodeBinding(binding);
            writeAtomically(staging.resolve(bindingRevisionPath(binding)), encoded);
            currentBindings.put(binding.repositoryId(), binding);
            manifestLines.add("binding=" + safe(binding.repositoryId()) + "/" + binding.revision()
                    + "/" + safe(binding.family()) + "/" + safe(binding.version())
                    + "/" + binding.semanticHash());
        }
        for (RepositoryProfileBinding current : currentBindings.values().stream()
                .sorted(Comparator.comparing(RepositoryProfileBinding::repositoryId)).toList()) {
            writeAtomically(staging.resolve(bindingCurrentPath(current.repositoryId())),
                    encodeBinding(current));
        }

        String manifest = "authority=private-governance-git\n"
                + "projection=disposable\n"
                + String.join("\n", manifestLines) + "\n";
        writeAtomically(staging.resolve(MANIFEST), manifest);

        if (Files.exists(projectionDirectory)) {
            move(projectionDirectory, previous);
        }
        try {
            move(staging, projectionDirectory);
            deleteRecursively(previous);
        } catch (IOException failure) {
            if (Files.exists(previous) && !Files.exists(projectionDirectory)) {
                move(previous, projectionDirectory);
            }
            throw failure;
        }
        return new ProjectionRebuildReceipt(profiles.size(), bindings.size(), hash(manifest));
    }

    private static String profilePath(String family, String version) {
        return "compiled/" + safe(family) + "/" + safe(version) + "/snapshot";
    }

    private static String bindingRevisionPath(RepositoryProfileBinding binding) {
        return "bindings/" + safe(binding.repositoryId()) + "/revisions/"
                + binding.revision() + "/view";
    }

    private static String bindingCurrentPath(String repositoryId) {
        return "bindings/" + safe(repositoryId) + "/current";
    }

    private static String encodeProfile(PublishedProfileVersion profile) {
        Map<String, String> values = new HashMap<>();
        values.put("family", profile.family());
        values.put("version", profile.version());
        values.put("semanticHash", profile.semanticHash());
        values.put("sourceYaml", profile.sourceYaml());
        values.put("storageSchema", profile.storageSchema());
        values.put("compilerVersion", profile.compilerVersion());
        profile.normalizedSemanticFields().forEach(
                (key, value) -> values.put("semanticField." + key, value));
        return encode(values);
    }

    private static PublishedProfileVersion decodeProfile(String encoded) {
        Map<String, String> values = decode(encoded);
        Map<String, String> normalized = new HashMap<>();
        values.forEach((key, value) -> {
            if (key.startsWith("semanticField.")) {
                normalized.put(key.substring("semanticField.".length()), value);
            }
        });
        return new PublishedProfileVersion(
                values.get("family"), values.get("version"), values.get("semanticHash"),
                values.get("sourceYaml"), values.get("storageSchema"),
                values.get("compilerVersion"), normalized,
                CompiledPolicyPersistenceFields.decode(normalized)
                        .snapshot().compatibleUpgradeDeclarations());
    }

    private static String encodeBinding(RepositoryProfileBinding binding) {
        return encode(Map.of(
                "repositoryId", binding.repositoryId(),
                "revision", Long.toString(binding.revision()),
                "family", binding.family(),
                "version", binding.version(),
                "semanticHash", binding.semanticHash()));
    }

    private static RepositoryProfileBinding decodeBinding(String encoded) {
        Map<String, String> values = decode(encoded);
        return new RepositoryProfileBinding(
                values.get("repositoryId"), Long.parseLong(values.get("revision")),
                values.get("family"), values.get("version"), values.get("semanticHash"));
    }

    private static String encode(Map<String, String> values) {
        return values.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + safe(entry.getValue()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static Map<String, String> decode(String content) {
        Map<String, String> values = new HashMap<>();
        content.lines().filter(line -> !line.isBlank()).forEach(line -> {
            int separator = line.indexOf('=');
            if (separator < 1) {
                throw new IllegalStateException("Invalid disposable projection record");
            }
            values.put(line.substring(0, separator), unsafe(line.substring(separator + 1)));
        });
        return values;
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String unsafe(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static void writeAtomically(Path destination, String content) throws IOException {
        Files.createDirectories(destination.getParent());
        Path temporary = destination.resolveSibling(destination.getFileName() + ".tmp");
        Files.writeString(temporary, content, StandardCharsets.UTF_8);
        move(temporary, destination);
    }

    private static void move(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(source, destination);
        }
    }

    private static String readRequired(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new NoSuchElementException("Disposable governance projection not found");
        }
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    private static String hash(String content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> supplier) {
        return Mono.fromCallable(supplier::get).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
