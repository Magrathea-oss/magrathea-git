package works.magrathea.git.web.experience.adapter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Builds RFC 9457 {@code application/problem+json} representations.
 *
 * <p>Produces a {@code Map<String, Object>} suitable for Spring WebFlux
 * {@code @ResponseBody} or {@code ServerResponse.bodyValue()}. Each problem
 * carries a stable {@code type}, {@code title}, {@code status}, safe
 * {@code detail}, and a per-response opaque {@code instance}. The optional
 * {@code errors} extension carries bounded validation shape entries.</p>
 */
public final class ProblemBuilder {

    private final Supplier<UUID> instanceIds;
    private String type;
    private String title;
    private Integer status;
    private String detail;
    private final List<Map<String, Object>> errors = new ArrayList<>();

    /** Creates production problems with a fresh opaque random instance UUID. */
    public ProblemBuilder() {
        this(UUID::randomUUID);
    }

    /**
     * Creates a builder with an injectable instance source.
     *
     * <p>This narrow seam supports deterministic byte-level response fixtures. Production callers
     * use the no-argument constructor and therefore retain fresh opaque random UUIDs.</p>
     */
    public ProblemBuilder(Supplier<UUID> instanceIds) {
        this.instanceIds = Objects.requireNonNull(instanceIds, "instanceIds");
    }

    /** Stable problem type URI, e.g. {@code urn:magrathea-git:problem:malformed-json}. */
    public ProblemBuilder type(String type) {
        this.type = type;
        return this;
    }

    /** Deterministic human-readable title for the problem type. */
    public ProblemBuilder title(String title) {
        this.title = title;
        return this;
    }

    /** HTTP response status code. */
    public ProblemBuilder status(int status) {
        this.status = status;
        return this;
    }

    /** Safe detail string without stack traces, paths, hashes, tokens, or secrets. */
    public ProblemBuilder detail(String detail) {
        this.detail = detail;
        return this;
    }

    /**
     * Adds an {@code errors[{pointer, code, message}]} extension entry for
     * Jakarta Validation shapes.
     */
    public ProblemBuilder error(String pointer, String code, String message) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("pointer", pointer);
        entry.put("code", code);
        entry.put("message", message);
        errors.add(entry);
        return this;
    }

    /** Builds the immutable problem representation. */
    public Map<String, Object> build() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", type);
        result.put("title", title);
        result.put("status", status);
        result.put("detail", detail);
        result.put("instance", "urn:uuid:"
                + Objects.requireNonNull(instanceIds.get(), "instanceId"));
        if (!errors.isEmpty()) {
            result.put("errors", List.copyOf(errors));
        }
        return Map.copyOf(result);
    }
}
