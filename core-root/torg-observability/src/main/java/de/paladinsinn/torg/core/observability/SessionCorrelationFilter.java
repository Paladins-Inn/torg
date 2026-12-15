/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Puts the log field {@code sessionId} into the MDC for every request (ADR-022).
 *
 * <p>With a session, the field holds the session's correlation id: the {@code traceId} of the first request of the
 * session, stored as session attribute {@value #SESSION_ATTRIBUTE}. Without a session, it holds the {@code traceId} of
 * the request. A request without a trace gets a new trace with the span {@value #SPAN_NAME}. The HTTP session id
 * itself never reaches the MDC: it would let anyone with access to the logs take over the session.</p>
 */
public class SessionCorrelationFilter extends OncePerRequestFilter {
    /** MDC key and log field of the session correlation id. */
    public static final String MDC_KEY = "sessionId";
    /** Session attribute that keeps the correlation id for the whole session. */
    public static final String SESSION_ATTRIBUTE = "torg.observability.session-correlation-id";
    /** Name of the span the filter starts for a request without a trace. */
    public static final String SPAN_NAME = "http-request";

    private final Tracer tracer;

    /**
     * @param tracer tracer of the application; it provides the {@code traceId} and starts missing traces
     */
    public SessionCorrelationFilter(final Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain) throws ServletException, IOException {
        Span current = tracer.currentSpan();
        if (current != null) {
            correlate(request, response, filterChain, current.context().traceId());
            return;
        }
        Span span = tracer.nextSpan().name(SPAN_NAME).start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            correlate(request, response, filterChain, span.context().traceId());
        } finally {
            span.end();
        }
    }

    private void correlate(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final FilterChain filterChain,
            final String traceId) throws ServletException, IOException {
        if (traceId.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }
        HttpSession session = request.getSession(false);
        String previous = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, session == null ? traceId : correlationIdOf(session, traceId));
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (session == null) {
                rememberForNewSession(request, traceId);
            }
            restore(previous);
        }
    }

    private static String correlationIdOf(final HttpSession session, final String traceId) {
        if (session.getAttribute(SESSION_ATTRIBUTE) instanceof String stored) {
            return stored;
        }
        session.setAttribute(SESSION_ATTRIBUTE, traceId);
        return traceId;
    }

    /**
     * A session created during the request (sign-in, OIDC redirect, CSRF token) keeps the {@code traceId} of this
     * request, which its log lines already carry as {@code sessionId}.
     */
    private static void rememberForNewSession(final HttpServletRequest request, final String traceId) {
        try {
            HttpSession created = request.getSession(false);
            if (created != null && created.getAttribute(SESSION_ATTRIBUTE) == null) {
                created.setAttribute(SESSION_ATTRIBUTE, traceId);
            }
        } catch (IllegalStateException invalidated) {
            // The session ended during the request (sign-out); the next session gets its own correlation id.
        }
    }

    private static void restore(final String previous) {
        if (previous == null) {
            MDC.remove(MDC_KEY);
        } else {
            MDC.put(MDC_KEY, previous);
        }
    }
}
