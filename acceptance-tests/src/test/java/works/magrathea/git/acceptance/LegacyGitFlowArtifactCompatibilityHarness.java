package works.magrathea.git.acceptance;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Set;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;

/** Acceptance orchestration for the direct, raw-byte REQ-GOV-041 compatibility check. */
final class LegacyGitFlowArtifactCompatibilityHarness {

    private static final String RESOURCE =
            "/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml";
    private static final String FROZEN_SCHEMA = "magrathea.repository-governance.policy/v1";
    private static final String FROZEN_COMPILER = "magrathea.repository-governance.compiler/v1";
    private static final Set<String> FORBIDDEN_COLLABORATOR_MARKERS = Set.of(
            "Binding", "Publication", "Publish", "ProfileFamily", "BundledPolicyProfileLoader");

    private final StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
    private String expectedIdentity;
    private CompatibilityEvidence evidence;
    private String expectedDigest;
    private Integer expectedSize;
    private int resourceReads;
    private int validationCalls;

    void selectIdentity(String identity) {
        require(identity != null && identity.contains("@"), "an exact family@version identity");
        expectedIdentity = identity;
    }

    void checkRawSourceBytes() {
        require(expectedIdentity != null, "the legacy identity to be selected before checking");
        byte[] rawBytes = readDirectResource();
        PolicyYamlValidation validation = validate(rawBytes);
        if (!(validation instanceof PolicyYamlValidation.Passed passed)) {
            throw new AssertionError("Expected the packaged legacy artifact to pass public validation but was: "
                    + validation);
        }
        ValidatedPolicyProfile profile = passed.profile();
        requireEqual(expectedIdentity, profile.family() + "@" + profile.version(),
                "compiled legacy identity");
        evidence = new CompatibilityEvidence(
                RESOURCE,
                rawBytes,
                sha256(rawBytes),
                profile,
                resourceReads,
                validationCalls);
    }

    void verifyRawDigest(String digest) {
        CompatibilityEvidence checked = requireEvidence();
        expectedDigest = digest;
        requireEqual(digest, checked.sha256(), "raw artifact SHA-256");
    }

    void verifyRawSize(int size) {
        CompatibilityEvidence checked = requireEvidence();
        expectedSize = size;
        requireEqual(size, checked.rawBytes().length, "raw artifact byte size");
    }

    void verifyFrozenV1SchemaAndCompiler() {
        ValidatedPolicyProfile profile = requireEvidence().profile();
        requireEqual(FROZEN_SCHEMA, profile.compiledPolicy().snapshot().schemaId(),
                "frozen schema identity");
        requireEqual(FROZEN_COMPILER, profile.compiledPolicy().snapshot().compilerId(),
                "frozen compiler identity");
        requireEqual(FROZEN_SCHEMA, profile.normalizedSemanticFields().get("schema.apiVersion"),
                "normalized schema identity");
        requireEqual("RepositoryPolicy", profile.normalizedSemanticFields().get("schema.kind"),
                "normalized policy kind");
    }

    void verifyFrozenIdentityFirewall() {
        CompatibilityEvidence checked = requireEvidence();
        require(expectedDigest != null && expectedSize != null,
                "the exact digest and size to be asserted before firewall checks");
        String source = new String(checked.rawBytes(), StandardCharsets.UTF_8);

        byte[] commentAlteration = (source + "# altered source bytes\n")
                .getBytes(StandardCharsets.UTF_8);
        PolicyYamlValidation commentValidation = validate(commentAlteration);
        requireSameIdentityPass(commentValidation, "comment-only altered source");
        require(!matchesFrozenIdentity(commentAlteration),
                "different source bytes to be denied the frozen identity even when semantics still compile");

        requireRejected(addPolicyField(source, "supportFinishDeclarations: []"),
                PolicyRejectionReason.UNKNOWN_FIELD, "v1 supportFinishDeclarations");
        requireRejected(addPolicyField(source, "crossRepositoryIntegrations: []"),
                PolicyRejectionReason.UNKNOWN_FIELD, "v1 crossRepositoryIntegrations");
        requireRejected(addPolicyField(source, "refs: {}"),
                PolicyRejectionReason.UNKNOWN_FIELD, "v2 refs primitive under v1");
        requireRejected(addReintegrationField(source, """
                interactionRule:
                  activeType: release
                  behavior: REINTEGRATE
                  targetRoles: [production]
                  fallbackRef: refs/heads/develop
                """), PolicyRejectionReason.UNKNOWN_FIELD, "v1 interactionRule");
        requireRejected(addReintegrationField(source, """
                behavior:
                  mode: WHEN_ACTIVE
                  activeType: release
                  fallbackRef: refs/heads/develop
                  noActiveRef: refs/heads/develop
                """), PolicyRejectionReason.UNKNOWN_FIELD, "new reintegration behavior primitive under v1");
        requireRejected(replaceExact(source, FROZEN_SCHEMA,
                        "magrathea.repository-governance.policy/v3"),
                PolicyRejectionReason.SCHEMA_SHAPE, "schema v3 dispatch");
        requireRejected(replaceExact(source, FROZEN_SCHEMA,
                        "magrathea.repository-governance.policy/v99"),
                PolicyRejectionReason.SCHEMA_SHAPE, "arbitrary schema dispatch");
        requireRejected(replaceExact(source, "kind: RepositoryPolicy", "kind: GovernancePolicy"),
                PolicyRejectionReason.SCHEMA_SHAPE, "v1 kind firewall");

        requireRejected(completeDisabledV2Policy(),
                PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA, "frozen schema-v2 dispatch");
    }

