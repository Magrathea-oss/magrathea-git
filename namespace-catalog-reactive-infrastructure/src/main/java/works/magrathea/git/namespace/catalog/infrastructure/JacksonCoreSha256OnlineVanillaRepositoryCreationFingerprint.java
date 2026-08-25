package works.magrathea.git.namespace.catalog.infrastructure;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import reactor.core.publisher.Mono;
import tools.jackson.core.JsonEncoding;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.json.JsonFactory;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort;

/**
 * Jackson Core canonical-JSON and SHA-256 infrastructure adapter for contract version 1.
 *
 * <p>The streaming generator writes the six admitted typed facts in fixed property order as one
 * compact UTF-8 object. The codec does not accept an idempotency key, allocated identifier, route,
 * authorization evidence, timestamp, configuration, or type metadata.</p>
 */
public final class JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint
        implements OnlineVanillaRepositoryCreationFingerprintPort {

    private final JsonFactory jsonFactory = new JsonFactory();

    @Override
    public Mono<Fingerprint> fingerprint(Facts facts) {
        Objects.requireNonNull(facts, "facts");
        return Mono.fromCallable(() -> {
            byte[] canonicalBytes = encode(facts);
            String digest = "sha256:%s".formatted(sha256Hex(canonicalBytes));
            return new Fingerprint(facts.contractVersion(), digest);
        });
    }

    private byte[] encode(Facts facts) {
        ByteArrayOutputStream canonicalBytes = new ByteArrayOutputStream(256);
        try (JsonGenerator generator =
                jsonFactory.createGenerator(canonicalBytes, JsonEncoding.UTF8)) {
            generator.writeStartObject();
            generator.writeStringProperty("operation", facts.operation().name());
            generator.writeNumberProperty("contractVersion", facts.contractVersion());
            generator.writeStringProperty("principalId", facts.principalId().toString());
            generator.writeStringProperty(
                    "parentGroupId", facts.parentGroupId().value().toString());
            generator.writeStringProperty("repositoryName", facts.repositoryName().value());
            generator.writeStringProperty("repositoryKind", facts.repositoryKind().name());
            generator.writeEndObject();
        }
        return canonicalBytes.toByteArray();
    }

    private static String sha256Hex(byte[] canonicalBytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonicalBytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("The required SHA-256 provider is unavailable", failure);
        }
    }
}
