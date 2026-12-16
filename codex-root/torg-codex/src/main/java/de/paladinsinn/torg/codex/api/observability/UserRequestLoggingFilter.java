/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.Classification;
import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.slf4j.event.Level;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lifecycle-aware servlet filter emitting paired native ECS request boundary logs: {@code DEBUG}
 * start and a completion whose level follows the status for user requests ({@code DEBUG} below
 * {@code 400}, {@code INFO} for the domain outcomes {@code 4xx}, {@code WARN} for {@code 5xx} and
 * escaping exceptions), {@code TRACE} start and {@code TRACE} completion for background
 * notification SSE/ack controls, and zero logs for assets or actuator probes (US4, T054, FR-015,
 * FR-016, SC-006, ADR-017, ADR-022, ADR-023).
 */
@Slf4j
public class UserRequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            final @NonNull HttpServletRequest request,
            final @NonNull HttpServletResponse response,
            final @NonNull FilterChain filterChain) throws ServletException, IOException {
        Classification classification = UserRequestClassification.classify(request);
        if (classification.tier() == RequestTier.EXCLUDED) {
            filterChain.doFilter(request, response);
            return;
        }

        long startedNanos = System.nanoTime();
        String method = request.getMethod();
        logStart(classification, method);

        AtomicBoolean completedOnce = new AtomicBoolean(false);
        boolean unhandledFailure = false;
        try {
            filterChain.doFilter(request, response);
        } catch (ServletException | IOException | RuntimeException | Error failure) {
            unhandledFailure = true;
            throw failure;
        } finally {
            if (!unhandledFailure && request.isAsyncStarted()) {
                registerAsyncCompletion(request, response, classification, method, startedNanos, completedOnce);
            } else {
                // Only the async listener shares completedOnce, so a synchronous completion is always the first.
                int finalStatus = unhandledFailure
                        ? HttpStatus.INTERNAL_SERVER_ERROR.value()
                        : response.getStatus();
                logCompletion(request, classification, method, finalStatus, startedNanos);
            }
        }
    }

    private void registerAsyncCompletion(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Classification classification,
            final String method,
            final long startedNanos,
            final AtomicBoolean completedOnce) {
        try {
            request.getAsyncContext().addListener(new AsyncListener() {
                @Override
                public void onComplete(final AsyncEvent event) {
                    completeAsync(response.getStatus());
                }

                @Override
                public void onTimeout(final AsyncEvent event) {
                    completeAsync(response.getStatus());
                }

                @Override
                public void onError(final AsyncEvent event) {
                    int status = response.getStatus();
                    completeAsync(status >= HttpStatus.BAD_REQUEST.value()
                            ? status
                            : HttpStatus.INTERNAL_SERVER_ERROR.value());
                }

                @Override
                public void onStartAsync(final AsyncEvent event) {
                    // Preserve listener across re-started async cycles if any.
                }

                private void completeAsync(final int status) {
                    if (completedOnce.compareAndSet(false, true)) {
                        logCompletion(request, classification, method, status, startedNanos);
                    }
                }
            });
        } catch (IllegalStateException asyncAlreadyCompleted) {
            if (completedOnce.compareAndSet(false, true)) {
                logCompletion(request, classification, method, response.getStatus(), startedNanos);
            }
        }
    }

    private static void logStart(final Classification classification, final String method) {
        if (classification.tier() == RequestTier.BACKGROUND_CONTROL) {
            if (!log.isTraceEnabled()) {
                return;
            }
            log.atTrace()
                    .addKeyValue("event.action", "background-request-started")
                    .addKeyValue("http.request.method", method)
                    .addKeyValue("http.route", classification.startRoute())
                    .log("User request started.");
            return;
        }

        if (!log.isDebugEnabled()) {
            return;
        }
        log.atDebug()
                .addKeyValue("event.action", "user-request-started")
                .addKeyValue("http.request.method", method)
                .addKeyValue("http.route", classification.startRoute())
                .log("User request started.");
    }

    private static void logCompletion(
            final HttpServletRequest request,
            final Classification classification,
            final String method,
            final int statusCode,
            final long startedNanos) {
        long durationMs = TimeUnit.NANOSECONDS.toMillis(Math.max(0L, System.nanoTime() - startedNanos));
        String route = UserRequestClassification.resolveCompletionRoute(request, classification);

        if (classification.tier() == RequestTier.BACKGROUND_CONTROL) {
            if (!log.isTraceEnabled()) {
                return;
            }
            buildCompletionEvent(log.atTrace(), "background-request-completed", method, route, statusCode, durationMs)
                    .log("User request completed.");
            return;
        }

        Level level = completionLevel(statusCode);
        if (!log.isEnabledForLevel(level)) {
            return;
        }
        buildCompletionEvent(log.atLevel(level), "user-request-completed", method, route, statusCode, durationMs)
                .log("User request completed.");
    }

    /**
     * Successful requests are routine and only counted by {@code http.server.requests}; {@code 4xx} are domain
     * outcomes (invalid key, DRM teaser, unknown slug) and never {@code WARN}; {@code 5xx} disrupted a single request
     * technically (logging concept, ADR-022).
     */
    private static Level completionLevel(final int statusCode) {
        if (statusCode >= HttpStatus.INTERNAL_SERVER_ERROR.value()) {
            return Level.WARN;
        }
        return statusCode >= HttpStatus.BAD_REQUEST.value() ? Level.INFO : Level.DEBUG;
    }

    private static LoggingEventBuilder buildCompletionEvent(
            final LoggingEventBuilder builder,
            final String action,
            final String method,
            final String route,
            final int statusCode,
            final long durationMs) {
        return builder
                .addKeyValue("event.action", action)
                .addKeyValue("http.request.method", method)
                .addKeyValue("http.route", route)
                .addKeyValue("http.response.status_code", statusCode)
                .addKeyValue("durationMs", durationMs);
    }
}
