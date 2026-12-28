/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.application.message.UserToastRequested.Severity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.ModelAndView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The collection and the delivery of the toasts of the user of a request (ADR-024). */
class UserToastsTest {
    private static final MutableClock CLOCK = new MutableClock();

    /** The context of an application with transactions and a listener that runs after the commit. */
    @Configuration
    @EnableTransactionManagement
    static class Application {
        @Bean
        UserToasts toasts() {
            ToastTexts texts = (code, arguments, locale) -> code.startsWith("unknown") ? Optional.empty()
                    : Optional.of("<" + code + ">" + String.join(",", arguments) + " ü " + locale.getLanguage());
            return new UserToasts(List.of((code, arguments, locale) -> Optional.empty(), texts), CLOCK);
        }

        @Bean
        PlatformTransactionManager transactions() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(final Object transaction, final org.springframework.transaction
                        .TransactionDefinition definition) {
                    // no resource
                }

                @Override
                protected void doCommit(final DefaultTransactionStatus status) {
                    // no resource
                }

                @Override
                protected void doRollback(final DefaultTransactionStatus status) {
                    // no resource
                }
            };
        }

        @Bean
        AfterCommit afterCommit(final org.springframework.context.ApplicationEventPublisher publisher) {
            return new AfterCommit(publisher);
        }
    }

    /** A committed change whose follow-up failed, like a history entry that could not be written. */
    record Changed() {
    }

    /** Asks for a toast after the commit, in the thread of the request. */
    record AfterCommit(org.springframework.context.ApplicationEventPublisher publisher) {
        @TransactionalEventListener
        public void on(final Changed event) {
            publisher.publishEvent(UserToastRequested.of(Severity.WARNING, "history-missing"));
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-27T12:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MockServletContext servlets = new MockServletContext();
    private final MockHttpSession session = new MockHttpSession();
    private AnnotationConfigWebApplicationContext context;
    private UserToasts toasts;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.register(Application.class);
        context.setServletContext(servlets);
        context.refresh();
        servlets.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        toasts = context.getBean(UserToasts.class);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        context.close();
    }

    private MockHttpServletRequest request(final String path, final MockHttpSession user) {
        var request = new MockHttpServletRequest(servlets, "GET", "/ctx" + path);
        request.setContextPath("/ctx");
        if (user != null) {
            request.setSession(user);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    private static List<String> codes() {
        return UserToasts.forPage(Locale.ENGLISH).stream().map(ToastView::code).toList();
    }

    private void publish(final Severity severity, final String code, final Object... arguments) {
        context.publishEvent(UserToastRequested.of(severity, code, arguments));
    }

    @Test
    void thePageOfTheSameRequestShowsTheToastOnceInItsLanguage() {
        request("/a", session);
        publish(Severity.WARNING, "limit", 3, "x");

        List<ToastView> shown = UserToasts.forPage(Locale.GERMAN);

        assertThat(shown).containsExactly(ToastView.builder().code("limit").severity(ToastSeverity.WARNING)
                .title("Warnung").text("<limit>3,x ü de").visible(true).build());
        assertThat(codes()).isEmpty();
        assertThat(session.getAttribute(UserToasts.SESSION_ATTRIBUTE)).isNull();
    }

    @Test
    void aRedirectKeepsTheToastForItsTargetAndNotForAParallelTab() {
        var action = request("/a/1/edit", session);
        publish(Severity.SUCCESS, "a-saved");
        assertThat(toasts.keep(action, "/a/1?tab=team")).isTrue();
        request("/b", session);
        assertThat(codes()).isEmpty();

        request("/a/1", session);
        assertThat(codes()).containsExactly("a-saved");
        assertThat(codes()).isEmpty();
        request("/a/1", session);
        assertThat(codes()).isEmpty();
        assertThat(session.getAttribute(UserToasts.SESSION_ATTRIBUTE)).isNull();
    }

    @Test
    void theToastsOfTwoTabsWaitSideBySideAndAFurtherRedirectTakesItsToastAlong() {
        var first = request("/a/1/edit", session);
        publish(Severity.SUCCESS, "a-saved");
        toasts.keep(first, "/a/1");
        var second = request("/b/1/edit", session);
        publish(Severity.SUCCESS, "b-saved");
        toasts.keep(second, "/b/1");

        toasts.keep(request("/b/1", session), "/");
        request("", session);
        assertThat(codes()).containsExactly("b-saved");
        request("/a/1", session);
        assertThat(codes()).containsExactly("a-saved");
    }

    @Test
    void aToastWhosePageIsNeverOpenedIsDropped() {
        toasts.keep(asking("a-saved"), "/a");
        CLOCK.now = CLOCK.now.plus(UserToasts.LIFETIME).plus(Duration.ofSeconds(1));

        request("/a", session);

        assertThat(codes()).isEmpty();
        assertThat(session.getAttribute(UserToasts.SESSION_ATTRIBUTE)).isNull();
    }

    private MockHttpServletRequest asking(final String code) {
        var request = request("/action", session);
        publish(Severity.INFO, code);
        return request;
    }

    @Test
    void withoutASessionNoneIsCreatedAndTheCallerLearnsIt() {
        var request = request("/a", null);
        assertThat(toasts.keep(request, "/b")).as("nothing to keep").isTrue();
        publish(Severity.INFO, "login-required");

        assertThat(toasts.keep(request, "/b")).isFalse();
        assertThat(request.getSession(false)).isNull();
        publish(Severity.INFO, "page");
        assertThat(codes()).containsExactly("page");
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void anAnswerToHtmxCarriesTheToastsInAnAsciiHeader() {
        var request = request("/a", session);
        publish(Severity.SUCCESS, "a-saved");
        publish(Severity.WARNING, "b");
        var response = new MockHttpServletResponse();

        toasts.answer(request, response, Locale.ENGLISH);

        assertThat(response.getHeader("HX-Trigger")).isEqualTo("{\"torg:toasts\":{\"toasts\":["
                + "{\"severity\":\"success\",\"code\":\"a-saved\",\"title\":\"Success\",\"text\":\"<a-saved> \\u00FC en\"},"
                + "{\"severity\":\"warning\",\"code\":\"b\",\"title\":\"Warning\",\"text\":\"<b> \\u00FC en\"}]}}");
        var empty = new MockHttpServletResponse();
        toasts.answer(request, empty, Locale.ENGLISH);
        assertThat(empty.getHeaderNames()).isEmpty();
    }

    @Test
    void oneRequestShowsOneResultAndEveryOtherMessage() {
        request("/a", session);
        publish(Severity.WARNING, "first");
        publish(Severity.SUCCESS, "arbitration-saved");
        publish(Severity.SUCCESS, "judge-assigned");
        publish(Severity.INFO, "hint");

        assertThat(codes()).containsExactly("first", "arbitration-saved", "hint");
    }

    /** An application whose requests make several changes ({@code torg.messages.all-results}). */
    private UserToasts showingAllResults() {
        return new UserToasts(List.of((code, arguments, locale) -> Optional.of(code)), CLOCK, true);
    }

    @Test
    void anApplicationMayShowEveryResultOfARequestOnceAndInItsOrder() {
        var request = request("/a", session);
        var all = showingAllResults();
        for (UserToastRequested toast : List.of(UserToastRequested.of(Severity.SUCCESS, "image-added"),
                UserToastRequested.of(Severity.SUCCESS, "saved"), UserToastRequested.of(Severity.WARNING, "unsaved"),
                UserToastRequested.of(Severity.SUCCESS, "saved"), UserToastRequested.of(Severity.SUCCESS, "saved", 2),
                UserToastRequested.of(Severity.WARNING, "unsaved"), UserToastRequested.of(Severity.INFO, "hint"))) {
            all.on(toast);
        }
        var response = new MockHttpServletResponse();
        all.answer(request, response, Locale.ENGLISH);

        assertThat(Pattern.compile("\"code\":\"([^\"]+)\"").matcher(response.getHeader("HX-Trigger")).results()
                .map(found -> found.group(1))).containsExactly("image-added", "saved", "unsaved", "saved", "hint");
    }

    @Test
    void theToastsOfSeveralResultsLeaveTimeToReadOneAfterTheOther() {
        try (var application = new AnnotationConfigWebApplicationContext()) {
            application.addBeanFactoryPostProcessor(
                    beans -> beans.registerSingleton("toasts", showingAllResults()));
            application.setServletContext(servlets);
            application.refresh();
            servlets.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, application);
            request("/a", session);
            for (var severity : List.of(Severity.SUCCESS, Severity.WARNING, Severity.INFO)) {
                application.publishEvent(UserToastRequested.of(severity, "first"));
            }
            application.publishEvent(UserToastRequested.of(Severity.SUCCESS, "last"));

            assertThat(UserToasts.forPage(Locale.ENGLISH)).extracting(ToastView::delayMs)
                    .containsExactly(6000, 0, 12000, 18000);
        }
    }

    @Test
    void theFirstResultAloneHasTheUsualTime() {
        request("/a", session);
        publish(Severity.INFO, "hint");
        publish(Severity.SUCCESS, "saved");

        assertThat(UserToasts.forPage(Locale.ENGLISH)).extracting(ToastView::delayMs).containsExactly(6000, 6000);
    }

    @Test
    void aPageLearnsThatToastsWaitForItWithoutTakingThem() {
        assertThat(UserToasts.waitFor(request("/a", null))).isFalse();
        toasts.keep(asking("a-saved"), "/a");

        assertThat(UserToasts.waitFor(request("/b", session))).as("another page").isFalse();
        assertThat(UserToasts.waitFor(request("/a", session))).isTrue();
        assertThat(codes()).containsExactly("a-saved");
        assertThat(UserToasts.waitFor(request("/a", session))).as("taken").isFalse();
        assertThat(UserToasts.waitFor(asking("same-request"))).isTrue();
        assertThat(UserToasts.waitFor(new MockHttpServletRequest())).as("no application").isFalse();

        toasts.keep(asking("late"), "/a");
        CLOCK.now = CLOCK.now.plus(UserToasts.LIFETIME).plus(Duration.ofSeconds(1));
        assertThat(UserToasts.waitFor(request("/a", session))).as("too old").isFalse();
    }

    @Test
    void aCodeWithoutATextShowsNothing() {
        request("/a", session);
        publish(Severity.INFO, "unknown-code");

        assertThat(codes()).isEmpty();
    }

    @Test
    void aToastAppearsAfterTheCommitAndNeverAfterARollback() {
        request("/a", session);
        var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

        transaction.executeWithoutResult(status -> {
            publish(Severity.SUCCESS, "saved");
            assertThat(codes()).as("before the commit").isEmpty();
        });
        assertThat(codes()).containsExactly("saved");

        transaction.executeWithoutResult(status -> {
            publish(Severity.SUCCESS, "rolled-back");
            status.setRollbackOnly();
        });
        assertThat(codes()).isEmpty();
    }

    @Test
    void aListenerThatRunsAfterTheCommitCanAskForAToast() {
        request("/a", session);

        new TransactionTemplate(context.getBean(PlatformTransactionManager.class))
                .executeWithoutResult(status -> context.publishEvent(new Changed()));

        assertThat(codes()).containsExactly("history-missing");
    }

    @Test
    void anEventWithoutARequestShowsNothingAndAFailureNeverReachesTheAction() {
        publish(Severity.SUCCESS, "job");
        assertThat(UserToasts.forPage(Locale.ENGLISH)).isEmpty();

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest() {
            @Override
            public Object getAttribute(final String name) {
                throw new IllegalStateException("broken");
            }
        }));
        publish(Severity.SUCCESS, "broken");
        assertThat(RequestContextHolder.getRequestAttributes()).isNotNull();
    }

    @Test
    void aClassOfTheWebLayerAsksThroughTheApplicationOfItsRequest() {
        var request = request("/a", session);

        assertThat(UserToasts.publish(request, UserToastRequested.of(Severity.INFO, "not-found"))).contains(toasts);
        assertThat(codes()).containsExactly("not-found");

        var foreign = new MockHttpServletRequest();
        assertThat(UserToasts.publish(foreign, UserToastRequested.of(Severity.INFO, "not-found"))).isEmpty();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(foreign));
        assertThat(codes()).isEmpty();
    }

    @Test
    void theSessionStoreCanSerialiseAWaitingToast() throws Exception {
        toasts.keep(asking("a-saved"), "https://torg.example.test");
        var bytes = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(bytes)) {
            out.writeObject(session.getAttribute(UserToasts.SESSION_ATTRIBUTE));
        }
        try (var in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            session.setAttribute(UserToasts.SESSION_ATTRIBUTE, in.readObject());
        }

        request("/", session);
        assertThat(codes()).containsExactly("a-saved");
    }

    @Test
    void theInterceptorHandsTheToastsOfARequestOn() {
        var interceptor = new UserToastInterceptor(toasts);
        var response = new MockHttpServletResponse();

        // A redirect keeps them.
        interceptor.postHandle(asking("one"), response, this, new ModelAndView("redirect:/a"));
        request("/a", session);
        assertThat(codes()).containsExactly("one");
        // An HTMX answer carries them; a page and a REST answer leave them alone.
        var htmx = asking("two");
        htmx.addHeader("HX-Request", "true");
        interceptor.postHandle(htmx, response, this, new ModelAndView("fragment"));
        assertThat(response.getHeader("HX-Trigger")).contains("\"code\":\"two\"");
        var restored = asking("three");
        restored.addHeader("HX-Request", "true");
        restored.addHeader("HX-History-Restore-Request", "true");
        interceptor.postHandle(restored, response, this, new ModelAndView("page"));
        assertThat(codes()).containsExactly("three");
        interceptor.postHandle(asking("four"), response, this, new ModelAndView("page"));
        interceptor.postHandle(request("/rest", session), response, this, null);
        interceptor.postHandle(request("/rest", session), response, this, new ModelAndView());
        // Without a session the toast is lost, and a broken target never breaks the answer.
        var anonymous = request("/a", null);
        publish(Severity.INFO, "five");
        interceptor.postHandle(anonymous, response, this, new ModelAndView("redirect:/b"));
        interceptor.postHandle(asking("six"), response, this, new ModelAndView("redirect:/a b"));
        assertThat(session.getAttribute(UserToasts.SESSION_ATTRIBUTE)).isNull();
    }
}
