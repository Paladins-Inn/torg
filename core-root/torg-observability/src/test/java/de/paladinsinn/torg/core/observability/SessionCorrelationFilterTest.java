/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import brave.Tracing;
import brave.context.slf4j.MDCScopeDecorator;
import brave.handler.MutableSpan;
import brave.handler.SpanHandler;
import brave.propagation.ThreadLocalCurrentTraceContext;
import brave.propagation.TraceContext;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.brave.bridge.BraveCurrentTraceContext;
import io.micrometer.tracing.brave.bridge.BraveTracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The log field {@code sessionId}: the correlation id of the session, otherwise the {@code traceId}, and a trace for
 * requests without one (ADR-022).
 */
class SessionCorrelationFilterTest {
    private final List<MutableSpan> finishedSpans = new CopyOnWriteArrayList<>();
    private Tracing tracing;
    private Tracer tracer;
    private SessionCorrelationFilter filter;

    @BeforeEach
    void setUp() {
        MDC.clear();
        tracing = Tracing.newBuilder()
                .currentTraceContext(ThreadLocalCurrentTraceContext.newBuilder()
                        .addScopeDecorator(MDCScopeDecorator.get())
                        .build())
                .addSpanHandler(new SpanHandler() {
                    @Override
                    public boolean end(final TraceContext context, final MutableSpan span, final Cause cause) {
                        finishedSpans.add(span);
                        return true;
                    }
                })
                .build();
        tracer = new BraveTracer(tracing.tracer(), new BraveCurrentTraceContext(tracing.currentTraceContext()));
        filter = new SessionCorrelationFilter(tracer);
    }

    @AfterEach
    void tearDown() {
        tracing.close();
        MDC.clear();
    }

    @Test
    void requestWithoutSessionUsesTheTraceIdAsSessionId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spells");

        Map<String, String> mdc = runInSpan(request, recordMdc());

        assertThat(mdc.get("sessionId")).isNotBlank().isEqualTo(mdc.get("traceId"));
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void firstRequestOfASessionStoresItsTraceIdInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = requestWith(session);

        Map<String, String> mdc = runInSpan(request, recordMdc());

