package works.magrathea.git.acceptance.reqweb003;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpHeaders;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Small dependency-free Chrome DevTools Protocol client for REQ-WEB-003.
 *
 * <p>The client observes the real same-origin browser traffic and drives native
 * links, buttons, focus, and viewport changes. It never intercepts or fulfils an
 * API request, so repository facts continue to come from the live acceptance
 * handlers and their real SQLite/JGit adapters.</p>
 */
final class ReqWeb003CdpBrowser implements WebSocket.Listener, AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(20);

    private final Process process;
    private final Path profile;
    private final String product;
    private final AtomicLong ids = new AtomicLong();
    private final Map<Long, CompletableFuture<Map<String, Object>>> pending =
            new ConcurrentHashMap<>();
    private final List<String> failures = new CopyOnWriteArrayList<>();
    private final List<BrowserRequest> requests = new CopyOnWriteArrayList<>();
    private final List<String> resourceUrls = new CopyOnWriteArrayList<>();
    private final StringBuilder fragmentedText = new StringBuilder();
    private volatile WebSocket socket;

    private ReqWeb003CdpBrowser(
            Process process, Path profile, String product) {
        this.process = process;
        this.profile = profile;
        this.product = product;
    }

    static ReqWeb003CdpBrowser launch() {
        Path profile = null;
        Process process = null;
        try {
            profile = Files.createTempDirectory("req-web-003-chrome-");
            String chrome = Files.isExecutable(Path.of("/usr/bin/google-chrome-stable"))
                    ? "/usr/bin/google-chrome-stable"
                    : System.getenv("CHROME_BIN");
            require(chrome != null && Files.isExecutable(Path.of(chrome)),
                    "Google Chrome is unavailable for REQ-WEB-003");
            process = new ProcessBuilder(
                    chrome,
                    "--headless=new",
                    "--no-sandbox",
                    "--disable-dev-shm-usage",
                    "--disable-background-networking",
                    "--disable-component-update",
                    "--disable-default-apps",
                    "--disable-domain-reliability",
                    "--disable-features=Translate,OptimizationHints,MediaRouter",
                    "--disable-sync",
                    "--metrics-recording-only",
                    "--no-first-run",
                    "--no-default-browser-check",
                    "--force-color-profile=srgb",
                    "--remote-debugging-port=0",
                    "--user-data-dir=" + profile,
                    "about:blank")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            int port = waitForDebuggingPort(profile, process);
            HttpClient http = HttpClient.newHttpClient();
            Map<String, Object> version = getJson(http,
                    URI.create("http://127.0.0.1:" + port + "/json/version"), "GET");
            String blank = URLEncoder.encode("about:blank", StandardCharsets.UTF_8);
            Map<String, Object> target = getJson(http,
                    URI.create("http://127.0.0.1:" + port + "/json/new?" + blank), "PUT");
            ReqWeb003CdpBrowser browser = new ReqWeb003CdpBrowser(
                    process, profile, String.valueOf(version.get("Browser")));
            browser.socket = http.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create(String.valueOf(target.get("webSocketDebuggerUrl"))),
                            browser)
                    .get(10, TimeUnit.SECONDS);
            browser.enable();
            return browser;
        } catch (Exception failure) {
            if (process != null) {
                process.destroyForcibly();
            }
            deleteRecursively(profile);
            throw new IllegalStateException("Chrome could not start for REQ-WEB-003", failure);
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(
            WebSocket webSocket, CharSequence data, boolean last) {
        String complete = null;
        synchronized (fragmentedText) {
            fragmentedText.append(data);
            if (last) {
                complete = fragmentedText.toString();
                fragmentedText.setLength(0);
            }
        }
        if (complete != null) {
            handleMessage(complete);
        }
        webSocket.request(1);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        failures.add("CDP WebSocket error: " + error.getClass().getSimpleName());
        pending.values().forEach(future -> future.completeExceptionally(error));
    }

    void setViewport(int width, int height, boolean mobile) {
        command("Emulation.setDeviceMetricsOverride", Map.of(
                "width", width,
                "height", height,
                "deviceScaleFactor", 1,
                "mobile", mobile,
                "screenWidth", width,
                "screenHeight", height));
    }

    void navigate(String url) {
        command("Page.navigate", Map.of("url", url));
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(
                        "document.readyState === 'complete'")), "document readiness"),
                "Chrome did not finish navigation to " + url);
    }

    void reload() {
        command("Page.reload", Map.of("ignoreCache", true));
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(
                        "document.readyState === 'complete'")), "document reload"),
                "Chrome did not finish reloading the current page");
    }

    void waitForText(String text) {
        String quoted = quote(text);
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(
                        "document.body?.innerText.includes(" + quoted + ")")),
                        "text " + text),
                "Timed out waiting for text " + text + " at " + evaluate("location.href"));
    }

    void waitForExpression(String expression, String description) {
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(expression)), description),
                "Timed out waiting for " + description + " at " + evaluate("location.href"));
    }

    boolean waitFor(java.util.function.Supplier<Boolean> condition, String description) {
        long deadline = System.nanoTime() + COMMAND_TIMEOUT.toNanos() * 3;
        while (true) {
            try {
                if (Boolean.TRUE.equals(condition.get())) {
                    return true;
                }
            } catch (RuntimeException transientNavigationFailure) {
                if (!process.isAlive()) {
                    throw transientNavigationFailure;
                }
            }
            if (System.nanoTime() > deadline) {
                return false;
            }
            sleep(50);
        }
    }

    Object evaluate(String expression) {
        assertHealthy();
        Map<String, Object> result = command("Runtime.evaluate", Map.of(
                "expression", expression,
                "awaitPromise", true,
                "returnByValue", true,
                "userGesture", true));
        if (result.get("exceptionDetails") != null) {
            throw new IllegalStateException(
                    "Browser evaluation raised an exception: " + result.get("exceptionDetails"));
        }
        return map(result.get("result")).get("value");
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> evaluateMap(String expression) {
        Object value = evaluate(expression);
        if (!(value instanceof Map<?, ?>)) {
            throw new AssertionError("Expected browser map but observed " + value);
        }
        return (Map<String, Object>) value;
    }

    void pressKey(String key, String code, int virtualKeyCode) {
        command("Input.dispatchKeyEvent", Map.of(
                "type", "rawKeyDown",
                "key", key,
                "code", code,
                "windowsVirtualKeyCode", virtualKeyCode,
                "nativeVirtualKeyCode", virtualKeyCode));
        command("Input.dispatchKeyEvent", Map.of(
                "type", "keyUp",
                "key", key,
                "code", code,
                "windowsVirtualKeyCode", virtualKeyCode,
                "nativeVirtualKeyCode", virtualKeyCode));
    }

    void pressEnter() {
        pressKey("Enter", "Enter", 13);
    }

    void pressSpace() {
        pressKey(" ", "Space", 32);
    }

    void pressTab() {
        pressKey("Tab", "Tab", 9);
    }

    String product() {
        return product;
    }

    List<BrowserRequest> requests() {
        return List.copyOf(requests);
    }

    List<String> resourceUrls() {
        return List.copyOf(resourceUrls);
    }

    @Override
    public void close() {
        try {
            if (socket != null) {
                socket.abort();
            }
        } finally {
            process.destroy();
            try {
                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    process.waitFor(5, TimeUnit.SECONDS);
                }
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
            deleteRecursively(profile);
        }
    }

    private void enable() {
        command("Page.enable", Map.of());
        command("Runtime.enable", Map.of());
        command("Network.enable", Map.of());
        command("Network.setCacheDisabled", Map.of("cacheDisabled", true));
    }

    private void handleMessage(String raw) {
        try {
            Map<String, Object> message = jsonMap(raw);
            Object idValue = message.get("id");
            if (idValue instanceof Number number) {
                CompletableFuture<Map<String, Object>> future =
                        pending.remove(number.longValue());
                if (future != null) {
                    future.complete(message);
                }
                return;
            }
            String method = String.valueOf(message.get("method"));
            Map<String, Object> params = message.get("params") instanceof Map<?, ?>
                    ? map(message.get("params")) : Map.of();
            switch (method) {
                case "Network.requestWillBeSent" -> recordRequest(params);
                case "Runtime.exceptionThrown" -> failures.add(
                        "Chrome runtime exception: " + params.get("exceptionDetails"));
                default -> {
                }
            }
        } catch (Exception failure) {
            failures.add("CDP message failure: " + failure.getClass().getSimpleName());
        }
    }

    private void recordRequest(Map<String, Object> params) {
        Map<String, Object> request = map(params.get("request"));
        String url = String.valueOf(request.get("url"));
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ignored) {
            return;
        }
        Map<String, Object> headers = request.get("headers") instanceof Map<?, ?>
                ? map(request.get("headers")) : Map.of();
        boolean authorization = headers.keySet().stream()
                .anyMatch(name -> name.equalsIgnoreCase(HttpHeaders.AUTHORIZATION));
        String pathAndQuery = uri.getRawPath() == null ? "" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            pathAndQuery += "?" + uri.getRawQuery();
        }
        requests.add(new BrowserRequest(
                url,
                pathAndQuery,
                String.valueOf(request.get("method")),
                authorization));
        if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) {
            resourceUrls.add(url);
        }
    }

    private Map<String, Object> command(String method, Map<String, Object> params) {
        long id = ids.incrementAndGet();
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        pending.put(id, future);
        try {
            Map<String, Object> message = new LinkedHashMap<>();
            message.put("id", id);
            message.put("method", method);
            message.put("params", params);
            socket.sendText(JSON.writeValueAsString(message), true);
            Map<String, Object> result = future.get(
                    COMMAND_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            if (result.containsKey("error")) {
                throw new IllegalStateException(
                        "CDP " + method + " failed: " + result.get("error"));
            }
            return map(result.getOrDefault("result", Map.of()));
        } catch (TimeoutException failure) {
            pending.remove(id);
            throw new IllegalStateException("CDP " + method + " timed out", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("CDP " + method + " interrupted", failure);
        } catch (java.util.concurrent.ExecutionException failure) {
            throw new IllegalStateException("CDP " + method + " failed", failure.getCause());
        } catch (Exception failure) {
            throw new IllegalStateException("CDP " + method + " failed", failure);
        }
    }

    private void assertHealthy() {
        if (!failures.isEmpty()) {
            throw new IllegalStateException("Chrome reported acceptance failures: " + failures);
        }
    }

    private static Map<String, Object> getJson(
            HttpClient http, URI uri, String method) {
        try {
            HttpRequest request = "PUT".equals(method)
                    ? HttpRequest.newBuilder(uri).PUT(
                            HttpRequest.BodyPublishers.noBody()).build()
                    : HttpRequest.newBuilder(uri).GET().build();
            HttpResponse<String> response = http.send(
                    request, HttpResponse.BodyHandlers.ofString());
            require(response.statusCode() >= 200 && response.statusCode() < 300,
                    "CDP endpoint returned " + response.statusCode() + " for " + uri);
            return jsonMap(response.body());
        } catch (IOException failure) {
            throw new IllegalStateException("CDP endpoint probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("CDP endpoint probe interrupted", failure);
        }
    }

    private static int waitForDebuggingPort(Path profile, Process process) {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (System.nanoTime() < deadline) {
            Path file = profile.resolve("DevToolsActivePort");
            if (Files.isRegularFile(file)) {
                try {
                    List<String> lines = Files.readAllLines(file);
                    if (!lines.isEmpty()) {
                        return Integer.parseInt(lines.get(0).trim());
                    }
                } catch (Exception ignored) {
                    // Retry until Chrome has atomically completed the port file.
                }
            }
            if (!process.isAlive()) {
                throw new IllegalStateException("Chrome exited before its debugging port");
            }
            sleep(100);
        }
        throw new IllegalStateException("Chrome debugging port was unavailable");
    }

    private static String quote(String value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception failure) {
            throw new IllegalStateException("Browser text could not be quoted", failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new IllegalStateException("Expected a map but observed " + value);
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> jsonMap(String value) {
        try {
            return JSON.readValue(value, Map.class);
        } catch (Exception failure) {
            throw new IllegalStateException("CDP JSON is invalid", failure);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        }
    }

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException ignored) {
                    // Best-effort browser-profile cleanup.
                }
            });
        } catch (IOException ignored) {
            // Best-effort browser-profile cleanup.
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    record BrowserRequest(
            String url, String pathAndQuery, String method, boolean authorizationPresent) {
    }
}
