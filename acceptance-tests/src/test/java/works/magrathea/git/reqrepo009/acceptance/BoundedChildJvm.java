package works.magrathea.git.reqrepo009.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static works.magrathea.git.reqrepo009.acceptance.ReqRepo009Contract.require;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Shell-free, finite-output child-JVM transport used only by REQ-REPO-009 acceptance. */
final class BoundedChildJvm {

    private static final Duration PROCESS_TIMEOUT = Duration.ofSeconds(45);
    private static final Duration CLEANUP_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration DRAIN_TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_CLASSPATH_ENTRIES = 256;
    private static final int MAX_CLASSPATH_CHARACTERS = 131_072;
    private static final int MAX_SANITIZED_OUTPUT_CHARACTERS = 16_384;
    private static final int MAX_LINE_CHARACTERS = 2_048;
    private static final Set<String> MINIMAL_ENVIRONMENT_KEYS = Set.of("LANG", "LC_ALL", "TZ");

    private BoundedChildJvm() {
    }

    static CompletedChild run(
            ReqRepo009Contract.Phase phase,
            Path workingDirectory,
            Path dataDirectory,
            Path receiptFile,
            UUID correlation) throws Exception {
        require(phase != null && correlation != null, "The child launch oracle is incomplete");
        require(Files.isDirectory(workingDirectory, NOFOLLOW_LINKS),
                "The child working directory is unavailable");
        require(Files.isDirectory(dataDirectory, NOFOLLOW_LINKS),
                "The shared installation directory is unavailable");
        require(receiptFile.isAbsolute() && receiptFile.getParent().equals(workingDirectory),
                "The child receipt path is outside the acceptance oracle");

        Path javaExecutable = currentJavaExecutable();
        ClasspathEvidence classpath = boundedClasspath();
        List<String> command = List.of(
                javaExecutable.toString(),
                "-Dfile.encoding=UTF-8",
                "-Duser.language=en",
                "-Duser.country=US",
                "-Duser.timezone=UTC",
                "-cp",
                classpath.value(),
                SeparateJvmRepositoryRecoveryChild.class.getName(),
                phase.name(),
                dataDirectory.toString(),
                receiptFile.toString(),
                correlation.toString());
        require(command.size() == 12
                        && command.getFirst().equals(javaExecutable.toString())
                        && "-cp".equals(command.get(5))
                        && SeparateJvmRepositoryRecoveryChild.class.getName().equals(command.get(7)),
                "The direct child-JVM argument-vector shape changed");

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDirectory.toFile());
        Map<String, String> environment = builder.environment();
        environment.clear();
        environment.put("LANG", "C.UTF-8");
        environment.put("LC_ALL", "C.UTF-8");
        environment.put("TZ", "UTC");
        require(environment.keySet().equals(MINIMAL_ENVIRONMENT_KEYS),
                "The child environment is not the admitted minimal set");

        List<String> redactions = sensitiveLiterals(workingDirectory, dataDirectory, receiptFile);
        Process process = builder.start();
        Instant startInstant = processStartInstant(process);
        SanitizedDrain stdout = SanitizedDrain.start(process.getInputStream(), redactions);
        SanitizedDrain stderr = SanitizedDrain.start(process.getErrorStream(), redactions);
        DescendantMonitor descendants = DescendantMonitor.start(process);

