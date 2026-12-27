/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import com.github.tomakehurst.wiremock.common.Notifier;
import com.github.tomakehurst.wiremock.common.Slf4jNotifier;
import com.github.tomakehurst.wiremock.core.Options;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException.Reason;
import org.apache.hc.client5.http.ssl.ClientTlsStrategyBuilder;
import org.apache.hc.client5.http.ssl.HostnameVerificationPolicy;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.apache.hc.client5.http.ssl.TrustAllStrategy;
import org.apache.hc.core5.ssl.SSLContexts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The image import against a WireMock server over https (ADR-012, ADR-042): the safeguards against server-side
 * request forgery. The stubs are declarative mappings in {@code mappings/remote-images} with fixtures in
 * {@code __files/remote-images}. Synthetic host names map to addresses: {@code images.test} to the WireMock server on
 * 127.0.0.1, which only this test treats as public, and the other names to private addresses that no connection ever
 * reaches.
 */
class SafeRemoteImageFetcherTest {
    private static final InetAddress LOOPBACK = address("127.0.0.1");
    private static final long MAX_BYTES = 512;

    @RegisterExtension
    static WireMockExtension server = WireMockExtension.newInstance()
            .options(options().httpDisabled(true).dynamicHttpsPort()
                    .usingFilesUnderDirectory("src/test/resources")
                    .useChunkedTransferEncoding(Options.ChunkedEncodingPolicy.BODY_FILE)
                    .notifier((Notifier) new Slf4jNotifier(false)))
            .build();

    private final AtomicInteger rebindCalls = new AtomicInteger();
    private SafeRemoteImageFetcher fetcher;

    /** Treats exactly the address of the WireMock server as public; everything else follows the real rules. */
    private static final PublicAddressPolicy TEST_POLICY = new PublicAddressPolicy(List.of()) {
        @Override
        public boolean isPublic(final InetAddress address) {
            return LOOPBACK.equals(address) || super.isPublic(address);
        }
    };

    private final HostResolver resolver = host -> switch (host) {
        case "images.test" -> new InetAddress[]{LOOPBACK};
        case "internal.test" -> new InetAddress[]{address("10.1.2.3")};
        case "mixed.test" -> new InetAddress[]{LOOPBACK, address("192.168.0.10")};
        case "metadata.test" -> new InetAddress[]{address("169.254.169.254")};
        case "loopback-v6.test" -> new InetAddress[]{address("::1")};
        case "empty.test" -> new InetAddress[0];
        // DNS rebinding: the first answer is the checked one, every later answer points into the cluster.
        case "rebind.test" -> new InetAddress[]{rebindCalls.getAndIncrement() == 0 ? LOOPBACK : address("10.96.0.1")};
        default -> InetAddress.getAllByName(host);
    };

    @BeforeEach
    void setUp() {
        fetcher = fetcher(Duration.ofSeconds(1), Duration.ofSeconds(2), 3);
    }

    @AfterEach
    void tearDown() throws IOException {
        fetcher.close();
    }

    private SafeRemoteImageFetcher fetcher(final Duration readTimeout, final Duration totalTimeout,
                                           final int maxRedirects) {
        RemoteImageImportProperties properties = new RemoteImageImportProperties();
        properties.setConnectTimeout(Duration.ofSeconds(1));
        properties.setReadTimeout(readTimeout);
        properties.setTotalTimeout(totalTimeout);
        properties.setMaxRedirects(maxRedirects);
        properties.setAllowedPorts(List.of(443, server.getHttpsPort()));
        return new SafeRemoteImageFetcher(properties, MAX_BYTES, TEST_POLICY, resolver, trustAll());
    }

