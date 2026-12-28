/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image.remote;

import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException.Reason;
import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The branches of the image import that a WireMock server cannot reach: answers without location or body, a deadline
 * during the read, URLs without host or with user information, resolvers without an address, and a request that the
 * deadline cancels while the resolver is still busy (ADR-042). The import runs without network access.
 */
class SafeRemoteImageFetcherInternalsTest {
    private static final InetAddress PUBLIC = address("198.51.100.7");
    private static final InetAddress PRIVATE = address("10.0.0.1");
    private static final PublicAddressPolicy POLICY = new PublicAddressPolicy(List.of()) {
        @Override
        public boolean isPublic(final InetAddress address) {
            return PUBLIC.equals(address) || super.isPublic(address);
        }
    };

    private final AtomicInteger calls = new AtomicInteger();
    private SafeRemoteImageFetcher fetcher;

    @BeforeEach
    void setUp() {
        fetcher = fetcher(Duration.ofSeconds(5), host -> {
            if ("none.test".equals(host)) {
                return null;
            }
            return new InetAddress[]{PUBLIC};
        });
    }

    @AfterEach
    void tearDown() throws IOException {
        fetcher.close();
    }

    private static SafeRemoteImageFetcher fetcher(final Duration total, final HostResolver resolver) {
        RemoteImageImportProperties properties = new RemoteImageImportProperties();
        properties.setTotalTimeout(total);
        properties.setAllowedPorts(List.of(443));
        return new SafeRemoteImageFetcher(properties, 64, POLICY, resolver, null);
    }

    private static InetAddress address(final String literal) {
        try {
            return InetAddress.getByName(literal);
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }

    private Object invoke(final String name, final Class<?>[] types, final Object... arguments) throws Exception {
        Method method = SafeRemoteImageFetcher.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        try {
            return method.invoke(fetcher, arguments);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception cause) {
                throw cause;
            }
            throw e;
        }
    }

    private Object read(final ClassicHttpResponse response, final long deadline) throws Exception {
        return invoke("read", new Class<?>[]{ClassicHttpResponse.class, long.class}, response, deadline);
    }

    private static void assertReason(final Throwable thrown, final Reason reason) {
        assertThat(thrown).isInstanceOfSatisfying(RemoteImageImportException.class,
                e -> assertThat(e.getReason()).isEqualTo(reason));
    }

    @Test
    void aRedirectWithoutAUsableLocationFails() {
        ClassicHttpResponse missing = mock(ClassicHttpResponse.class);
        when(missing.getCode()).thenReturn(302);
        ClassicHttpResponse nullValue = mock(ClassicHttpResponse.class);
        Header none = mock(Header.class);
        when(nullValue.getCode()).thenReturn(302);
        when(nullValue.getFirstHeader("Location")).thenReturn(none);
        ClassicHttpResponse blank = mock(ClassicHttpResponse.class);
        Header empty = mock(Header.class);
        when(empty.getValue()).thenReturn("  ");
        when(blank.getCode()).thenReturn(301);
        when(blank.getFirstHeader("Location")).thenReturn(empty);

        for (ClassicHttpResponse response : List.of(missing, nullValue, blank)) {
            assertThatThrownBy(() -> read(response, Long.MAX_VALUE)).satisfies(e -> assertReason(e, Reason.FAILED));
        }
    }

    @Test
    void anAnswerWithoutABodyFails() {
        ClassicHttpResponse response = mock(ClassicHttpResponse.class);
        when(response.getCode()).thenReturn(200);

        assertThatThrownBy(() -> read(response, Long.MAX_VALUE)).satisfies(e -> assertReason(e, Reason.FAILED))
                .hasMessageContaining("without body");
    }

    @Test
    void aDeadlineThatPassedDuringTheReadFails() throws IOException {
        ClassicHttpResponse response = mock(ClassicHttpResponse.class);
        HttpEntity entity = mock(HttpEntity.class);
        when(response.getCode()).thenReturn(200);
        when(response.getEntity()).thenReturn(entity);
        when(entity.getContentLength()).thenReturn(-1L);
        when(entity.getContent()).thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));

        assertThatThrownBy(() -> read(response, System.nanoTime() - 1))
                .satisfies(e -> assertReason(e, Reason.FAILED)).hasMessageContaining("took longer");
    }

    @Test
    void aUrlWithoutHostOrWithUserInformationIsForbidden() {
        assertThatThrownBy(() -> fetcher.fetch("https:image.png")).satisfies(e -> assertReason(e, Reason.FORBIDDEN));
        assertThatThrownBy(() -> fetcher.fetch("https://user@images.test/a.png"))
                .satisfies(e -> assertReason(e, Reason.FORBIDDEN));
    }

    @Test
    void aResolverWithoutAnAddressFailsTheImport() {
        assertThatThrownBy(() -> fetcher.fetch("https://none.test/a.png"))
                .satisfies(e -> assertReason(e, Reason.FAILED));
    }

    @Test
    void anIpLiteralInBracketsIsCheckedWithoutTheBrackets() throws Exception {
        assertThat((InetAddress[]) invoke("publicAddresses", new Class<?>[]{String.class}, "[2001:db8::1]"))
                .containsExactly(PUBLIC);
        assertThat((InetAddress[]) invoke("publicAddresses", new Class<?>[]{String.class}, "[2001:db8::1"))
                .containsExactly(PUBLIC);
    }

    @Test
    void theClientNeedsNoCanonicalHostName() throws Exception {
        Class<?> type = Class.forName(SafeRemoteImageFetcher.class.getName() + "$CheckedDnsResolver");
        var constructor = type.getDeclaredConstructor(SafeRemoteImageFetcher.class);
        constructor.setAccessible(true);
        DnsResolver resolver = (DnsResolver) constructor.newInstance(fetcher);

        assertThat(resolver.resolveCanonicalHostname("images.test")).isEqualTo("images.test");
    }

    @Test
    void aForbiddenHostThatTheDeadlineCancelledStaysForbidden() throws IOException {
        try (SafeRemoteImageFetcher slow = fetcher(Duration.ofSeconds(1), host -> {
            if (calls.getAndIncrement() == 0) {
                return new InetAddress[]{PUBLIC};
            }
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return new InetAddress[]{PRIVATE};
        })) {
            assertThatThrownBy(() -> slow.fetch("https://slow.test/a.png"))
                    .satisfies(e -> assertReason(e, Reason.FORBIDDEN));
        }
    }

    @Test
    void aRuntimeExceptionOfTheClientFailsTheImport() throws IOException {
        try (SafeRemoteImageFetcher broken = fetcher(Duration.ofSeconds(5), host -> {
            if (calls.getAndIncrement() == 0) {
                return new InetAddress[]{PUBLIC};
            }
            throw new IllegalStateException("Connection");
        })) {
            assertThatThrownBy(() -> broken.fetch("https://broken.test/a.png"))
                    .satisfies(e -> assertReason(e, Reason.FAILED))
                    .hasCauseInstanceOf(IllegalStateException.class);
        }
    }
}
