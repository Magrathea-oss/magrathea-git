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
import java.nio.file.FileVisitResult;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private static final Duration POINTER_LAYOUT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration POINTER_LAYOUT_SAMPLE = Duration.ofMillis(50);
    private static final int POINTER_LAYOUT_STABLE_SAMPLES = 4;

    private final Process process;
    private final Path profile;
    private final String product;
    private final AtomicLong ids = new AtomicLong();
    private final AtomicLong interactionIds = new AtomicLong();
    private final Map<Long, CompletableFuture<Map<String, Object>>> pending =
            new ConcurrentHashMap<>();
    private final Map<String, String> requestUrls = new ConcurrentHashMap<>();
    private final List<String> failures = new CopyOnWriteArrayList<>();
    private final List<BrowserRequest> requests = new CopyOnWriteArrayList<>();
    private final List<BrowserResponse> responses = new CopyOnWriteArrayList<>();
    private final List<NetworkFailure> networkFailures = new CopyOnWriteArrayList<>();
    private final List<ConsoleError> consoleErrors = new CopyOnWriteArrayList<>();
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
        return launch(Map.of());
    }

    static ReqWeb003CdpBrowser launch(Map<String, String> environment) {
        Path profile = null;
        Process process = null;
        try {
            profile = Files.createTempDirectory("req-web-003-chrome-");
            String chrome = Files.isExecutable(Path.of("/usr/bin/google-chrome-stable"))
                    ? "/usr/bin/google-chrome-stable"
                    : System.getenv("CHROME_BIN");
            require(chrome != null && Files.isExecutable(Path.of(chrome)),
                    "Google Chrome is unavailable for REQ-WEB-003");
            var builder = new ProcessBuilder(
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
                    .redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.environment().putAll(environment);
            process = builder.start();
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

    void setPhysicalViewport(int width, int height) {
        command("Emulation.clearDeviceMetricsOverride", Map.of());
        Map<String, Object> window = command("Browser.getWindowForTarget", Map.of());
        command("Browser.setWindowBounds", Map.of(
                "windowId", window.get("windowId"),
                "bounds", Map.of(
                        "windowState", "normal",
                        "width", width,
                        "height", height)));
    }

    void navigate(String url) {
        command("Page.navigate", Map.of("url", url));
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(
                        "document.readyState === 'complete'")), "document readiness"),
                "Chrome did not finish navigation to " + url);
    }

    void navigateWithStartupScript(String url, String source) {
        var registration = command("Page.addScriptToEvaluateOnNewDocument", Map.of("source", source));
        try {
            navigate(url);
            waitForExpression("location.href === " + quote(url) + " && document.readyState === 'complete'",
                    "direct navigation to the requested document");
        } finally {
            command("Page.removeScriptToEvaluateOnNewDocument", Map.of("identifier", registration.get("identifier")));
        }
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

    void setFileInput(String selector, Path... files) {
        var document = command("DOM.getDocument", Map.of("depth", 0));
        var root = (Map<?, ?>) document.get("root");
        var input = command("DOM.querySelector", Map.of("nodeId", root.get("nodeId"), "selector", selector));
        command("DOM.setFileInputFiles", Map.of("nodeId", input.get("nodeId"),
                "files", java.util.Arrays.stream(files).map(Path::toString).toList()));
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

    void allowClipboard(String origin) {
        command("Browser.grantPermissions", Map.of("origin", origin,
                "permissions", List.of("clipboardReadWrite", "clipboardSanitizedWrite")));
    }

    void allowDownloads(Path directory) {
        command("Browser.setDownloadBehavior", Map.of("behavior", "allow", "downloadPath", directory.toString()));
    }

    void screenshot(Path path) throws IOException {
        var result = command("Page.captureScreenshot", Map.of("format", "png", "captureBeyondViewport", false));
        Files.write(path, java.util.Base64.getDecoder().decode(String.valueOf(result.get("data"))));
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
        pressKey(key, code, virtualKeyCode, 0);
    }

    void pressKey(String key, String code, int virtualKeyCode, int modifiers) {
        String text = modifiers == 0 ? switch (key) {
            case "Enter" -> "\r";
            case " " -> " ";
            default -> "";
        } : "";
        command("Input.dispatchKeyEvent", Map.of(
                "type", text.isEmpty() ? "rawKeyDown" : "keyDown",
                "text", text,
                "key", key,
                "code", code,
                "modifiers", modifiers,
                "windowsVirtualKeyCode", virtualKeyCode,
                "nativeVirtualKeyCode", virtualKeyCode));
        command("Input.dispatchKeyEvent", Map.of(
                "type", "keyUp",
                "key", key,
                "code", code,
                "modifiers", modifiers,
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

    PointerActivation physicalClick(String targetExpression, String actionLabel) {
        return physicalClick(targetExpression, actionLabel, 0);
    }

    PointerActivation physicalClick(String targetExpression, String actionLabel, int modifiers) {
        scrollTargetIntoViewport(targetExpression, actionLabel);
        String probe = "__reqWeb003Pointer" + interactionIds.incrementAndGet();
        String sampleUntilStable = """
                (async () => {
                  const actionableSelector = [
                    'a[href]', 'button', 'input', 'select', 'textarea',
                    '[role="button"]', '[role="link"]', '[role="treeitem"]',
                    '[tabindex]:not([tabindex="-1"])'
                  ].join(',');
                  const normalize = (value) => String(value ?? '')
                    .replace(/\\s+/g, ' ').trim();
                  const resolveTarget = () => {
                    const node = (%s);
                    if (!(node instanceof Element)) return null;
                    const control = node.matches(actionableSelector)
                      ? node
                      : (node.closest(actionableSelector) ?? node);
                    const box = control.getBoundingClientRect();
                    const nodeStyle = getComputedStyle(node);
                    const controlStyle = getComputedStyle(control);
                    const text = normalize(control.textContent);
                    return {
                      node,
                      control,
                      box,
                      visible: node.isConnected && control.isConnected
                        && box.width > 0 && box.height > 0
                        && nodeStyle.visibility !== 'hidden'
                        && nodeStyle.display !== 'none'
                        && controlStyle.visibility !== 'hidden'
                        && controlStyle.display !== 'none',
                      withinViewport: box.left >= 0 && box.right <= innerWidth
                        && box.top >= 4 && box.bottom <= innerHeight - 4,
                      description: {
                        tag: node.tagName,
                        controlTag: control.tagName,
                        text,
                        role: control.getAttribute('role')
                          ?? (control.tagName === 'A' ? 'link'
                            : (control.tagName === 'BUTTON' ? 'button' : 'generic')),
                        accessibleName: normalize(
                          control.getAttribute('aria-label') ?? text),
                        href: control.getAttribute('href') ?? '',
                        widgetId: control.getAttribute('data-widget-id')
                          ?? node.getAttribute('data-widget-id') ?? '',
                        entryName: control.getAttribute('data-entry-name')
                          ?? node.getAttribute('data-entry-name') ?? '',
                        pullRequestId: control.getAttribute('data-pull-request-id')
                          ?? node.getAttribute('data-pull-request-id') ?? '',
                        repositoryId: control.getAttribute('data-repository-id')
                          ?? node.getAttribute('data-repository-id') ?? '',
                        ariaCurrent: control.getAttribute('aria-current') ?? '',
                        ariaDisabled: control.getAttribute('aria-disabled') ?? '',
                        actionable: control.matches(actionableSelector)
                      }
                    };
                  };
                  const identityFields = [
                    'tag', 'controlTag', 'text', 'role', 'accessibleName', 'href',
                    'widgetId', 'entryName', 'pullRequestId', 'repositoryId',
                    'ariaCurrent', 'ariaDisabled', 'actionable'
                  ];
                  const sameIdentity = (left, right) => identityFields
                    .every((field) => left[field] === right[field]);
                  const sameGeometry = (left, right) =>
                    Math.abs(left.box.x - right.box.x) <= 0.25
                    && Math.abs(left.box.y - right.box.y) <= 0.25
                    && Math.abs(left.box.width - right.box.width) <= 0.25
                    && Math.abs(left.box.height - right.box.height) <= 0.25;
                  const admittedSample = (sample) => sample != null
                    && sample.visible
                    && sample.withinViewport
                    && sample.description.accessibleName.length > 0
                    && (document.fonts == null
                      || document.fonts.status === 'loaded');
                  const deadline = performance.now() + %d;
                  let previous = null;
                  let admitted = null;
                  let stableSamples = 0;
                  while (performance.now() <= deadline && admitted == null) {
                    await new Promise((resolve) => setTimeout(resolve, %d));
                    const current = resolveTarget();
                    if (admittedSample(current) && previous != null
                        && sameIdentity(previous.description, current.description)
                        && sameGeometry(previous, current)) {
                      stableSamples += 1;
                    } else {
                      stableSamples = admittedSample(current) ? 1 : 0;
                    }
                    previous = admittedSample(current) ? current : null;
                    if (stableSamples >= %d) {
                      const recomputed = resolveTarget();
                      if (admittedSample(recomputed)
                          && sameIdentity(
                            current.description,
                            recomputed.description)
                          && sameGeometry(current, recomputed)) {
                        admitted = recomputed;
                      } else {
                        previous = admittedSample(recomputed) ? recomputed : null;
                        stableSamples = previous == null ? 0 : 1;
                      }
                    }
                  }
                  if (admitted == null) {
                    const current = resolveTarget();
                    return {
                      found: current != null,
                      layoutStable: false,
                      stableSamples,
                      fontStatus: document.fonts?.status,
                      visible: current?.visible ?? false,
                      withinViewport: current?.withinViewport ?? false,
                      box: current?.box.toJSON(),
                      viewport: { width: innerWidth, height: innerHeight, scrollY },
                      ...(current?.description ?? {})
                    };
                  }

                  const probe = %s;
                  const box = admitted.box;
                  const x = box.left + box.width / 2;
                  const y = box.top + box.height / 2;
                  const hit = document.elementFromPoint(x, y);
                  window[probe] = null;
                  document.addEventListener('click', (event) => {
                    const current = resolveTarget();
                    const path = event.composedPath();
                    const sameLabelledTarget = current != null
                      && sameIdentity(admitted.description, current.description);
                    const currentPathMatched = current != null
                      && (path.includes(current.node) || path.includes(current.control));
                    window[probe] = {
                      trusted: event.isTrusted,
                      targetMatched: sameLabelledTarget && currentPathMatched,
                      sameLabelledTarget,
                      currentPathMatched,
                      targetReplaced: current != null && current.node !== admitted.node,
                      controlReplaced: current != null
                        && current.control !== admitted.control,
                      eventTarget: event.target?.tagName ?? '',
                      detail: event.detail
                    };
                  }, { capture: true, once: true });
                  return {
                    found: true,
                    layoutStable: true,
                    stableSamples,
                    visible: admitted.visible,
                    hitWithinTarget: hit === admitted.node
                      || admitted.node.contains(hit)
                      || hit === admitted.control
                      || admitted.control.contains(hit),
                    hitTag: hit?.tagName ?? '',
                    x, y, width: box.width, height: box.height,
                    ...admitted.description
                  };
                })()
                """.formatted(
                        targetExpression,
                        POINTER_LAYOUT_TIMEOUT.toMillis(),
                        POINTER_LAYOUT_SAMPLE.toMillis(),
                        POINTER_LAYOUT_STABLE_SAMPLES,
                        quote(probe));
        Map<String, Object> target = evaluateMap(sampleUntilStable);
        if (Boolean.TRUE.equals(target.get("visible")) && Boolean.FALSE.equals(target.get("withinViewport"))) {
            scrollTargetIntoViewport(targetExpression, actionLabel);
            target = evaluateMap(sampleUntilStable);
        }
        require(Boolean.TRUE.equals(target.get("found")),
                "Chrome could not find pointer target " + actionLabel + ": " + target);
        require(Boolean.TRUE.equals(target.get("layoutStable")),
                "Pointer target layout did not become stable for "
                        + actionLabel + ": " + target);
        require(Boolean.TRUE.equals(target.get("visible")),
                "Pointer target is not visible: " + actionLabel);
        require(Boolean.TRUE.equals(target.get("hitWithinTarget")),
                "Pointer hit testing was intercepted for " + actionLabel
                        + " by " + target.get("hitTag"));

        double x = number(target.get("x"));
        double y = number(target.get("y"));
        command("Input.dispatchMouseEvent", Map.of(
                "type", "mousePressed", "x", x, "y", y,
                "button", "left", "buttons", 1, "clickCount", 1, "modifiers", modifiers));
        command("Input.dispatchMouseEvent", Map.of(
                "type", "mouseReleased", "x", x, "y", y,
                "button", "left", "buttons", 0, "clickCount", 1, "modifiers", modifiers));

        String probeExpression = "window[" + quote(probe) + "] != null";
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(probeExpression)),
                        "trusted pointer event for " + actionLabel),
                "Chrome did not observe a pointer click for " + actionLabel);
        Map<String, Object> event = evaluateMap(
                "window[" + quote(probe) + "]");
        require(Boolean.TRUE.equals(event.get("trusted")),
                "Pointer click was not trusted for " + actionLabel);
        require(Boolean.TRUE.equals(event.get("sameLabelledTarget"))
                        && Boolean.TRUE.equals(event.get("currentPathMatched"))
                        && Boolean.TRUE.equals(event.get("targetMatched")),
                "Pointer click did not resolve through its labelled target for "
                        + actionLabel + ": " + event);
        return new PointerActivation(
                actionLabel,
                String.valueOf(target.get("tag")),
                String.valueOf(target.get("text")),
                String.valueOf(target.get("role")),
                String.valueOf(target.get("accessibleName")),
                String.valueOf(target.get("ariaCurrent")),
                String.valueOf(target.get("ariaDisabled")),
                number(target.get("width")),
                number(target.get("height")),
                true,
                true);
    }

    KeyboardActivation keyboardActivate(String targetExpression, String actionLabel) {
        for (int tab = 0; tab < 96; tab++) {
            if (Boolean.TRUE.equals(evaluate("""
                    (() => {
                      const node = (%s);
                      return node instanceof Element && document.activeElement === node;
                    })()
                    """.formatted(targetExpression)))) {
                return activateFocusedTarget(targetExpression, actionLabel);
            }
            pressTab();
            sleep(20);
        }
        throw new AssertionError(
                "Keyboard Tab order did not reach " + actionLabel);
    }

    ObservationCheckpoint markObservations() {
        return new ObservationCheckpoint(
                requests.size(), responses.size(), networkFailures.size(), consoleErrors.size());
    }

    ActionObservations observationsSince(ObservationCheckpoint checkpoint) {
        return new ActionObservations(
                copySince(requests, checkpoint.requestIndex()),
                copySince(responses, checkpoint.responseIndex()),
                copySince(networkFailures, checkpoint.networkFailureIndex()),
                copySince(consoleErrors, checkpoint.consoleErrorIndex()));
    }

    void back() {
        navigateHistoryBy(-1);
    }

    void forward() {
        navigateHistoryBy(1);
    }

    void setPageScaleFactor(double factor) {
        command("Emulation.setPageScaleFactor", Map.of("pageScaleFactor", factor));
    }

    int directEventListenerCount(String targetExpression) {
        Map<String, Object> evaluated = command("Runtime.evaluate", Map.of(
                "expression", "(" + targetExpression + ")",
                "returnByValue", false));
        Map<String, Object> result = map(evaluated.get("result"));
        String objectId = String.valueOf(result.get("objectId"));
        require(!"null".equals(objectId) && !"null".equals(String.valueOf(result.get("subtype"))),
                "Event-listener target is unavailable");
        try {
            Map<String, Object> listeners = command(
                    "DOMDebugger.getEventListeners", Map.of("objectId", objectId));
            Object value = listeners.get("listeners");
            return value instanceof List<?> list ? list.size() : 0;
        } finally {
            command("Runtime.releaseObject", Map.of("objectId", objectId));
        }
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
        command("Log.enable", Map.of());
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
                case "Network.responseReceived" -> recordResponse(params);
                case "Network.loadingFailed" -> recordNetworkFailure(params);
                case "Runtime.consoleAPICalled" -> recordConsoleCall(params);
                case "Log.entryAdded" -> recordLogEntry(params);
                case "Runtime.exceptionThrown" -> {
                    String details = String.valueOf(params.get("exceptionDetails"));
                    failures.add("Chrome runtime exception: " + details);
                    consoleErrors.add(new ConsoleError("exception", details));
                }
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
        String requestId = String.valueOf(params.get("requestId"));
        requestUrls.put(requestId, url);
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
        String pathAndQuery = pathAndQuery(uri);
        requests.add(new BrowserRequest(
                url,
                pathAndQuery,
                String.valueOf(request.get("method")),
                authorization));
        if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) {
            resourceUrls.add(url);
        }
    }

    private void recordResponse(Map<String, Object> params) {
        Map<String, Object> response = map(params.get("response"));
        String url = String.valueOf(response.get("url"));
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ignored) {
            return;
        }
        Object status = response.get("status");
        responses.add(new BrowserResponse(
                url,
                pathAndQuery(uri),
                status instanceof Number number ? number.intValue() : -1,
                String.valueOf(response.getOrDefault("mimeType", ""))));
    }

    private void recordNetworkFailure(Map<String, Object> params) {
        String requestId = String.valueOf(params.get("requestId"));
        networkFailures.add(new NetworkFailure(
                requestUrls.getOrDefault(requestId, "unknown"),
                String.valueOf(params.getOrDefault("errorText", "unknown")),
                Boolean.TRUE.equals(params.get("canceled"))));
    }

    private void recordConsoleCall(Map<String, Object> params) {
        String type = String.valueOf(params.get("type"));
        if (!Set.of("error", "assert").contains(type)) {
            return;
        }
        Object arguments = params.get("args");
        String message = arguments instanceof List<?> list
                ? list.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(" "))
                : String.valueOf(arguments);
        consoleErrors.add(new ConsoleError(type, message));
    }

    private void recordLogEntry(Map<String, Object> params) {
        Map<String, Object> entry = map(params.get("entry"));
        if ("error".equals(String.valueOf(entry.get("level")))) {
            consoleErrors.add(new ConsoleError(
                    "log", String.valueOf(entry.getOrDefault("text", entry))));
        }
    }

    private static String pathAndQuery(URI uri) {
        String result = uri.getRawPath() == null ? "" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            result += "?" + uri.getRawQuery();
        }
        return result;
    }

    private KeyboardActivation activateFocusedTarget(
            String targetExpression, String actionLabel) {
        String probe = "__reqWeb003Keyboard" + interactionIds.incrementAndGet();
        Map<String, Object> focus = evaluateMap("""
                (() => {
                  const node = (%s);
                  const probe = %s;
                  if (!(node instanceof Element) || document.activeElement !== node) {
                    return { active: false };
                  }
                  const style = getComputedStyle(node);
                  const text = node.textContent.replace(/\\s+/g, ' ').trim();
                  const role = node.getAttribute('role')
                    ?? (node.tagName === 'A' ? 'link'
                      : (node.tagName === 'BUTTON' ? 'button' : 'generic'));
                  window[probe] = { keyDown: null, click: null };
                  node.addEventListener('keydown', (event) => {
                    window[probe].keyDown = {
                      trusted: event.isTrusted,
                      key: event.key,
                      targetMatched: event.target === node
                    };
                  }, { capture: true, once: true });
                  node.addEventListener('click', (event) => {
                    window[probe].click = {
                      trusted: event.isTrusted,
                      targetMatched: event.composedPath().includes(node)
                    };
                  }, { capture: true, once: true });
                  return {
                    active: true,
                    focusVisible: node.matches(':focus-visible'),
                    outlineStyle: style.outlineStyle,
                    outlineWidth: style.outlineWidth,
                    outlineColor: style.outlineColor,
                    boxShadow: style.boxShadow,
                    backgroundColor: style.backgroundColor,
                    tag: node.tagName,
                    text,
                    role,
                    accessibleName: node.getAttribute('aria-label') ?? text,
                    ariaCurrent: node.getAttribute('aria-current') ?? '',
                    ariaDisabled: node.getAttribute('aria-disabled') ?? ''
                  };
                })()
                """.formatted(targetExpression, quote(probe)));
        require(Boolean.TRUE.equals(focus.get("active")),
                "Keyboard target was not focused: " + actionLabel);
        pressEnter();
        String probeExpression = "window[" + quote(probe) + "]";
        require(waitFor(() -> Boolean.TRUE.equals(evaluate(
                        probeExpression + ".keyDown != null"
                                + " && " + probeExpression + ".click != null")),
                        "trusted keyboard activation for " + actionLabel),
                "Chrome did not observe keyboard activation for " + actionLabel);
        Map<String, Object> event = evaluateMap(probeExpression);
        Map<String, Object> keyDown = map(event.get("keyDown"));
        Map<String, Object> click = map(event.get("click"));
        require(Boolean.TRUE.equals(keyDown.get("trusted"))
                        && Boolean.TRUE.equals(keyDown.get("targetMatched"))
                        && "Enter".equals(keyDown.get("key")),
                "Keyboard input was not a trusted Enter event for " + actionLabel);
        require(Boolean.TRUE.equals(click.get("trusted"))
                        && Boolean.TRUE.equals(click.get("targetMatched")),
                "Keyboard activation did not produce a trusted click for " + actionLabel);
        return new KeyboardActivation(
                actionLabel,
                String.valueOf(focus.get("tag")),
                String.valueOf(focus.get("text")),
                String.valueOf(focus.get("role")),
                String.valueOf(focus.get("accessibleName")),
                String.valueOf(focus.get("ariaCurrent")),
                String.valueOf(focus.get("ariaDisabled")),
                Boolean.TRUE.equals(focus.get("focusVisible")),
                String.valueOf(focus.get("outlineStyle")),
                String.valueOf(focus.get("outlineWidth")),
                String.valueOf(focus.get("outlineColor")),
                String.valueOf(focus.get("boxShadow")),
                String.valueOf(focus.get("backgroundColor")),
                true,
                true);
    }

    private void scrollTargetIntoViewport(String targetExpression, String actionLabel) {
        for (int attempt = 0; attempt < 12; attempt++) {
            Map<String, Object> geometry = evaluateMap("""
                    (() => {
                      const actionableSelector = [
                        'a[href]', 'button', 'input', 'select', 'textarea',
                        '[role="button"]', '[role="link"]', '[role="treeitem"]',
                        '[tabindex]:not([tabindex="-1"])'
                      ].join(',');
                      const node = (%s);
                      if (!(node instanceof Element)) return { found: false };
                      const control = node.matches(actionableSelector)
                        ? node
                        : (node.closest(actionableSelector) ?? node);
                      const box = control.getBoundingClientRect();
                      return { found: true, top: box.top, bottom: box.bottom,
                        left: box.left, right: box.right, width: box.width,
                        height: box.height, viewportWidth: innerWidth,
                        viewportHeight: innerHeight };
                    })()
                    """.formatted(targetExpression));
            require(Boolean.TRUE.equals(geometry.get("found")),
                    "Chrome could not find pointer target " + actionLabel);
            double top = number(geometry.get("top"));
            double bottom = number(geometry.get("bottom"));
            double left = number(geometry.get("left"));
            double right = number(geometry.get("right"));
            double viewportWidth = number(geometry.get("viewportWidth"));
            double viewportHeight = number(geometry.get("viewportHeight"));
            require(left >= 0 && right <= viewportWidth,
                    "Pointer target is horizontally clipped: " + actionLabel);
            if (top >= 4 && bottom <= viewportHeight - 4) {
                return;
            }
            double delta = top < 4
                    ? Math.max(-600, top - 24)
                    : Math.min(600, bottom - viewportHeight + 24);
            command("Input.dispatchMouseEvent", Map.of(
                    "type", "mouseWheel",
                    "x", viewportWidth / 2,
                    "y", viewportHeight / 2,
                    "deltaX", 0,
                    "deltaY", delta));
            sleep(100);
        }
        throw new AssertionError(
                "Physical wheel input could not reveal pointer target " + actionLabel);
    }

    private void navigateHistoryBy(int offset) {
        Map<String, Object> history = command("Page.getNavigationHistory", Map.of());
        int current = ((Number) history.get("currentIndex")).intValue();
        Object rawEntries = history.get("entries");
        require(rawEntries instanceof List<?>, "Chrome navigation history is unavailable");
        List<?> entries = (List<?>) rawEntries;
        int target = current + offset;
        require(target >= 0 && target < entries.size(),
                "Chrome cannot navigate history by " + offset);
        Map<String, Object> entry = map(entries.get(target));
        command("Page.navigateToHistoryEntry", Map.of("entryId", entry.get("id")));
    }

    private static <T> List<T> copySince(List<T> values, int index) {
        int start = Math.min(Math.max(index, 0), values.size());
        return List.copyOf(values.subList(start, values.size()));
    }

    private static double number(Object value) {
        if (!(value instanceof Number number)) {
            throw new AssertionError("Expected a browser number but observed " + value);
        }
        return number.doubleValue();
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
        if (root == null) return;
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
                    // Chromium can unlink temporary files while its profile is being removed.
                    if (failure instanceof NoSuchFileException) return FileVisitResult.CONTINUE;
                    throw failure;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
                    if (failure != null) throw failure;
                    Files.deleteIfExists(directory);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
            // Browser-profile cleanup is best effort after the browser process exits.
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

    record BrowserResponse(String url, String pathAndQuery, int status, String mimeType) {
    }

    record NetworkFailure(String url, String errorText, boolean canceled) {
    }

    record ConsoleError(String kind, String message) {
    }

    record ObservationCheckpoint(
            int requestIndex,
            int responseIndex,
            int networkFailureIndex,
            int consoleErrorIndex) {
    }

    record ActionObservations(
            List<BrowserRequest> requests,
            List<BrowserResponse> responses,
            List<NetworkFailure> networkFailures,
            List<ConsoleError> consoleErrors) {
    }

    record PointerActivation(
            String actionLabel,
            String tag,
            String visibleText,
            String role,
            String accessibleName,
            String ariaCurrent,
            String ariaDisabled,
            double width,
            double height,
            boolean trusted,
            boolean hitTarget) {
    }

    record KeyboardActivation(
            String actionLabel,
            String tag,
            String visibleText,
            String role,
            String accessibleName,
            String ariaCurrent,
            String ariaDisabled,
            boolean focusVisible,
            String outlineStyle,
            String outlineWidth,
            String outlineColor,
            String boxShadow,
            String backgroundColor,
            boolean trustedKey,
            boolean trustedClick) {
    }
}
