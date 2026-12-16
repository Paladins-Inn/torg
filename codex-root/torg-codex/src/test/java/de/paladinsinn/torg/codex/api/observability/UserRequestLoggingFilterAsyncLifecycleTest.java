/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * Async lifecycle of the request boundary logs of {@link UserRequestLoggingFilter}: container errors, re-started
 * async cycles, and async cycles that end before the completion listener is registered (ADR-022).
 */
class UserRequestLoggingFilterAsyncLifecycleTest {

    private static final int HTTP_OK = 200;
    private static final int HTTP_NOT_FOUND = 404;
    private static final int HTTP_INTERNAL_ERROR = 500;
    private static final int HTTP_SERVICE_UNAVAILABLE = 503;

    private final UserRequestLoggingFilter filter = new UserRequestLoggingFilter();
    private final Logger logger = (Logger) LoggerFactory.getLogger(UserRequestLoggingFilter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private Level originalLevel;

    @BeforeEach
    void setUp() {
        originalLevel = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        logger.setLevel(originalLevel);
        appender.stop();
    }

    @Test
    void asyncErrorWithSuccessfulStatusIsReportedAsServerErrorOnce() throws Exception {
        MockHttpServletRequest request = asyncRequest("/spells");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(HTTP_OK);
        filter.doFilter(request, response, (r, s) -> r.startAsync(r, s));

        fireError(request, response);
        fireError(request, response);

        assertThat(appender.list).hasSize(2);
        ILoggingEvent completed = appender.list.get(1);
        assertThat(completed.getLevel()).isEqualTo(Level.WARN);
        assertThat(completed.getKeyValuePairs()).extracting(kv -> kv.key, kv -> kv.value)
                .contains(tuple("event.action", "user-request-completed"),
                        tuple("http.response.status_code", HTTP_INTERNAL_ERROR));
    }

    @Test
    void asyncErrorKeepsAnErrorStatusTheResponseAlreadyCarries() throws Exception {
        MockHttpServletRequest notFoundRequest = asyncRequest("/spells/unknown");
        MockHttpServletResponse notFound = new MockHttpServletResponse();
        filter.doFilter(notFoundRequest, notFound, (r, s) -> {
            notFound.setStatus(HTTP_NOT_FOUND);
            r.startAsync(r, s);
        });
        fireError(notFoundRequest, notFound);

        MockHttpServletRequest unavailableRequest = asyncRequest("/spells");
        MockHttpServletResponse unavailable = new MockHttpServletResponse();
        filter.doFilter(unavailableRequest, unavailable, (r, s) -> {
            unavailable.setStatus(HTTP_SERVICE_UNAVAILABLE);
            r.startAsync(r, s);
        });
        fireError(unavailableRequest, unavailable);

        List<ILoggingEvent> completions = appender.list.stream()
                .filter(event -> event.getFormattedMessage().equals("User request completed."))
                .toList();
        assertThat(completions).extracting(ILoggingEvent::getLevel).containsExactly(Level.INFO, Level.WARN);
        assertThat(completions.get(0).getKeyValuePairs()).extracting(kv -> kv.key, kv -> kv.value)
                .contains(tuple("http.response.status_code", HTTP_NOT_FOUND));
        assertThat(completions.get(1).getKeyValuePairs()).extracting(kv -> kv.key, kv -> kv.value)
                .contains(tuple("http.response.status_code", HTTP_SERVICE_UNAVAILABLE));
    }

    @Test
    void restartedAsyncCycleKeepsTheListenerAndCompletesOnce() throws Exception {
        MockHttpServletRequest request = asyncRequest("/");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, (r, s) -> r.startAsync(r, s));
        MockAsyncContext asyncContext = (MockAsyncContext) request.getAsyncContext();

        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onStartAsync(new AsyncEvent(asyncContext, request, response));
        }
        assertThat(appender.list).as("re-starting the async cycle logs nothing").hasSize(1);

        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onComplete(new AsyncEvent(asyncContext, request, response));
        }
        assertThat(appender.list).hasSize(2);
        assertThat(appender.list.get(1).getLevel()).isEqualTo(Level.DEBUG);
    }

    @Test
    void asyncCycleThatEndedBeforeListenerRegistrationIsCompletedImmediately() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spells") {
            @Override
            public boolean isAsyncStarted() {
                return true;
            }

            @Override
            public AsyncContext getAsyncContext() {
                throw new IllegalStateException("async cycle already completed");
            }
        };
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(HTTP_NOT_FOUND);

        filter.doFilter(request, response, (r, s) -> { });

        assertThat(appender.list).hasSize(2);
        assertThat(appender.list.get(1).getLevel()).isEqualTo(Level.INFO);
        assertThat(appender.list.get(1).getKeyValuePairs()).extracting(kv -> kv.key, kv -> kv.value)
                .contains(tuple("event.action", "user-request-completed"),
                        tuple("http.response.status_code", HTTP_NOT_FOUND));
    }

    @Test
    void listenerThatCompletedDuringFailedRegistrationIsNotLoggedTwice() throws Exception {
        AsyncContext asyncContext = mock(AsyncContext.class);
        MockHttpServletResponse response = new MockHttpServletResponse();
        doAnswer(invocation -> {
            AsyncListener listener = invocation.getArgument(0);
            listener.onComplete(new AsyncEvent(asyncContext));
            throw new IllegalStateException("async cycle completed concurrently");
        }).when(asyncContext).addListener(any(AsyncListener.class));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/spells") {
            @Override
            public boolean isAsyncStarted() {
                return true;
            }

            @Override
            public AsyncContext getAsyncContext() {
                return asyncContext;
            }
        };

        filter.doFilter(request, response, (r, s) -> { });

        assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("User request started.", "User request completed.");
    }

    private static MockHttpServletRequest asyncRequest(final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setAsyncSupported(true);
        return request;
    }

    private static void fireError(final MockHttpServletRequest request, final MockHttpServletResponse response)
            throws IOException {
        MockAsyncContext asyncContext = (MockAsyncContext) request.getAsyncContext();
        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onError(new AsyncEvent(asyncContext, request, response, new IOException("connection reset")));
        }
    }
}