        boolean completed = process.waitFor(PROCESS_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        boolean cleanupTermination = false;
        if (!completed) {
            cleanupTermination = true;
            process.destroy();
            if (!process.waitFor(CLEANUP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                process.waitFor(CLEANUP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            }
        }
        descendants.stopAndJoin();
        stdout.join();
        stderr.join();
        Instant exitInstant = Instant.now();

        require(completed, "The child JVM exceeded its finite execution bound");
        require(!process.isAlive(), "The child JVM remained alive after its execution bound");
        require(process.exitValue() == 0,
                "The child JVM failed with sanitized stdout=" + stdout.content()
                        + " and sanitized stderr=" + stderr.content());
        require(!cleanupTermination,
                "Child termination cleanup invalidated successful process evidence");
        require(!stdout.truncated() && !stderr.truncated(),
                "Child output exceeded its finite sanitized bound");
        require(stdout.failure() == null && stderr.failure() == null,
                "A child output stream could not be drained safely");
        Set<Long> survivingDescendants = descendants.survivingPids();
        require(survivingDescendants.isEmpty()
                        && process.descendants().noneMatch(ProcessHandle::isAlive),
                "The child JVM left a surviving descendant process");

        ReqRepo009Contract.ChildReceipt receipt = ReqRepo009Contract.readReceipt(receiptFile);
        require(receipt.phase() == phase
                        && receipt.pid() == process.pid()
                        && receipt.startInstant().equals(startInstant)
                        && receipt.correlation().equals(correlation),
                "The immutable child receipt does not match direct process evidence");
        require(receipt.classpathSha256().equals(classpath.sha256())
                        && receipt.classpathEntries() == classpath.entries(),
                "The child receipt does not match the bounded acceptance classpath");
        require(receipt.javaFeature() == Runtime.version().feature(),
                "The child did not use the current Java executable");

        return new CompletedChild(
                phase,
                process.pid(),
                startInstant,
                exitInstant,
                process.exitValue(),
                receipt,
                classpath.sha256(),
                classpath.entries(),
                Set.copyOf(environment.keySet()),
                stdout.content(),
                stderr.content(),
                cleanupTermination,
                survivingDescendants,
                command.size(),
                4);
    }

    private static Path currentJavaExecutable() throws IOException {
        Path configured = Path.of(System.getProperty("java.home"), "bin", "java")
                .toAbsolutePath()
                .normalize();
        require(Files.isRegularFile(configured, NOFOLLOW_LINKS) && Files.isExecutable(configured),
                "The current Java executable is unavailable");
        ProcessHandle.current().info().command().ifPresent(command -> {
            try {
                require(Files.isSameFile(configured, Path.of(command)),
                        "The child launcher is not the current Java executable");
            } catch (IOException failure) {
                throw new AssertionError("The current Java executable cannot be compared", failure);
            }
        });
        require(Runtime.version().feature() >= 21,
                "REQ-REPO-009 requires Java 21 or later process APIs");
        return configured;
    }

    private static ClasspathEvidence boundedClasspath() {
        String classpath = System.getProperty("surefire.test.class.path");
        if (classpath == null || classpath.isBlank()) {
            classpath = System.getProperty("java.class.path");
        }
        require(classpath != null
                        && !classpath.isBlank()
                        && classpath.length() <= MAX_CLASSPATH_CHARACTERS,
                "The Maven acceptance classpath is unavailable or unbounded");
        String[] elements = classpath.split(Pattern.quote(File.pathSeparator), -1);
        require(elements.length > 0 && elements.length <= MAX_CLASSPATH_ENTRIES,
                "The Maven acceptance classpath entry count is unbounded");
        int acceptanceTestEntries = 0;
        int omittedEmptyEntries = 0;
        int omittedAbsentModuleOutputs = 0;
        boolean bootstrapProductionEntry = false;
        List<String> admitted = new ArrayList<>();
        for (String element : elements) {
            if (element.isBlank()) {
                omittedEmptyEntries++;
                continue;
            }
            require(!element.contains("*"),
                    "The child classpath contains a wildcard entry");
            Path path = Path.of(element);
            require(path.isAbsolute(),
                    "The child classpath contains a relative entry");
            String stable = path.normalize().toString().replace('\\', '/');
            if (!Files.exists(path, NOFOLLOW_LINKS)) {
                require(stable.endsWith("/acceptance-tests/target/classes"),
                        "The child classpath contains an unavailable entry");
                omittedAbsentModuleOutputs++;
                continue;
            }
            require(Files.isDirectory(path, NOFOLLOW_LINKS)
                            || Files.isRegularFile(path, NOFOLLOW_LINKS),
                    "The child classpath contains an unsupported entry");
            admitted.add(path.toString());
            if (stable.endsWith("/acceptance-tests/target/test-classes")) {
                acceptanceTestEntries++;
            }
            if (stable.endsWith("/bootstrap-application/target/classes")) {
                bootstrapProductionEntry = true;
            }
            if (stable.endsWith("/target/test-classes")) {
                require(stable.endsWith("/acceptance-tests/target/test-classes"),
                        "The child classpath contains an unrelated module test output");
            }
        }
        require(omittedEmptyEntries <= 1
                        && omittedAbsentModuleOutputs <= 1
                        && !admitted.isEmpty()
                        && admitted.size() <= MAX_CLASSPATH_ENTRIES
                        && acceptanceTestEntries == 1
                        && bootstrapProductionEntry,
                "The child classpath does not contain the exact bounded acceptance boundary");
        String bounded = String.join(File.pathSeparator, admitted);
        require(bounded.length() <= MAX_CLASSPATH_CHARACTERS,
                "The admitted child classpath exceeds its character bound");
        return new ClasspathEvidence(
                bounded,
                ReqRepo009Contract.sha256(bounded.getBytes(StandardCharsets.UTF_8)),
                admitted.size());
    }

    private static Instant processStartInstant(Process process) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (System.nanoTime() < deadline) {
            Instant start = process.info().startInstant().orElse(null);
            if (start != null && !Instant.EPOCH.equals(start)) {
                return start;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("The child operating-system start instant is unavailable");
    }

    private static List<String> sensitiveLiterals(
            Path workingDirectory, Path dataDirectory, Path receiptFile) {
        List<String> values = new ArrayList<>();
        values.add(workingDirectory.toString());
        values.add(dataDirectory.toString());
        values.add(receiptFile.toString());
        values.add(ReqRepo009Contract.INSTALLATION_ID.toString());
        values.add(ReqRepo009Contract.PRINCIPAL_ID.toString());
        values.add(ReqRepo009Contract.ROOT_GROUP_ID.toString());
        values.add(ReqRepo009Contract.PARENT_GROUP_ID.toString());
        values.add(ReqRepo009Contract.REPOSITORY_ID.toString());
        values.add(ReqRepo009Contract.IDEMPOTENCY_KEY.toString());
        values.add(ReqRepo009Contract.LOCAL_ADMIN_CREDENTIAL_PHC);
        return List.copyOf(values);
    }

    record CompletedChild(
            ReqRepo009Contract.Phase phase,
            long pid,
            Instant startInstant,
            Instant exitInstant,
            int exitCode,
            ReqRepo009Contract.ChildReceipt receipt,
            String classpathSha256,
            int classpathEntries,
            Set<String> environmentKeys,
            String stdout,
            String stderr,
            boolean cleanupTermination,
            Set<Long> descendantPids,
            int argumentCount,
            int oracleArgumentCount) {

        CompletedChild {
            environmentKeys = Set.copyOf(environmentKeys);
            descendantPids = Set.copyOf(descendantPids);
        }

        boolean shellFreeCurrentJavaLaunch() {
            return exitCode == 0
                    && argumentCount == 12
                    && oracleArgumentCount == 4
                    && environmentKeys.equals(MINIMAL_ENVIRONMENT_KEYS)
                    && !cleanupTermination;
        }
    }

    private record ClasspathEvidence(String value, String sha256, int entries) {
    }

    private static final class DescendantMonitor {
        private final Process process;
        private final Map<Long, ProcessHandle> observed = new ConcurrentHashMap<>();
        private volatile boolean stop;
        private final Thread thread;

        private DescendantMonitor(Process process) {
            this.process = process;
            thread = Thread.ofVirtual()
                    .name("req-repo-009-descendant-monitor")
                    .start(this::monitor);
        }

        static DescendantMonitor start(Process process) {
            return new DescendantMonitor(process);
        }

        private void monitor() {
            while (!stop && process.isAlive()) {
                process.descendants()
                        .filter(ProcessHandle::isAlive)
                        .limit(17)
                        .forEach(descendant -> observed.putIfAbsent(descendant.pid(), descendant));
                if (observed.size() > 16) {
                    stop = true;
                    return;
                }
                try {
                    Thread.sleep(10L);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }

        void stopAndJoin() throws InterruptedException {
            stop = true;
            thread.interrupt();
            thread.join(DRAIN_TIMEOUT.toMillis());
            require(!thread.isAlive(), "The descendant monitor did not stop within its bound");
        }

        Set<Long> survivingPids() {
            return observed.values().stream()
                    .filter(ProcessHandle::isAlive)
                    .map(ProcessHandle::pid)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }
    }

    private static final class SanitizedDrain {
        private static final Pattern STACK_TRACE = Pattern.compile(
                "^(?:at\\s|Caused by:|Suppressed:|\\.\\.\\.\\s+\\d+\\s+more).*$");
        private static final Pattern UUID_TEXT = Pattern.compile(
                "(?i)\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b");
        private static final Pattern JDBC = Pattern.compile("(?i)jdbc:[^\\s]+", Pattern.UNICODE_CASE);
        private static final Pattern SECRET_ASSIGNMENT = Pattern.compile(
                "(?i)(bearer|password|credential|secret|token|private[-_ ]?key)"
                        + "\\s*[:=]\\s*[^\\s]+",
                Pattern.UNICODE_CASE);
        private static final Pattern ABSOLUTE_PATH = Pattern.compile(
                "(?<![A-Za-z0-9])/(?:[^\\s:]+/?)+");

        private final InputStream input;
        private final List<String> literalRedactions;
        private final StringBuilder retained = new StringBuilder();
        private volatile boolean truncated;
        private volatile IOException failure;
        private final Thread thread;

        private SanitizedDrain(InputStream input, List<String> literalRedactions) {
            this.input = input;
            this.literalRedactions = literalRedactions;
            thread = Thread.ofVirtual()
                    .name("req-repo-009-output-drain")
                    .start(this::drain);
        }

        static SanitizedDrain start(InputStream input, List<String> literalRedactions) {
            return new SanitizedDrain(input, literalRedactions);
        }

        private void drain() {
            try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                StringBuilder line = new StringBuilder();
                boolean lineOverflow = false;
                int value;
                while ((value = reader.read()) >= 0) {
                    if (value == '\n') {
                        retain(lineOverflow ? "<overlong-line-redacted>" : sanitize(line.toString()));
                        line.setLength(0);
                        lineOverflow = false;
                    } else if (line.length() < MAX_LINE_CHARACTERS) {
                        if (value != '\r') {
                            line.append((char) value);
                        }
                    } else {
                        lineOverflow = true;
                    }
                }
                if (!line.isEmpty() || lineOverflow) {
                    retain(lineOverflow ? "<overlong-line-redacted>" : sanitize(line.toString()));
                }
            } catch (IOException drainFailure) {
                failure = drainFailure;
            }
        }

        private String sanitize(String rawLine) {
            String sanitized = rawLine;
            for (String literal : literalRedactions) {
                sanitized = sanitized.replace(literal, "<redacted>");
            }
            String trimmed = sanitized.stripLeading();
            if (STACK_TRACE.matcher(trimmed).matches()) {
                return "<stack-trace-redacted>";
            }
            sanitized = JDBC.matcher(sanitized).replaceAll("<jdbc-redacted>");
            sanitized = SECRET_ASSIGNMENT.matcher(sanitized)
                    .replaceAll("<sensitive-assignment-redacted>");
            sanitized = UUID_TEXT.matcher(sanitized).replaceAll("<uuid-redacted>");
            sanitized = ABSOLUTE_PATH.matcher(sanitized).replaceAll("<path-redacted>");
            return sanitized;
        }

        private synchronized void retain(String line) {
            int remaining = MAX_SANITIZED_OUTPUT_CHARACTERS - retained.length();
            if (remaining <= 0 || line.length() + 1 > remaining) {
                truncated = true;
                return;
            }
            retained.append(line).append('\n');
        }

        void join() throws InterruptedException {
            thread.join(DRAIN_TIMEOUT.toMillis());
            require(!thread.isAlive(), "A child output drain did not finish within its bound");
        }

        synchronized String content() {
            return retained.toString();
        }

        boolean truncated() {
            return truncated;
        }

        IOException failure() {
            return failure;
        }
    }
}