    private static TlsSocketStrategy trustAll() {
        try {
            // The certificate of WireMock names no synthetic host: this test trusts it and skips the name check.
            ClientTlsStrategyBuilder builder = ClientTlsStrategyBuilder.create()
                    .setSslContext(SSLContexts.custom().loadTrustMaterial(TrustAllStrategy.INSTANCE).build())
                    .setHostnameVerifier(NoopHostnameVerifier.INSTANCE);
            builder.setHostnameVerificationPolicy(HostnameVerificationPolicy.CLIENT);
            return builder.buildClassic();
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static InetAddress address(final String literal) {
        try {
            return InetAddress.getByName(literal);
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }

    private String url(final String host, final String path) {
        return "https://" + host + ":" + server.getHttpsPort() + path;
    }

    private void assertRefused(final String url, final Reason reason, final String message) {
        assertThatThrownBy(() -> fetcher.fetch(url)).as(url)
                .isInstanceOfSatisfying(RemoteImageImportException.class, e -> {
                    assertThat(e.getReason()).isEqualTo(reason);
                    assertThat(e.getMessage()).containsIgnoringCase(message);
                });
    }

    @Test
    void downloadsAnImageOfAPublicServer() throws IOException {
        byte[] image = fetcher.fetch(url("images.test", "/symbol.png"));

        assertThat(image).isEqualTo(Files.readAllBytes(Path.of("src/test/resources/__files/remote-images/symbol.png")));
        server.verify(getRequestedFor(urlEqualTo("/symbol.png")));
    }

    @Test
    void followsARedirectOnTheSameServer() {
        assertThat(fetcher.fetch(url("images.test", "/moved.png"))).startsWith(0x89, 'P', 'N', 'G');
    }

    @Test
    void onlyHttpsUrlsWithoutCredentialsOnAnAllowedPortAreLoaded() {
        assertRefused("http://images.test/symbol.png", Reason.FORBIDDEN, "https");
        assertRefused("ftp://images.test/symbol.png", Reason.FORBIDDEN, "https");
        assertRefused("/symbol.png", Reason.FORBIDDEN, "https");
        assertRefused("https://user:secret@images.test:" + server.getHttpsPort() + "/symbol.png", Reason.FORBIDDEN,
                "user information");
        assertRefused("https://images.test:8443/symbol.png", Reason.FORBIDDEN, "port");
        assertRefused("https://exa mple.org/x", Reason.FORBIDDEN, "valid URL");
        assertRefused(null, Reason.FORBIDDEN, "URL");
        server.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void privateLoopbackLinkLocalAndClusterAddressesAreNeverContacted() {
        assertRefused(url("internal.test", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("metadata.test", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("loopback-v6.test", "/symbol.png"), Reason.FORBIDDEN, "not public");
        // One private address among public ones refuses the whole host.
        assertRefused(url("mixed.test", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("10.0.0.1", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("169.254.169.254", "/latest/meta-data/"), Reason.FORBIDDEN, "not public");
        assertRefused(url("127.0.0.2", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("[::1]", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("localhost", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("postgres", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("db.dcis.svc.cluster.local", "/symbol.png"), Reason.FORBIDDEN, "not public");
        server.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void everyRedirectHopIsCheckedLikeTheFirstUrl() {
        assertRefused(url("images.test", "/to-private.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("images.test", "/to-metadata.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("images.test", "/to-loopback.png"), Reason.FORBIDDEN, "not public");
        assertRefused(url("images.test", "/to-http.png"), Reason.FORBIDDEN, "https");
        server.verify(0, getRequestedFor(urlEqualTo("/symbol.png")));
    }

    @Test
    void theConnectionIsPinnedToTheCheckedAddress() {
        // The second DNS answer of the client points into the cluster: the client never connects there.
        assertRefused(url("rebind.test", "/symbol.png"), Reason.FORBIDDEN, "not public");
        assertThat(rebindCalls.get()).isGreaterThanOrEqualTo(2);
        server.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void theNumberOfRedirectsIsLimited() throws IOException {
        assertRefused(url("images.test", "/loop/1"), Reason.FAILED, "too many redirects");

        try (SafeRemoteImageFetcher generous = fetcher(Duration.ofSeconds(1), Duration.ofSeconds(2), 4)) {
            assertThat(generous.fetch(url("images.test", "/loop/1"))).isNotEmpty();
        }
    }

    @Test
    void aBrokenRedirectOrAnErrorStatusFails() {
        assertRefused(url("images.test", "/no-location.png"), Reason.FAILED, "without location");
        assertRefused(url("images.test", "/bad-location.png"), Reason.FAILED, "invalid location");
        assertRefused(url("images.test", "/missing.png"), Reason.FAILED, "404");
        assertRefused(url("images.test", "/empty.png"), Reason.FAILED, "204");
        assertRefused(url("unknown-host.invalid", "/symbol.png"), Reason.FAILED, "unknown host");
        assertRefused(url("empty.test", "/symbol.png"), Reason.FAILED, "unknown host");
    }

    @Test
    void anImageAboveTheSizeLimitIsRefusedWhileItIsRead() {
        assertRefused(url("images.test", "/announced.png"), Reason.TOO_LARGE, "larger than " + MAX_BYTES);
        assertRefused(url("images.test", "/streamed.png"), Reason.TOO_LARGE, "larger than " + MAX_BYTES);
    }

    @Test
    void aSlowServerRunsIntoTheTimeouts() throws IOException {
        assertRefused(url("images.test", "/slow.png"), Reason.FAILED, "failed");
        try (SafeRemoteImageFetcher patient = fetcher(Duration.ofSeconds(5), Duration.ofSeconds(1), 3)) {
            assertThatThrownBy(() -> patient.fetch(url("images.test", "/dribbled.png")))
                    .isInstanceOfSatisfying(RemoteImageImportException.class, e -> assertThat(e.getReason())
                            .isEqualTo(Reason.FAILED));
        }
    }

    @Test
    void theProductionTlsStrategyIsTheOneOfTheJdk() throws IOException {
        RemoteImageImportProperties properties = new RemoteImageImportProperties();
        properties.setAllowedPorts(List.of(443, server.getHttpsPort()));
        try (SafeRemoteImageFetcher strict = new SafeRemoteImageFetcher(properties, MAX_BYTES, TEST_POLICY, resolver,
                null)) {
            // The self-signed certificate of WireMock is not trusted by the JDK.
            assertThatThrownBy(() -> strict.fetch(url("images.test", "/symbol.png")))
                    .isInstanceOfSatisfying(RemoteImageImportException.class, e -> assertThat(e.getReason())
                            .isEqualTo(Reason.FAILED));
        }
        assertThat(Map.of("defaults", new RemoteImageImportProperties().getAllowedPorts())).containsEntry("defaults",
                List.of(443));
    }

    @Test
    void theBodyOfARedirectIsNeverRead() {
        long start = System.nanoTime();

        assertThat(fetcher.fetch(url("images.test", "/moved-slowly.png"))).startsWith(0x89, 'P', 'N', 'G');
        // The redirect body drips for four seconds; reading it would exceed the deadline of two seconds.
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(1500));
    }

    @Test
    void theDeadlineAlsoCoversTheWaitForTheHeaders() throws IOException {
        try (SafeRemoteImageFetcher patient = fetcher(Duration.ofSeconds(10), Duration.ofSeconds(1), 3)) {
            long start = System.nanoTime();
            assertThatThrownBy(() -> patient.fetch(url("images.test", "/slow-headers.png")))
                    .isInstanceOfSatisfying(RemoteImageImportException.class, e -> {
                        assertThat(e.getReason()).isEqualTo(Reason.FAILED);
                        assertThat(e.getMessage()).contains("longer than");
                    });
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(2500));
        }
    }

    @Test
    void noRequestStartsAfterTheDeadline() throws IOException {
        try (SafeRemoteImageFetcher hasty = fetcher(Duration.ofSeconds(1), Duration.ZERO, 3)) {
            assertThatThrownBy(() -> hasty.fetch(url("images.test", "/symbol.png")))
                    .isInstanceOfSatisfying(RemoteImageImportException.class, e -> assertThat(e.getMessage())
                            .contains("longer than"));
        }
        server.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void hugeOrManyHeadersAreRefused() {
        assertRefused(url("images.test", "/many-headers.png"), Reason.FAILED, "failed");
        assertRefused(url("images.test", "/long-header.png"), Reason.FAILED, "failed");
    }
}
