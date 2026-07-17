package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.util.JSONObjectUtils;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.security.KeyStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/** Bounded trusted-HTTPS metadata and JWKS client for one configured OIDC issuer. */
public final class TrustedOidcIssuerClient implements AutoCloseable {

    private static final int MAX_HEADER_BYTES = 32 * 1024;
    private static final Set<PosixFilePermission> FORBIDDEN_TRUST_PERMISSIONS = Set.of(
            PosixFilePermission.GROUP_READ,
            PosixFilePermission.GROUP_WRITE,
            PosixFilePermission.GROUP_EXECUTE,
            PosixFilePermission.OTHERS_READ,
            PosixFilePermission.OTHERS_WRITE,
            PosixFilePermission.OTHERS_EXECUTE);

    private final String issuer;
    private final String issuerHost;
    private final URI metadataUri;
    private final InetAddress networkAddress;
    private final Duration connectTimeout;
    private final Duration responseTimeout;
    private final int maxDecodedBodyBytes;
    private final Duration cacheTtl;
    private final Duration refreshWindow;
    private final Clock clock;
    private final SSLContext sslContext;
    private final Scheduler scheduler;
    private final Object metadataMonitor = new Object();
    private final Object jwksMonitor = new Object();

    private CacheEntry<IssuerMetadata> metadataCache;
    private Mono<IssuerMetadata> metadataLoad;
    private CacheEntry<JWKSet> jwksCache;
    private Mono<JWKSet> jwksLoad;
    private Instant lastUnknownKidRefresh;

