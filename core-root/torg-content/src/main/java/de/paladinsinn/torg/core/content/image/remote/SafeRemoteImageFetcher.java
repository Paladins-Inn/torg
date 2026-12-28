/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException.Reason;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.ManagedHttpClientConnectionFactory;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.config.Http1Config;
import org.apache.hc.core5.io.CloseMode;
import org.apache.hc.core5.util.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Downloads an image from another website once, guarded against server-side request forgery (ADR-042):
 *
 * <ul>
 *     <li>Only {@code https} URLs without user information, on an allowed port (443 by default).</li>
 *     <li>Only public servers: the host name and every resolved address pass the {@link PublicAddressPolicy} before
 *     a connection is made; one address that is not public refuses the whole host.</li>
 *     <li>The connection is pinned to the checked addresses: the HTTP client connects only to the addresses that this
 *     adapter resolved and checked, so a second DNS answer (DNS rebinding) never reaches the client.</li>
 *     <li>Redirects are followed by this adapter, at most {@code maxRedirects} times, and every hop passes the same
 *     checks; a redirect to {@code http} or to a private address is refused.</li>
 *     <li>Short connect and read timeouts, and a deadline for the whole download: a timer cancels the request at the
 *     deadline, whether it is connecting, negotiating TLS, waiting for the headers, or reading the body, and no
 *     redirect starts after the deadline.</li>
 *     <li>The body of a redirect or of an error answer is never read: the connection is discarded at once.</li>
 *     <li>Finite limits for the status line and the headers (line length, number of headers).</li>
 *     <li>At most the size limit of the image function is read; a larger answer is refused.</li>
 *     <li>No proxy, no cookies, no credentials, no retries.</li>
 * </ul>
 *
 * <p>The type of the image is not trusted from the answer: the use case checks the magic bytes like an upload.</p>
 */
@Slf4j
public class SafeRemoteImageFetcher implements RemoteImageImport, Closeable {
    private static final String HTTPS = "https";
    private static final int DEFAULT_PORT = 443;
    private static final int BUFFER = 8192;
    private static final String ACCEPT = "image/png, image/jpeg, image/webp";
    /** The longest status or header line that is read. */
    static final int MAX_LINE_LENGTH = 8192;
    /** The most headers of an answer that are read. */
    static final int MAX_HEADER_COUNT = 100;

    private final PublicAddressPolicy policy;
    private final HostResolver resolver;
    private final Set<Integer> allowedPorts;
    private final int maxRedirects;
    private final long maxBytes;
    private final Duration totalTimeout;
    private final CloseableHttpClient client;
    /** The timer that cancels a request at the deadline. */
    private final ScheduledExecutorService deadlines;