        assertThat(mdc.get("sessionId")).isEqualTo(mdc.get("traceId"));
        assertThat(session.getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE)).isEqualTo(mdc.get("traceId"));
    }

    @Test
    void laterRequestsOfTheSameSessionKeepTheStoredId() throws Exception {
        MockHttpSession session = new MockHttpSession();

        Map<String, String> first = runInSpan(requestWith(session), recordMdc());
        Map<String, String> second = runInSpan(requestWith(session), recordMdc());

        assertThat(second.get("traceId")).isNotEqualTo(first.get("traceId"));
        assertThat(second.get("sessionId")).isEqualTo(first.get("sessionId")).isEqualTo(first.get("traceId"));
    }

    @Test
    void sessionCreatedDuringTheRequestGetsTheTraceIdOfThatRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        Map<String, String> mdc = new HashMap<>();

        runInSpan(request, (req, res) -> {
            mdc.putAll(MDC.getCopyOfContextMap());
            ((HttpServletRequest) req).getSession(true);
        });

        assertThat(mdc.get("sessionId")).isEqualTo(mdc.get("traceId"));
        assertThat(request.getSession(false).getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE))
                .isEqualTo(mdc.get("traceId"));
    }

    @Test
    void sessionCreatedDuringTheRequestKeepsACorrelationIdThatIsAlreadyStored() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");

        runInSpan(request, (req, res) ->
                ((HttpServletRequest) req).getSession(true)
                        .setAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE, "stored-before"));

        assertThat(request.getSession(false).getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE))
                .isEqualTo("stored-before");
    }

    @Test
    void requestWithoutTraceGetsANewTraceAndSpan() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Map<String, String> mdc = new HashMap<>();

        filter.doFilter(requestWith(session), new MockHttpServletResponse(), recordInto(mdc));

        assertThat(mdc.get("traceId")).isNotBlank();
        assertThat(mdc.get("spanId")).isNotBlank();
        assertThat(mdc.get("sessionId")).isEqualTo(mdc.get("traceId"));
        assertThat(session.getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE)).isEqualTo(mdc.get("traceId"));
        assertThat(finishedSpans).singleElement().satisfies(span -> {
            assertThat(span.name()).isEqualTo(SessionCorrelationFilter.SPAN_NAME);
            assertThat(span.traceId()).isEqualTo(mdc.get("traceId"));
        });
        assertThat(MDC.getCopyOfContextMap()).isNullOrEmpty();
        assertThat(tracer.currentSpan()).isNull();
    }

    @Test
    void requestWithTraceCreatesNoAdditionalSpan() throws Exception {
        runInSpan(new MockHttpServletRequest("GET", "/spells"), recordMdc());

        assertThat(finishedSpans).singleElement()
                .satisfies(span -> assertThat(span.name()).isEqualTo("outer-request"));
    }

    @Test
    void restoresThePreviousSessionIdAfterTheRequest() throws Exception {
        MDC.put("sessionId", "outer-session");

        Map<String, String> mdc = runInSpan(new MockHttpServletRequest("GET", "/spells"), recordMdc());

        assertThat(mdc.get("sessionId")).isNotEqualTo("outer-session");
        assertThat(MDC.get("sessionId")).isEqualTo("outer-session");
    }

    @Test
    void removesTheSessionIdAfterTheRequest() throws Exception {
        runInSpan(new MockHttpServletRequest("GET", "/spells"), recordMdc());

        assertThat(MDC.get("sessionId")).isNull();
    }

    @Test
    void sessionThatBecomesUnusableDuringTheRequestIsIgnored() throws Exception {
        HttpSession unusable = mock(HttpSession.class);
        when(unusable.getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE))
                .thenThrow(new IllegalStateException("session invalidated"));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");

        runInSpan(request, (req, res) -> ((MockHttpServletRequest) req).setSession(unusable));

        assertThat(MDC.get("sessionId")).isNull();
    }

    @Test
    void neverPutsTheHttpSessionIdIntoTheMdc() throws Exception {
        MockHttpSession session = new MockHttpSession(null, "http-session-id-1234");

        Map<String, String> mdc = runInSpan(requestWith(session), recordMdc());

        assertThat(mdc.values()).doesNotContain("http-session-id-1234");
    }

    @Test
    void tracerWithoutTraceIdsLeavesTheMdcUntouched() throws Exception {
        Map<String, String> mdc = new HashMap<>();
        MockHttpSession session = new MockHttpSession();

        new SessionCorrelationFilter(Tracer.NOOP)
                .doFilter(requestWith(session), new MockHttpServletResponse(), recordInto(mdc));

        assertThat(mdc).doesNotContainKey("sessionId");
        assertThat(session.getAttribute(SessionCorrelationFilter.SESSION_ATTRIBUTE)).isNull();
    }

    private Map<String, String> runInSpan(final MockHttpServletRequest request, final FilterChain chain)
            throws Exception {
        Map<String, String> recorded = new HashMap<>();
        FilterChain recording = (req, res) -> {
            Map<String, String> copy = MDC.getCopyOfContextMap();
            if (copy != null) {
                recorded.putAll(copy);
            }
            chain.doFilter(req, res);
        };
        Span outer = tracer.nextSpan().name("outer-request").start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(outer)) {
            filter.doFilter(request, new MockHttpServletResponse(), recording);
        } finally {
            outer.end();
        }
        return recorded;
    }

    private static FilterChain recordMdc() {
        return (req, res) -> {
            // The recording happens in runInSpan.
        };
    }

    private static FilterChain recordInto(final Map<String, String> target) {
        return (req, res) -> {
            Map<String, String> copy = MDC.getCopyOfContextMap();
            if (copy != null) {
                target.putAll(copy);
            }
        };
    }

    private static MockHttpServletRequest requestWith(final HttpSession session) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spells");
        request.setSession(session);
        return request;
    }
}
