package works.magrathea.git.acceptance.reqweb003;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Read-only deployment-output privacy assertions for the REQ-WEB-003 provenance registry. */
final class ReqWeb003DeployedProvenanceAssertions {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Set<String> TEXTUAL_EXTENSIONS =
            Set.of("html", "js", "css", "json", "svg");
    private static final Pattern DRIVE_LETTER_PATH =
            Pattern.compile("(?i)(?<![A-Za-z0-9])[A-Za-z]:[\\\\/]");
    private static final Pattern WINDOWS_USER_PATH = Pattern.compile(
            "(?i)(?:[A-Za-z]:[\\\\/]|\\\\\\\\[^\\\\/]+[\\\\/])Users[\\\\/]");
    private static final Pattern BACKSLASH_USER_ROOT = Pattern.compile(
            "(?i)(?:^|[^A-Za-z0-9])\\\\(?:Users|home|root|tmp|temp)\\\\");
    private static final Pattern FILE_URI =
            Pattern.compile("(?i)(?<![A-Za-z0-9])file:");
    private static final Pattern HOME_SHORTHAND =
            Pattern.compile("(?<![A-Za-z0-9])~[\\\\/]");
    private static final Pattern PARENT_TRAVERSAL =
            Pattern.compile("(?:^|[\\\\/])\\.\\.(?:[\\\\/]|$)");
    private static final Pattern PUBLIC_REFERENCE = Pattern.compile(
            "(?i)(?:https?://|(?:npm|pkg|urn):|@)[^\\s]+$");
    private static final Pattern EXACT_SHA_256 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern SAFE_PROJECT_NAME =
            Pattern.compile("[a-z][a-z0-9]*(?:-[a-z0-9]+)*");
    private static final Pattern SAFE_RELATIVE_SEGMENT =
            Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9._-]*[A-Za-z0-9])?");
    private static final Pattern URI_LIKE_AMBIGUITY =
            Pattern.compile("(?i)(?::|[?#]|%[0-9a-f]{2})");
    private static final Set<String> GENERIC_PATH_ROOTS = Set.of(
            "app", "assets", "build", "dev", "dist", "docs", "etc", "home",
            "icons", "mnt", "opt", "private", "proc", "public", "resources",
            "root", "run", "src", "srv", "sys", "target", "temp", "test",
            "tests", "tmp", "users", "usr", "var");

    private final Path repositoryRoot;
    private final Path frontendRoot;

    ReqWeb003DeployedProvenanceAssertions(Path repositoryRoot) {
        this.repositoryRoot = repositoryRoot.toAbsolutePath().normalize();
        this.frontendRoot = this.repositoryRoot.resolve("graphical-web-frontend").normalize();
        require(frontendRoot.startsWith(this.repositoryRoot)
                        && Files.isRegularFile(frontendRoot.resolve("package.json")),
                "The graphical frontend build root is unavailable");
    }

    void assertFreshlyRebuiltOutputsExposeNoPrivatePaths() {
        rebuild("build", "production dist");
        rebuild("build:visual-preview", "visual-preview dist");

        OutputScan production = scan("dist");
        OutputScan preview = scan("dist-visual-preview");
        assertCompleteTextualInventory(production);
        assertCompleteTextualInventory(preview);
        assertHashesPreserved(production);
        assertHashesPreserved(preview);

        List<Finding> findings = new ArrayList<>();
        findings.addAll(production.findings());
        findings.addAll(preview.findings());
        if (!findings.isEmpty()) {
            String safeFindings = findings.stream()
                    .map(Finding::safeDescription)
                    .reduce((left, right) -> left + "; " + right)
                    .orElseThrow();
            throw new AssertionError(
                    "Fresh deployed textual output provenance scan found "
                            + findings.size()
                            + " sanitized finding(s) across "
                            + (production.textualFiles().size()
                                    + preview.textualFiles().size())
                            + " hash-preserved HTML/JavaScript/CSS/JSON/SVG files: "
                            + safeFindings);
        }
    }

    private void rebuild(String script, String description) {
        Path log = null;
        Process process = null;
        try {
            log = Files.createTempFile(
                    Path.of(System.getProperty("java.io.tmpdir")),
                    "req-web-003-deployed-provenance-",
                    ".log");
            process = new ProcessBuilder("npm", "run", script)
                    .directory(frontendRoot.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(log.toFile())
                    .start();
            if (!process.waitFor(2, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new AssertionError("The fresh " + description + " build exceeded two minutes");
            }
            if (process.exitValue() != 0) {
                throw new AssertionError(
                        "The fresh " + description + " build failed with exit code "
                                + process.exitValue()
                                + "; private build output was not copied into the assertion");
            }
        } catch (IOException failure) {
            throw new AssertionError("The fresh " + description + " build could not start");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            throw new AssertionError("The fresh " + description + " build was interrupted");
        } finally {
            if (log != null) {
                try {
                    Files.deleteIfExists(log);
                } catch (IOException failure) {
                    throw new IllegalStateException(
                            "The temporary deployed-provenance build log could not be removed");
                }
            }
        }
    }

    private OutputScan scan(String deployment) {
        Path outputRoot = frontendRoot.resolve(deployment).normalize();
        require(outputRoot.startsWith(frontendRoot) && Files.isDirectory(outputRoot),
                "Fresh " + deployment + " output is unavailable");

        List<Path> textualFiles;
        try (var walked = Files.walk(outputRoot)) {
            textualFiles = walked
                    .filter(Files::isRegularFile)
                    .filter(ReqWeb003DeployedProvenanceAssertions::isTextualOutput)
                    .sorted(Comparator.comparing(path -> relative(outputRoot, path)))
                    .toList();
        } catch (IOException failure) {
            throw new AssertionError("Fresh " + deployment + " output could not be enumerated");
        }

        Map<String, String> hashes = new LinkedHashMap<>();
        Set<String> extensions = new LinkedHashSet<>();
        List<Finding> findings = new ArrayList<>();
        for (Path file : textualFiles) {
            String relativePath = relative(outputRoot, file);
            String extension = extension(file);
            extensions.add(extension);
            byte[] bytes = read(file, deployment, relativePath);
            hashes.put(relativePath, sha256(bytes));
            String text = new String(bytes, StandardCharsets.UTF_8);

            List<ExactSourcePath> exactSourcePaths = new ArrayList<>();
            if ("json".equals(extension)) {
                collectJsonProvenance(
                        parseJson(bytes, deployment, relativePath),
                        "unidentified-provenance-entry",
                        deployment,
                        exactSourcePaths,
                        findings);
            }
            List<Range> exactValueRanges = exactValueRanges(text, exactSourcePaths);
            List<String> deployedTextReasons = privateTextReasons(text, exactValueRanges);
            if (!deployedTextReasons.isEmpty()) {
                findings.add(new Finding(
                        deployment,
                        "not-applicable",
                        "deployed " + extension.toUpperCase(Locale.ROOT) + " textual output",
                        deployedTextReasons));
            }
        }
        return new OutputScan(
                deployment,
                outputRoot,
                textualFiles,
                Map.copyOf(hashes),
                Set.copyOf(extensions),
                List.copyOf(findings));
    }

    private void collectJsonProvenance(
            Object value,
            String inheritedSemanticId,
            String deployment,
            List<ExactSourcePath> exactSourcePaths,
            List<Finding> findings) {
        if (value instanceof Map<?, ?> map) {
            String semanticId = map.get("semanticId") instanceof String candidate
                            && !candidate.isBlank()
                    ? candidate
                    : inheritedSemanticId;
            if (map.containsKey("exactSourcePath")) {
                Object exactValue = map.get("exactSourcePath");
                if (exactValue instanceof String exactSourcePath) {
                    exactSourcePaths.add(new ExactSourcePath(semanticId, exactSourcePath));
                    List<String> reasons = exactSourcePathReasons(exactSourcePath);
                    if (!reasons.isEmpty()) {
                        findings.add(new Finding(
                                deployment,
                                semanticId,
                                "provenance exactSourcePath",
                                reasons));
                    }
                } else {
                    findings.add(new Finding(
                            deployment,
                            semanticId,
                            "provenance exactSourcePath",
                            List.of("field is not stable textual provenance")));
                }
                assertExactHashField(map, "sourceSha256", deployment, semanticId, findings);
                assertExactHashField(map, "localSha256", deployment, semanticId, findings);
            }
            for (Object nested : map.values()) {
                collectJsonProvenance(
                        nested, semanticId, deployment, exactSourcePaths, findings);
            }
        } else if (value instanceof List<?> list) {
            for (Object nested : list) {
                collectJsonProvenance(
                        nested,
                        inheritedSemanticId,
                        deployment,
                        exactSourcePaths,
                        findings);
            }
        }
    }

    private void assertExactHashField(
            Map<?, ?> provenance,
            String field,
            String deployment,
            String semanticId,
            List<Finding> findings) {
        if (!(provenance.get(field) instanceof String hash)
                || !EXACT_SHA_256.matcher(hash).matches()) {
            findings.add(new Finding(
                    deployment,
                    semanticId,
                    "provenance " + field,
                    List.of("field is not an exact lowercase SHA-256")));
        }
    }

    private List<String> exactSourcePathReasons(String value) {
        LinkedHashSet<String> reasons = new LinkedHashSet<>();
        if (value.isBlank()) reasons.add("blank source reference");
        if (value.startsWith("/")) reasons.add("leading slash");
        if (DRIVE_LETTER_PATH.matcher(value).find()) reasons.add("drive-letter path");
        if (WINDOWS_USER_PATH.matcher(value).find()
                || BACKSLASH_USER_ROOT.matcher(value).find()) {
            reasons.add("Windows or backslash user root");
        }
        if (value.contains("\\")) reasons.add("backslash path separator");
        if (PARENT_TRAVERSAL.matcher(value).find() || value.contains("..")) {
            reasons.add("parent traversal marker");
        }
        if (value.contains("~")) reasons.add("home-directory shorthand");
        if (FILE_URI.matcher(value).find()) reasons.add("file URI");
        if (value.contains("/home/")) reasons.add("/home/ directory segment");
        if (value.contains("/Users/")) reasons.add("/Users/ directory segment");
        if (value.contains("/root/")) reasons.add("/root/ directory segment");
        if (value.contains("/tmp/")) reasons.add("/tmp/ temporary path segment");
        if (containsCheckoutPrefix(value)) reasons.add("current checkout prefix");

        if (reasons.isEmpty()
                && !isStablePublicText(value)
                && !isCleanProjectQualifiedRelativeText(value)) {
            reasons.add("not stable public text or project-qualified relative text");
        }
        return List.copyOf(reasons);
    }

    private boolean isStablePublicText(String value) {
        return PUBLIC_REFERENCE.matcher(value).matches()
                || !value.contains("/")
                        && !value.contains("\\")
                        && !value.startsWith(".")
                        && !value.startsWith("~")
                        && !value.isBlank();
    }

    private boolean isCleanProjectQualifiedRelativeText(String value) {
        if (value.startsWith("/")
                || value.contains("\\")
                || value.contains("//")
                || value.endsWith("/")
                || URI_LIKE_AMBIGUITY.matcher(value).find()) {
            return false;
        }
        String[] segments = value.split("/", -1);
        if (segments.length < 3
                || !SAFE_PROJECT_NAME.matcher(segments[0]).matches()
                || GENERIC_PATH_ROOTS.contains(segments[0])) {
            return false;
        }
        return java.util.Arrays.stream(segments)
                .noneMatch(segment -> segment.isBlank()
                        || ".".equals(segment)
                        || "..".equals(segment)
                        || !SAFE_RELATIVE_SEGMENT.matcher(segment).matches());
    }

    private List<String> privateTextReasons(String text, List<Range> allowedRanges) {
        LinkedHashSet<String> reasons = new LinkedHashSet<>();
        addPatternReason(text, allowedRanges, Pattern.compile("/home/"),
                "/home/ directory segment", reasons);
        addPatternReason(text, allowedRanges, Pattern.compile("/Users/"),
                "/Users/ directory segment", reasons);
        addPatternReason(text, allowedRanges, Pattern.compile("/root/"),
                "/root/ directory segment", reasons);
        addPatternReason(text, allowedRanges, Pattern.compile("/(?:private/)?tmp/"),
                "temporary path segment", reasons);
        addPatternReason(text, allowedRanges, Pattern.compile("/var/folders/"),
                "private temporary path segment", reasons);
        addPatternReason(text, allowedRanges, DRIVE_LETTER_PATH,
                "drive-letter path", reasons);
        addPatternReason(text, allowedRanges, WINDOWS_USER_PATH,
                "Windows user path", reasons);
        addPatternReason(text, allowedRanges, BACKSLASH_USER_ROOT,
                "backslash user root", reasons);
        addPatternReason(text, allowedRanges, FILE_URI,
                "file URI", reasons);
        addPatternReason(text, allowedRanges, HOME_SHORTHAND,
                "home-directory shorthand", reasons);
        addLiteralReason(
                text,
                allowedRanges,
                repositoryRoot.toString(),
                "current checkout prefix",
                reasons);
        addLiteralReason(
                text,
                allowedRanges,
                repositoryRoot.toString().replace('/', '\\'),
                "current checkout prefix",
                reasons);
        return List.copyOf(reasons);
    }

    private static void addPatternReason(
            String text,
            List<Range> allowedRanges,
            Pattern pattern,
            String reason,
            Set<String> reasons) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            if (!insideAnyRange(matcher.start(), matcher.end(), allowedRanges)) {
                reasons.add(reason);
                return;
            }
        }
    }

    private static void addLiteralReason(
            String text,
            List<Range> allowedRanges,
            String literal,
            String reason,
            Set<String> reasons) {
        if (literal.isBlank()) return;
        int offset = text.indexOf(literal);
        while (offset >= 0) {
            int end = offset + literal.length();
            if (!insideAnyRange(offset, end, allowedRanges)) {
                reasons.add(reason);
                return;
            }
            offset = text.indexOf(literal, offset + 1);
        }
    }

    private static boolean insideAnyRange(int start, int end, List<Range> ranges) {
        return ranges.stream().anyMatch(range -> start >= range.start() && end <= range.end());
    }

    private static List<Range> exactValueRanges(
            String text, List<ExactSourcePath> exactSourcePaths) {
        List<Range> ranges = new ArrayList<>();
        for (ExactSourcePath sourcePath : exactSourcePaths) {
            addLiteralRanges(text, sourcePath.value(), ranges);
            try {
                addLiteralRanges(text, JSON.writeValueAsString(sourcePath.value()), ranges);
            } catch (Exception failure) {
                throw new AssertionError(
                        "A provenance exactSourcePath could not be safely bounded for scanning");
            }
        }
        return List.copyOf(ranges);
    }

    private static void addLiteralRanges(String text, String literal, List<Range> ranges) {
        if (literal.isEmpty()) return;
        int offset = text.indexOf(literal);
        while (offset >= 0) {
            ranges.add(new Range(offset, offset + literal.length()));
            offset = text.indexOf(literal, offset + 1);
        }
    }

    private void assertCompleteTextualInventory(OutputScan scan) {
        require(!scan.textualFiles().isEmpty()
                        && scan.extensions().equals(TEXTUAL_EXTENSIONS),
                "Fresh " + scan.deployment()
                        + " output was not exhaustively scanned as HTML/JavaScript/CSS/JSON/SVG");
    }

    private void assertHashesPreserved(OutputScan scan) {
        Map<String, String> after = new LinkedHashMap<>();
        for (Path file : scan.textualFiles()) {
            String relativePath = relative(scan.outputRoot(), file);
            after.put(relativePath, sha256(read(file, scan.deployment(), relativePath)));
        }
        require(scan.hashes().equals(after),
                "Fresh " + scan.deployment()
                        + " textual output hashes changed during read-only inspection");
    }

    private boolean containsCheckoutPrefix(String value) {
        return value.contains(repositoryRoot.toString())
                || value.contains(repositoryRoot.toString().replace('/', '\\'));
    }

    private static Object parseJson(byte[] bytes, String deployment, String relativePath) {
        try {
            return JSON.readValue(bytes, Object.class);
        } catch (Exception failure) {
            throw new AssertionError(
                    "Deployed JSON output is invalid: " + deployment + "/" + relativePath);
        }
    }

    private static byte[] read(Path file, String deployment, String relativePath) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException failure) {
            throw new AssertionError(
                    "Deployed textual output is unreadable: "
                            + deployment + "/" + relativePath);
        }
    }

    private static boolean isTextualOutput(Path path) {
        return TEXTUAL_EXTENSIONS.contains(extension(path));
    }

    private static String extension(Path path) {
        String name = path.getFileName().toString();
        int separator = name.lastIndexOf('.');
        return separator < 0 ? "" : name.substring(separator + 1).toLowerCase(Locale.ROOT);
    }

    private static String relative(Path root, Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }

    private static String sha256(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record ExactSourcePath(String semanticId, String value) {
    }

    private record Range(int start, int end) {
    }

    private record Finding(
            String deployment,
            String semanticId,
            String fieldCategory,
            List<String> reasons) {
        private Finding {
            reasons = List.copyOf(reasons);
        }

        String safeDescription() {
            return deployment + " semanticId=" + semanticId
                    + " field=" + fieldCategory
                    + " reason=" + String.join(", ", reasons);
        }
    }

    private record OutputScan(
            String deployment,
            Path outputRoot,
            List<Path> textualFiles,
            Map<String, String> hashes,
            Set<String> extensions,
            List<Finding> findings) {
        private OutputScan {
            textualFiles = List.copyOf(textualFiles);
            hashes = Map.copyOf(hashes);
            extensions = Set.copyOf(extensions);
            findings = List.copyOf(findings);
        }
    }
}