    public TrustedOidcIssuerClient(
            String issuer,
            URI metadataUri,
            Path trustStore,
            char[] trustStorePassword,
            String networkAddress,
            Duration connectTimeout,
            Duration responseTimeout,
            int maxDecodedBodyBytes,
            Duration cacheTtl,
            Duration refreshWindow,
            int threadCap,
            int queueCap,
            Clock clock) {
        this.issuer = requireExactIssuer(issuer);
        issuerHost = URI.create(issuer).getHost();
        this.metadataUri = requireIssuerOwnedHttps(metadataUri, "metadataUri");
        this.networkAddress = parseNetworkAddress(networkAddress);
        this.connectTimeout = requirePositive(connectTimeout, "connectTimeout");
        this.responseTimeout = requirePositive(responseTimeout, "responseTimeout");
        if (maxDecodedBodyBytes <= 0 || threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("OIDC issuer-client bounds must be positive");
        }
        this.maxDecodedBodyBytes = maxDecodedBodyBytes;
        this.cacheTtl = requirePositive(cacheTtl, "cacheTtl");
        this.refreshWindow = requirePositive(refreshWindow, "refreshWindow");
        this.clock = Objects.requireNonNull(clock, "clock");
        sslContext = createSslContext(trustStore, trustStorePassword);
        scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "oidc-issuer-https");
    }

    public Mono<JWKSet> currentJwks() {
        synchronized (jwksMonitor) {
            Instant now = clock.instant();
            if (isLive(jwksCache, now)) {
                return Mono.just(jwksCache.value());
            }
            return loadJwksLocked();
        }
    }

    /** Forces at most one configured-JWKS refresh per issuer refresh window. */
    public Mono<JWKSet> refreshJwksForUnknownKid() {
        synchronized (jwksMonitor) {
            Instant now = clock.instant();
            if (lastUnknownKidRefresh != null
                    && now.isBefore(lastUnknownKidRefresh.plus(refreshWindow))) {
                if (jwksLoad != null) {
                    return jwksLoad;
                }
                if (isLive(jwksCache, now)) {
                    return Mono.just(jwksCache.value());
                }
                return Mono.error(new IllegalStateException(
                        "OIDC unknown-key refresh is throttled"));
            }
            lastUnknownKidRefresh = now;
            jwksCache = null;
            return loadJwksLocked();
        }
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private Mono<IssuerMetadata> currentMetadata() {
        synchronized (metadataMonitor) {
            Instant now = clock.instant();
            if (isLive(metadataCache, now)) {
                return Mono.just(metadataCache.value());
            }
            if (metadataLoad != null) {
                return metadataLoad;
            }
            @SuppressWarnings("unchecked")
            Mono<IssuerMetadata>[] holder = new Mono[1];
            Mono<IssuerMetadata> load = fetchJson(metadataUri)
                    .map(this::parseMetadata)
                    .doOnNext(value -> {
                        synchronized (metadataMonitor) {
                            metadataCache = new CacheEntry<>(
                                    value, clock.instant().plus(cacheTtl));
                        }
                    })
                    .doFinally(signal -> {
                        synchronized (metadataMonitor) {
                            if (metadataLoad == holder[0]) {
                                metadataLoad = null;
                            }
                        }
                    })
                    .cache();
            holder[0] = load;
            metadataLoad = load;
            return load;
        }
    }

    private Mono<JWKSet> loadJwksLocked() {
        if (jwksLoad != null) {
            return jwksLoad;
        }
        @SuppressWarnings("unchecked")
        Mono<JWKSet>[] holder = new Mono[1];
        Mono<JWKSet> load = currentMetadata()
                .flatMap(metadata -> fetchJson(metadata.jwksUri())
                        .map(this::parseJwks)
                        .map(keys -> new LoadedJwks(keys, metadata.expiresAt())))
                .doOnNext(loaded -> {
                    synchronized (jwksMonitor) {
                        Instant ownExpiry = clock.instant().plus(cacheTtl);
                        Instant expiry = ownExpiry.isBefore(loaded.metadataExpiry())
                                ? ownExpiry
                                : loaded.metadataExpiry();
                        jwksCache = new CacheEntry<>(loaded.keys(), expiry);
                        if (jwksLoad == holder[0]) {
                            jwksLoad = null;
                        }
                    }
                })
                .map(LoadedJwks::keys)
                .doFinally(signal -> {
                    synchronized (jwksMonitor) {
                        if (jwksLoad == holder[0]) {
                            jwksLoad = null;
                        }
                    }
                })
                .cache();
        holder[0] = load;
        jwksLoad = load;
        return load;
    }

    private Mono<String> fetchJson(URI uri) {
        URI trustedUri = requireIssuerOwnedHttps(uri, "issuerEndpoint");
        return Mono.fromCallable(() -> exchange(trustedUri)).subscribeOn(scheduler);
    }

    private String exchange(URI uri) throws IOException {
        int port = uri.getPort() == -1 ? 443 : uri.getPort();
        InetAddress address = networkAddress == null
                ? InetAddress.getByName(issuerHost)
                : networkAddress;
        try (Socket transport = new Socket()) {
            transport.connect(
                    new InetSocketAddress(address, port), milliseconds(connectTimeout));
            try (SSLSocket socket = (SSLSocket) sslContext.getSocketFactory()
                    .createSocket(transport, issuerHost, port, true)) {
                SSLParameters parameters = socket.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                parameters.setServerNames(List.of(new SNIHostName(issuerHost)));
                socket.setSSLParameters(parameters);
                long deadline = System.nanoTime() + responseTimeout.toNanos();
                applyRemainingTimeout(socket, deadline);
                socket.startHandshake();
                writeRequest(socket, uri, port);
                HttpResponseHead head = readResponseHead(socket, deadline);
                if (head.status() != 200) {
                    throw new IOException("OIDC issuer endpoint returned a non-success status");
                }
                String contentEncoding = head.headers().get("content-encoding");
                if (contentEncoding != null && !"identity".equalsIgnoreCase(contentEncoding)) {
                    throw new IOException("OIDC issuer endpoint used an unsupported content encoding");
                }
                byte[] body = readBoundedBody(socket, deadline, head.headers());
                return new String(body, StandardCharsets.UTF_8);
            }
        }
    }

    private void writeRequest(SSLSocket socket, URI uri, int port) throws IOException {
        String target = uri.getRawPath();
        if (target == null || target.isEmpty()) {
            target = "/";
        }
        if (uri.getRawQuery() != null) {
            target += "?" + uri.getRawQuery();
        }
        String host = issuerHost + (port == 443 ? "" : ":" + port);
        String request = "GET " + target + " HTTP/1.1\r\n"
                + "Host: " + host + "\r\n"
                + "Accept: application/json\r\n"
                + "Accept-Encoding: identity\r\n"
                + "Connection: close\r\n\r\n";
        socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().flush();
    }

    private HttpResponseHead readResponseHead(SSLSocket socket, long deadline) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int matched = 0;
        while (matched < 4) {
            int next = readByte(socket, deadline);
            if (next < 0) {
                throw new EOFException("OIDC issuer response ended before its headers");
            }
            if (bytes.size() == MAX_HEADER_BYTES) {
                throw new IOException("OIDC issuer response headers exceeded their bound");
            }
            bytes.write(next);
            matched = switch (matched) {
                case 0 -> next == '\r' ? 1 : 0;
                case 1 -> next == '\n' ? 2 : next == '\r' ? 1 : 0;
                case 2 -> next == '\r' ? 3 : 0;
                case 3 -> next == '\n' ? 4 : 0;
                default -> 0;
            };
        }
        String[] lines = bytes.toString(StandardCharsets.ISO_8859_1).split("\\r\\n");
        String[] statusParts = lines[0].split(" ", 3);
        if (statusParts.length < 2 || !statusParts[0].startsWith("HTTP/1.")) {
            throw new IOException("OIDC issuer response status line is invalid");
        }
        int status;
        try {
            status = Integer.parseInt(statusParts[1]);
        } catch (NumberFormatException failure) {
            throw new IOException("OIDC issuer response status is invalid", failure);
        }
        Map<String, String> headers = new HashMap<>();
        for (int index = 1; index < lines.length; index++) {
            int separator = lines[index].indexOf(':');
            if (separator <= 0) {
                throw new IOException("OIDC issuer response header is invalid");
            }
            String name = lines[index].substring(0, separator)
                    .trim()
                    .toLowerCase(Locale.ROOT);
            String value = lines[index].substring(separator + 1).trim();
            if (headers.putIfAbsent(name, value) != null) {
                throw new IOException("OIDC issuer response contains a duplicate header");
            }
        }
        return new HttpResponseHead(status, Map.copyOf(headers));
    }

    private byte[] readBoundedBody(
            SSLSocket socket, long deadline, Map<String, String> headers) throws IOException {
        String transferEncoding = headers.get("transfer-encoding");
        if (transferEncoding != null) {
            if (!"chunked".equalsIgnoreCase(transferEncoding)) {
                throw new IOException("OIDC issuer response transfer encoding is unsupported");
            }
            return readChunked(socket, deadline);
        }
        String contentLength = headers.get("content-length");
        if (contentLength != null) {
            long length;
            try {
                length = Long.parseLong(contentLength);
            } catch (NumberFormatException failure) {
                throw new IOException("OIDC issuer response content length is invalid", failure);
            }
            if (length < 0 || length > maxDecodedBodyBytes) {
                throw new IOException("OIDC issuer response body exceeded its bound");
            }
            return readExact(socket, deadline, (int) length);
        }
        return readUntilClose(socket, deadline);
    }

    private byte[] readChunked(SSLSocket socket, long deadline) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readAsciiLine(socket, deadline, 128);
            int extension = sizeLine.indexOf(';');
            String sizeValue = (extension < 0 ? sizeLine : sizeLine.substring(0, extension)).trim();
            int chunkSize;
            try {
                chunkSize = Integer.parseUnsignedInt(sizeValue, 16);
            } catch (NumberFormatException failure) {
                throw new IOException("OIDC issuer response chunk size is invalid", failure);
            }
            if (chunkSize == 0) {
                while (!readAsciiLine(socket, deadline, MAX_HEADER_BYTES).isEmpty()) {
                    // Consume bounded trailer fields without using them.
                }
                return body.toByteArray();
            }
            if (chunkSize > maxDecodedBodyBytes - body.size()) {
                throw new IOException("OIDC issuer response body exceeded its bound");
            }
            byte[] chunk = readExact(socket, deadline, chunkSize);
            body.write(chunk);
            if (!readAsciiLine(socket, deadline, 2).isEmpty()) {
                throw new IOException("OIDC issuer response chunk terminator is invalid");
            }
        }
    }

    private byte[] readExact(SSLSocket socket, long deadline, int length) throws IOException {
        byte[] bytes = new byte[length];
        int offset = 0;
        while (offset < length) {
            applyRemainingTimeout(socket, deadline);
            int count = socket.getInputStream().read(bytes, offset, length - offset);
            if (count < 0) {
                throw new EOFException("OIDC issuer response body ended early");
            }
            offset += count;
        }
        return bytes;
    }

    private byte[] readUntilClose(SSLSocket socket, long deadline) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (true) {
            applyRemainingTimeout(socket, deadline);
            int permitted = Math.min(buffer.length, maxDecodedBodyBytes - body.size() + 1);
            int count = socket.getInputStream().read(buffer, 0, permitted);
            if (count < 0) {
                return body.toByteArray();
            }
            if (count > maxDecodedBodyBytes - body.size()) {
                throw new IOException("OIDC issuer response body exceeded its bound");
            }
            body.write(buffer, 0, count);
        }
    }

    private String readAsciiLine(SSLSocket socket, long deadline, int maximum) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        boolean carriageReturn = false;
        while (true) {
            int next = readByte(socket, deadline);
            if (next < 0) {
                throw new EOFException("OIDC issuer response ended within a line");
            }
            if (carriageReturn) {
                if (next != '\n') {
                    throw new IOException("OIDC issuer response line ending is invalid");
                }
                return bytes.toString(StandardCharsets.US_ASCII);
            }
            if (next == '\r') {
                carriageReturn = true;
            } else {
                if (bytes.size() == maximum) {
                    throw new IOException("OIDC issuer response line exceeded its bound");
                }
                bytes.write(next);
            }
        }
    }

    private int readByte(SSLSocket socket, long deadline) throws IOException {
        applyRemainingTimeout(socket, deadline);
        return socket.getInputStream().read();
    }

    private IssuerMetadata parseMetadata(String body) {
        try {
            Map<String, Object> json = JSONObjectUtils.parse(body);
            Object metadataIssuer = json.get("issuer");
            Object jwksLocation = json.get("jwks_uri");
            if (!(metadataIssuer instanceof String exactIssuer)
                    || !issuer.equals(exactIssuer)
                    || !(jwksLocation instanceof String uriText)) {
                throw new IllegalArgumentException("OIDC issuer metadata is inconsistent");
            }
            URI jwksUri = requireIssuerOwnedHttps(URI.create(uriText), "jwksUri");
            return new IssuerMetadata(jwksUri, clock.instant().plus(cacheTtl));
        } catch (Exception failure) {
            throw new IllegalArgumentException("OIDC issuer metadata is invalid", failure);
        }
    }

    private JWKSet parseJwks(String body) {
        try {
            return JWKSet.parse(body);
        } catch (Exception failure) {
            throw new IllegalArgumentException("OIDC issuer JWKS is invalid", failure);
        }
    }

    private URI requireIssuerOwnedHttps(URI uri, String name) {
        Objects.requireNonNull(uri, name);
        if (!uri.isAbsolute()
                || !"https".equals(uri.getScheme())
                || uri.getRawUserInfo() != null
                || uri.getHost() == null
                || !issuerHost.equals(uri.getHost())
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(name + " must be HTTPS on the configured issuer host");
        }
        return uri;
    }

    private static String requireExactIssuer(String value) {
        Objects.requireNonNull(value, "issuer");
        URI uri = URI.create(value);
        if (!uri.isAbsolute()
                || !"https".equals(uri.getScheme())
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("OIDC issuer must be an exact HTTPS URI");
        }
        return value;
    }

    private static SSLContext createSslContext(Path trustStore, char[] password) {
        Objects.requireNonNull(trustStore, "trustStore");
        Objects.requireNonNull(password, "trustStorePassword");
        char[] passwordCopy = password.clone();
        Path path = trustStore.toAbsolutePath().normalize();
        Path directory = OwnerOnlyInstallationLock.validateDirectory(path.getParent());
        try {
            PosixFileAttributes attributes = Files.readAttributes(
                    path, PosixFileAttributes.class, NOFOLLOW_LINKS);
            PosixFileAttributes directoryAttributes = Files.readAttributes(
                    directory, PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.owner().equals(directoryAttributes.owner())
                    || !attributes.permissions().contains(PosixFilePermission.OWNER_READ)
                    || attributes.permissions().stream().anyMatch(FORBIDDEN_TRUST_PERMISSIONS::contains)) {
                throw new IllegalArgumentException("OIDC trust store is not owner-readable only");
            }
            KeyStore store = KeyStore.getInstance("PKCS12");
            try (InputStream input = Files.newInputStream(path)) {
                store.load(input, passwordCopy);
            }
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(store);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers.getTrustManagers(), null);
            return context;
        } catch (Exception failure) {
            throw new IllegalArgumentException("OIDC trust store is invalid", failure);
        } finally {
            Arrays.fill(passwordCopy, '\0');
        }
    }

    private static InetAddress parseNetworkAddress(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!value.equals(value.trim()) || value.indexOf('%') >= 0) {
            throw new IllegalArgumentException(
                    "OIDC network address must be an unscoped numeric IP literal");
        }
        byte[] address = value.indexOf(':') >= 0
                ? parseIpv6Literal(value)
                : parseIpv4Literal(value);
        try {
            return InetAddress.getByAddress(address);
        } catch (java.net.UnknownHostException impossible) {
            throw new IllegalArgumentException("OIDC network address is invalid", impossible);
        }
    }

    private static byte[] parseIpv4Literal(String value) {
        String[] octets = value.split("\\.", -1);
        if (octets.length != 4) {
            throw new IllegalArgumentException("OIDC network address is not an IPv4 literal");
        }
        byte[] address = new byte[4];
        for (int index = 0; index < octets.length; index++) {
            String octet = octets[index];
            if (octet.isEmpty()
                    || octet.length() > 3
                    || (octet.length() > 1 && octet.charAt(0) == '0')
                    || !octet.chars().allMatch(character -> character >= '0' && character <= '9')) {
                throw new IllegalArgumentException("OIDC network address is not an IPv4 literal");
            }
            int parsed = Integer.parseInt(octet);
            if (parsed > 255) {
                throw new IllegalArgumentException("OIDC network address has an invalid IPv4 octet");
            }
            address[index] = (byte) parsed;
        }
        return address;
    }

    private static byte[] parseIpv6Literal(String value) {
        int compression = value.indexOf("::");
        if (compression != value.lastIndexOf("::")) {
            throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
        }
        List<Integer> words;
        if (compression < 0) {
            words = parseIpv6Words(value, true);
            if (words.size() != 8) {
                throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
            }
        } else {
            List<Integer> left = parseIpv6Words(value.substring(0, compression), false);
            List<Integer> right = parseIpv6Words(value.substring(compression + 2), true);
            if (left.size() + right.size() >= 8) {
                throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
            }
            words = new ArrayList<>(8);
            words.addAll(left);
            for (int index = left.size() + right.size(); index < 8; index++) {
                words.add(0);
            }
            words.addAll(right);
        }
        byte[] address = new byte[16];
        for (int index = 0; index < words.size(); index++) {
            address[index * 2] = (byte) (words.get(index) >>> 8);
            address[index * 2 + 1] = (byte) (words.get(index) & 0xff);
        }
        return address;
    }

    private static List<Integer> parseIpv6Words(String value, boolean allowFinalIpv4) {
        if (value.isEmpty()) {
            return List.of();
        }
        String[] components = value.split(":", -1);
        List<Integer> words = new ArrayList<>(components.length);
        for (int index = 0; index < components.length; index++) {
            String component = components[index];
            if (component.isEmpty()) {
                throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
            }
            if (component.indexOf('.') >= 0) {
                if (!allowFinalIpv4 || index != components.length - 1) {
                    throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
                }
                byte[] ipv4 = parseIpv4Literal(component);
                words.add((Byte.toUnsignedInt(ipv4[0]) << 8) | Byte.toUnsignedInt(ipv4[1]));
                words.add((Byte.toUnsignedInt(ipv4[2]) << 8) | Byte.toUnsignedInt(ipv4[3]));
                continue;
            }
            if (component.length() > 4
                    || !component.chars().allMatch(character ->
                            character >= '0' && character <= '9'
                                    || character >= 'a' && character <= 'f'
                                    || character >= 'A' && character <= 'F')) {
                throw new IllegalArgumentException("OIDC network address is not an IPv6 literal");
            }
            words.add(Integer.parseInt(component, 16));
        }
        return List.copyOf(words);
    }

    private static void applyRemainingTimeout(SSLSocket socket, long deadline) throws IOException {
        long remainingNanos = deadline - System.nanoTime();
        if (remainingNanos <= 0) {
            throw new java.net.SocketTimeoutException("OIDC issuer response timed out");
        }
        long remainingMillis = Math.max(1, Duration.ofNanos(remainingNanos).toMillis());
        socket.setSoTimeout((int) Math.min(Integer.MAX_VALUE, remainingMillis));
    }

    private static int milliseconds(Duration duration) {
        long millis = duration.toMillis();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1, millis));
    }

    private static Duration requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }

    private static <T> boolean isLive(CacheEntry<T> entry, Instant now) {
        return entry != null && now.isBefore(entry.expiresAt());
    }

    private record CacheEntry<T>(T value, Instant expiresAt) {
    }

    private record IssuerMetadata(URI jwksUri, Instant expiresAt) {
    }

    private record LoadedJwks(JWKSet keys, Instant metadataExpiry) {
    }

    private record HttpResponseHead(int status, Map<String, String> headers) {
    }
}
