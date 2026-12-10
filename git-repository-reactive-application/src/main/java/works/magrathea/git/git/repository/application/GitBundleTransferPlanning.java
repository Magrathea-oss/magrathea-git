package works.magrathea.git.git.repository.application;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.GitBundleInspection.AdvertisedRef;
import works.magrathea.git.git.repository.application.GitBundleInspection.RefKind;
import works.magrathea.git.git.repository.application.GitBundleInspection.VerifiedPayload;

/** Compares verified source refs with an operator-captured native Git advertisement. */
public final class GitBundleTransferPlanning {
    public static final int MAX_ADVERTISEMENT_BYTES = 2 * 1024 * 1024;
    private static final int MAX_REFS = 10_000;
    private static final Pattern SHA1 = Pattern.compile("[0-9a-f]{40}");

    private final GitBundleInspection bundles;

    public GitBundleTransferPlanning(GitBundleInspection bundles) {
        this.bundles = Objects.requireNonNull(bundles, "bundles");
    }

    public Mono<Plan> plan(Path bundle, Path scratch, String expectedSha256, byte[] destinationAdvertisement) {
        return Mono.fromCallable(() -> parseDestination(destinationAdvertisement))
                .flatMap(destination -> bundles.verify(bundle, scratch)
                        .map(source -> compare(source, expectedSha256, destination)));
    }

    private static Plan compare(VerifiedPayload source, String expectedSha256, Map<String, String> destination) {
        if (!source.bundleSha256().equals(expectedSha256) || !source.inventory().objectFormat().equals("sha1")) {
            throw new IllegalArgumentException("Expected a verified SHA-1 source with the selected digest");
        }
        var sourceRefs = source.inventory().refs().stream().filter(ref -> ref.kind() != RefKind.HEAD).toList();
        if (sourceRefs.isEmpty()) throw new IllegalArgumentException("Expected at least one advertised source ref");

        var unmatched = new LinkedHashMap<>(destination);
        var matching = new ArrayList<AdvertisedRef>();
        var pending = new ArrayList<AdvertisedRef>();
        var conflicts = new ArrayList<Conflict>();
        for (var ref : sourceRefs) {
            String observed = unmatched.remove(ref.name());
            if (observed == null) {
                pending.add(ref);
            } else if (observed.equals(ref.objectId())) {
                matching.add(ref);
            } else {
                conflicts.add(new Conflict(ref.name(), ref.objectId(), observed, ConflictReason.DIFFERENT_OBJECT));
            }
        }
        unmatched.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                conflicts.add(new Conflict(entry.getKey(), null, entry.getValue(), ConflictReason.UNEXPECTED_REF)));
        if (!conflicts.isEmpty()) {
            return new Plan(source.bundleSha256(), Status.BLOCKED, matching, List.of(), conflicts);
        }
        return new Plan(source.bundleSha256(), pending.isEmpty() ? Status.COMPLETE : Status.READY,
                matching, pending, conflicts);
    }

    private static Map<String, String> parseDestination(byte[] bytes) throws CharacterCodingException {
        if (bytes.length > MAX_ADVERTISEMENT_BYTES || (bytes.length > 0 && bytes[bytes.length - 1] != '\n')) {
            throw new IllegalArgumentException("Expected a bounded, complete native ref advertisement");
        }
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        var refs = new LinkedHashMap<String, String>();
        var lines = text.lines().iterator();
        while (lines.hasNext()) {
            if (refs.size() == MAX_REFS) throw new IllegalArgumentException("Too many destination refs");
            String line = lines.next();
            int separator = line.indexOf('\t');
            if (separator != 40 || !SHA1.matcher(line.substring(0, separator)).matches()) {
                throw new IllegalArgumentException("Expected native SHA-1 ref rows");
            }
            String ref = line.substring(separator + 1);
            if (!ref.startsWith("refs/") || ref.length() == 5 || ref.contains("^")
                    || ref.chars().anyMatch(character -> character <= ' ' || character == 127)
                    || refs.putIfAbsent(ref, line.substring(0, separator)) != null) {
                throw new IllegalArgumentException("Expected unique direct native refs");
            }
        }
        return refs;
    }

    public enum Status { READY, COMPLETE, BLOCKED }

    public enum ConflictReason { DIFFERENT_OBJECT, UNEXPECTED_REF }

    public record Conflict(String name, String sourceObjectId, String destinationObjectId, ConflictReason reason) {}

    public record Plan(String bundleSha256, Status status, List<AdvertisedRef> matching, List<AdvertisedRef> pending,
                       List<Conflict> conflicts) {
        public Plan {
            matching = List.copyOf(matching);
            pending = List.copyOf(pending);
            conflicts = List.copyOf(conflicts);
        }
    }
}