    void verifyDirectCompatibilityBoundary() {
        CompatibilityEvidence checked = requireEvidence();
        requireEqual(RESOURCE, checked.sourceLocation(), "direct classpath source location");
        requireEqual(1, checked.resourceReadsAtCheck(), "direct raw resource read count");
        requireEqual(1, checked.validationCallsAtCheck(), "primary frozen-validator call count");
        Arrays.stream(LegacyGitFlowArtifactCompatibilityHarness.class.getDeclaredFields())
                .map(field -> field.getType().getSimpleName())
                .forEach(type -> FORBIDDEN_COLLABORATOR_MARKERS.forEach(marker ->
                        require(!type.contains(marker),
                                "compatibility harness collaborator type to exclude " + marker + ": " + type)));
    }

    private byte[] readDirectResource() {
        resourceReads++;
        try (InputStream stream = LegacyGitFlowArtifactCompatibilityHarness.class
                .getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new AssertionError("Missing packaged legacy artifact: " + RESOURCE);
            }
            return stream.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException("Unable to read packaged legacy artifact", failure);
        }
    }

    private PolicyYamlValidation validate(byte[] rawBytes) {
        validationCalls++;
        PolicyYamlValidation validation = validator
                .validate(new String(rawBytes, StandardCharsets.UTF_8))
                .block();
        if (validation == null) {
            throw new AssertionError("Expected a policy validation outcome");
        }
        return validation;
    }

    private void requireSameIdentityPass(PolicyYamlValidation validation, String description) {
        if (!(validation instanceof PolicyYamlValidation.Passed passed)) {
            throw new AssertionError("Expected " + description + " to remain semantically valid but was: "
                    + validation);
        }
        requireEqual(expectedIdentity, passed.profile().family() + "@" + passed.profile().version(),
                description + " identity");
    }

    private void requireRejected(
            String yaml,
            PolicyRejectionReason expectedReason,
            String description) {
        PolicyYamlValidation validation = validate(yaml.getBytes(StandardCharsets.UTF_8));
        if (!(validation instanceof PolicyYamlValidation.Rejected rejected)) {
            throw new AssertionError("Expected rejection for " + description + " but was: " + validation);
        }
        requireEqual(expectedReason, rejected.reason(), description + " rejection reason");
    }

    private boolean matchesFrozenIdentity(byte[] candidate) {
        return candidate.length == expectedSize
                && sha256(candidate).equals(expectedDigest);
    }

    private static String addPolicyField(String source, String field) {
        return replaceExact(source, "policy:\n", "policy:\n  " + field + "\n");
    }

    private static String addReintegrationField(String source, String fieldBlock) {
        String marker = "      reintegration:\n        integration: reintegration\n";
        String indented = fieldBlock.stripTrailing().lines()
                .map(line -> "        " + line)
                .reduce((left, right) -> left + "\n" + right)
                .orElseThrow();
        return replaceExact(source, marker,
                "      reintegration:\n" + indented + "\n        integration: reintegration\n");
    }

    private static String replaceExact(String source, String existing, String replacement) {
        int first = source.indexOf(existing);
        if (first < 0 || source.indexOf(existing, first + existing.length()) >= 0) {
            throw new AssertionError("Expected exactly one alteration point: " + existing);
        }
        return source.substring(0, first) + replacement + source.substring(first + existing.length());
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private CompatibilityEvidence requireEvidence() {
        if (evidence == null) {
            throw new AssertionError("Expected raw compatibility evidence");
        }
        return evidence;
    }

    private static String completeDisabledV2Policy() {
        return """
                apiVersion: magrathea.repository-governance.policy/v2
                kind: RepositoryPolicy
                metadata:
                  name: Frozen v2 dispatch probe
                  family: dispatch-probe
                  version: 2.0.0
                policy:
                  refs:
                    production: refs/heads/main
                    development: refs/heads/develop
                    defaultBranch: develop
                  lifecycles:
                    feature: {decision: DISABLED}
                    release: {decision: DISABLED}
                    hotfix: {decision: DISABLED}
                    support: {decision: DISABLED}
                  capabilities:
                    disposableRebuild: DISABLED
                    signedTagTrust: UNSIGNED
                    releaseHotfixInteraction: BLOCK_WHILE_RELEASE_ACTIVE
                    crossRepositoryIntegration: DISABLED
                    migration: {decision: DISABLED}
                """;
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private record CompatibilityEvidence(
            String sourceLocation,
            byte[] rawBytes,
            String sha256,
            ValidatedPolicyProfile profile,
            int resourceReadsAtCheck,
            int validationCallsAtCheck) {

        private CompatibilityEvidence {
            rawBytes = rawBytes.clone();
        }

        @Override
        public byte[] rawBytes() {
            return rawBytes.clone();
        }
    }
}