    /**
     * @param properties   the limits of the import.
     * @param maxBytes     the size limit of the image function.
     * @param policy       the decision about public servers.
     * @param resolver     the resolver of host names.
     * @param tlsStrategy  the TLS strategy; {@code null} for the trust store and hostname verification of the JDK.
     */
    public SafeRemoteImageFetcher(final RemoteImageImportProperties properties, final long maxBytes,
                                  final PublicAddressPolicy policy, final HostResolver resolver,
                                  final TlsSocketStrategy tlsStrategy) {
        this.policy = policy;
        this.resolver = resolver;
        this.allowedPorts = Set.copyOf(properties.getAllowedPorts());
        this.maxRedirects = properties.getMaxRedirects();
        this.maxBytes = maxBytes;
        this.totalTimeout = properties.getTotalTimeout();
        this.client = HttpClients.custom()
                .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                        .setDnsResolver(new CheckedDnsResolver())
                        .setTlsSocketStrategy(tlsStrategy != null ? tlsStrategy
                                : DefaultClientTlsStrategy.createSystemDefault())
                        .setConnectionFactory(ManagedHttpClientConnectionFactory.builder()
                                .http1Config(Http1Config.custom()
                                        .setMaxLineLength(MAX_LINE_LENGTH)
                                        .setMaxHeaderCount(MAX_HEADER_COUNT)
                                        .build())
                                .build())
                        .setDefaultConnectionConfig(ConnectionConfig.custom()
                                .setConnectTimeout(Timeout.of(properties.getConnectTimeout()))
                                .setSocketTimeout(Timeout.of(properties.getReadTimeout()))
                                .build())
                        .build())
                .setDefaultRequestConfig(RequestConfig.custom()
                        .setResponseTimeout(Timeout.of(properties.getReadTimeout()))
                        .setConnectionRequestTimeout(Timeout.of(properties.getConnectTimeout()))
                        .build())
                .disableRedirectHandling()
                .disableCookieManagement()
                .disableAuthCaching()
                .disableAutomaticRetries()
                .setUserAgent("Torg image import")
                .build();
        this.deadlines = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "torg-image-import-deadline");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public byte[] fetch(final String url) {
        long deadline = System.nanoTime() + totalTimeout.toNanos();
        URI current = checked(parse(url));
        for (int hop = 0; hop <= maxRedirects; hop++) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                throw new RemoteImageImportException(Reason.FAILED, "Download took longer than " + totalTimeout);
            }
            Result result = get(current, deadline, remaining);
            if (result.location() == null) {
                log.info("Remote image downloaded. host={}, size={}, redirects={}", current.getHost(),
                        result.data().length, hop);
                return result.data();
            }
            current = checked(resolveLocation(current, result.location()));
            log.debug("Following a redirect of an image import. target={}", current.getHost());
        }
        throw new RemoteImageImportException(Reason.FAILED, "Too many redirects: more than " + maxRedirects);
    }

    @Override
    public void close() throws IOException {
        deadlines.shutdownNow();
        client.close();
    }

    private Result get(final URI uri, final long deadline, final long remaining) {
        HttpGet request = new HttpGet(uri);
        request.setHeader(HttpHeaders.ACCEPT, ACCEPT);
        // The timer covers connect, TLS, headers, and body: at the deadline the request is cancelled wherever it is.
        ScheduledFuture<?> timer = deadlines.schedule(request::cancel, remaining, TimeUnit.NANOSECONDS);
        ClassicHttpResponse response = null;
        try {
            response = client.executeOpen(null, request, null);
            Result result = read(response, deadline);
            if (result.location() != null) {
                // A redirect: its body is never read, the connection is discarded.
                discard(request, response);
            }
            return result;
        } catch (RemoteImageImportException e) {
            discard(request, response);
            throw e;
        } catch (IOException | RuntimeException e) {
            // Apache HttpClient also throws runtime exceptions, for example if the timer cancels a request that has no
            // connection yet; the caller knows only RemoteImageImportException.
            // Read before the discard, which cancels the request too: only the timer makes it a deadline failure.
            boolean late = request.isCancelled();
            discard(request, response);
            throw late && !(e instanceof ForbiddenHostException)
                    ? new RemoteImageImportException(Reason.FAILED, "Download took longer than " + totalTimeout, e)
                    : failure(e);
        } finally {
            timer.cancel(false);
            if (response != null) {
                close(response);
            }
        }
    }

    /** Cancels the request and closes the answer without reading the rest of its body. */
    private static void discard(final HttpGet request, final ClassicHttpResponse response) {
        request.cancel();
        if (response instanceof org.apache.hc.core5.io.ModalCloseable closeable) {
            closeable.close(CloseMode.IMMEDIATE);
        }
    }

    private static void close(final ClassicHttpResponse response) {
        try {
            response.close();
        } catch (IOException e) {
            log.debug("Answer of an image import not closed cleanly. reason={}", e.getMessage());
        }
    }

    private static RemoteImageImportException failure(final Exception e) {
        if (e instanceof ForbiddenHostException forbidden) {
            return new RemoteImageImportException(Reason.FORBIDDEN, forbidden.getMessage(), forbidden);
        }
        return new RemoteImageImportException(Reason.FAILED, "Image download failed: " + e.getClass().getSimpleName()
                + ": " + e.getMessage(), e);
    }

    private Result read(final ClassicHttpResponse response, final long deadline) throws IOException {
        int status = response.getCode();
        if (isRedirect(status)) {
            Header location = response.getFirstHeader(HttpHeaders.LOCATION);
            if (location == null || location.getValue() == null || location.getValue().isBlank()) {
                throw new RemoteImageImportException(Reason.FAILED, "Redirect without location: " + status);
            }
            return new Result(null, location.getValue());
        }
        if (status != HttpStatus.SC_OK) {
            throw new RemoteImageImportException(Reason.FAILED, "Unexpected status: " + status);
        }
        HttpEntity entity = response.getEntity();
        if (entity == null) {
            throw new RemoteImageImportException(Reason.FAILED, "Answer without body");
        }
        if (entity.getContentLength() > maxBytes) {
            throw new RemoteImageImportException(Reason.TOO_LARGE, "Announced size " + entity.getContentLength()
                    + " is larger than " + maxBytes);
        }
        return new Result(limited(entity.getContent(), deadline), null);
    }

    private byte[] limited(final InputStream in, final long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[BUFFER];
        int read;
        while ((read = in.read(buffer)) >= 0) {
            out.write(buffer, 0, read);
            if (out.size() > maxBytes) {
                throw new RemoteImageImportException(Reason.TOO_LARGE, "Image is larger than " + maxBytes);
            }
            if (System.nanoTime() > deadline) {
                throw new RemoteImageImportException(Reason.FAILED, "Download took longer than " + totalTimeout);
            }
        }
        return out.toByteArray();
    }

    private static boolean isRedirect(final int status) {
        return status == HttpStatus.SC_MOVED_PERMANENTLY || status == HttpStatus.SC_MOVED_TEMPORARILY
                || status == HttpStatus.SC_SEE_OTHER || status == HttpStatus.SC_TEMPORARY_REDIRECT
                || status == HttpStatus.SC_PERMANENT_REDIRECT;
    }

    private static URI parse(final String url) {
        if (url == null) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, "No URL");
        }
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, "No valid URL");
        }
    }

    private static URI resolveLocation(final URI base, final String location) {
        try {
            return base.resolve(new URI(location));
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new RemoteImageImportException(Reason.FAILED, "Redirect to an invalid location");
        }
    }

    /** The checks of every URL, the first and every redirect target, before a connection is made. */
    private URI checked(final URI uri) {
        if (!uri.isAbsolute() || !HTTPS.equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, "Not an https URL: " + uri.getScheme());
        }
        if (uri.getRawUserInfo() != null || uri.getHost() == null) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, "URL with user information or without host");
        }
        int port = uri.getPort() < 0 ? DEFAULT_PORT : uri.getPort();
        if (!allowedPorts.contains(port)) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, "Port not allowed: " + port);
        }
        try {
            publicAddresses(uri.getHost());
        } catch (ForbiddenHostException e) {
            throw new RemoteImageImportException(Reason.FORBIDDEN, e.getMessage(), e);
        } catch (UnknownHostException e) {
            throw new RemoteImageImportException(Reason.FAILED, "Unknown host", e);
        }
        return uri;
    }

    /** Resolves the host and checks the name and every address; never returns an address that is not public. */
    private InetAddress[] publicAddresses(final String host) throws UnknownHostException {
        String name = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        if (!policy.isPublicName(name)) {
            throw new ForbiddenHostException("Host name is not public: " + name);
        }
        InetAddress[] addresses = resolver.resolve(name);
        if (addresses == null || addresses.length == 0) {
            throw new UnknownHostException("No address: " + name);
        }
        if (!Arrays.stream(addresses).allMatch(policy::isPublic)) {
            throw new ForbiddenHostException("Host resolves to an address that is not public: " + name);
        }
        return addresses.clone();
    }

    /** The resolver of the HTTP client: it connects only to addresses that passed the checks. */
    private final class CheckedDnsResolver implements DnsResolver {
        @Override
        public InetAddress[] resolve(final String host) throws UnknownHostException {
            return publicAddresses(host);
        }

        @Override
        public String resolveCanonicalHostname(final String host) {
            return host;
        }
    }

    /** A host that is no public server; an {@link UnknownHostException} so that the HTTP client never connects. */
    static final class ForbiddenHostException extends UnknownHostException {
        private static final long serialVersionUID = 1L;

        ForbiddenHostException(final String message) {
            super(message);
        }
    }

    /**
     * The answer of one request: the image, or the location of a redirect.
     *
     * @param data     the image; {@code null} for a redirect.
     * @param location the target of a redirect; {@code null} for an image.
     */
    @SuppressWarnings("java:S6218") // private record that is never compared, hashed, or printed
    private record Result(byte[] data, String location) {
    }
}
