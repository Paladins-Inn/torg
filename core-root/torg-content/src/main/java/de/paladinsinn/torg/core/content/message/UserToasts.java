/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import de.paladinsinn.torg.core.application.message.ToastTexts;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.web.util.WebUtils;
import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Collects the toasts of the user of the current request and delivers each of them once (ADR-024).
 *
 * <p><b>Collecting.</b> A toast counts after the commit of the surrounding transaction, so a change that is rolled back
 * shows nothing. Without a transaction, and in a listener that runs after the commit, it counts at once. The toasts
 * belong to the request of the publishing thread; an event without a request, for example of a job or of a message from
 * another system, shows nothing. A failure is logged and never reaches the action.</p>
 *
 * <p><b>Delivery.</b> A page that is rendered in the same request takes its toasts in the toast region. A redirect keeps
 * them in the session of the user for the page it leads to ({@link #keep}); the session is shared by the replicas where
 * the application stores it in Redis. An answer to an HTMX request carries them in the header {@code HX-Trigger}
 * ({@link #answer}). The path of the page keeps the messages of actions in parallel tabs apart, unless both lead to the
 * same page. No session is created: without one, {@link #keep} reports it, and the caller uses its own transport.</p>
 *
 * <p><b>Several results.</b> By default, a request shows its first result only. An application whose requests make
 * several changes sets {@code torg.messages.all-results}: a request then shows the message of every change, in the order
 * of the changes and each message once, and the page gives the user the time to read them one after the other.</p>
 */
@Slf4j
public class UserToasts {
    /** The event that {@code messages.js} gets from the header {@code HX-Trigger}. */
    public static final String EVENT = "torg:toasts";
    /** The header of an answer to an HTMX request. */
    public static final String HX_TRIGGER = "HX-Trigger";
    /** The session attribute of the toasts that wait for the page of a redirect. */
    static final String SESSION_ATTRIBUTE = UserToasts.class.getName() + ".waiting";
    /** The request attribute of the toasts of the request. */
    static final String REQUEST_ATTRIBUTE = UserToasts.class.getName() + ".requested";
    /** A toast whose page is never opened is dropped after this time. */
    static final Duration LIFETIME = Duration.ofMinutes(2);

    private final List<ToastTexts> texts;
    private final Clock clock;
    private final boolean allResults;
    // The header holds ASCII only, so every other character of a text is escaped.
    private final JsonMapper json = JsonMapper.builder().enable(JsonWriteFeature.ESCAPE_NON_ASCII).build();

    /**
     * Shows the first result of a request only.
     *
     * @param texts the texts of the modules and of the application, in their order.
     * @param clock the clock.
     */
    public UserToasts(final List<ToastTexts> texts, final Clock clock) {
        this(texts, clock, false);
    }

    /**
     * @param texts      the texts of the modules and of the application, in their order.
     * @param clock      the clock.
     * @param allResults whether a request shows the result of every change that it made.
     */
    public UserToasts(final List<ToastTexts> texts, final Clock clock, final boolean allResults) {
        this.texts = List.copyOf(texts);
        this.clock = clock;
        this.allResults = allResults;
    }

    /**
     * @param toast the toast for the user of the current request.
     */
    // No @TransactionalEventListener: an event publication registry on the class path, for example of Spring Modulith,
    // would store every event of such a listener in the database of the application.
    @EventListener
    public void on(final UserToastRequested toast) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(final int status) {
                    if (status == STATUS_COMMITTED) {
                        collect(toast);
                    }
                }
            });
        } else {
            collect(toast);
        }
    }

    private void collect(final UserToastRequested toast) {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes current) {
                add(current.getRequest(), toast);
            } else {
                log.debug("Toast not shown: no request. code={}", toast.code());
            }
        } catch (RuntimeException failure) {
            // The action is committed: a message that fails must not turn it into an error.
            log.warn("Toast not shown. code={}, reason={}", toast.code(), failure.toString());
        }
    }

    /**
     * One action shows one result: the first success of a request counts, for example the created arbitration. With
     * {@code allResults}, every message counts once.
     */
    private void add(final HttpServletRequest request, final UserToastRequested toast) {
        List<UserToastRequested> requested = new ArrayList<>(requested(request));
        if (allResults ? requested.contains(toast) : hasResult(requested, toast)) {
            log.debug("Toast not shown: the request has this message or a result already. code={}", toast.code());
            return;
        }
        requested.add(toast);
        request.setAttribute(REQUEST_ATTRIBUTE, List.copyOf(requested));
    }

    private static boolean hasResult(final List<UserToastRequested> requested, final UserToastRequested toast) {
        return toast.severity() == UserToastRequested.Severity.SUCCESS
                && requested.stream().anyMatch(other -> other.severity() == toast.severity());
    }

    @SuppressWarnings("unchecked")
    private static List<UserToastRequested> requested(final HttpServletRequest request) {
        return (List<UserToastRequested>) Objects.requireNonNullElse(request.getAttribute(REQUEST_ATTRIBUTE),
                List.of());
    }

    /**
     * Keeps the toasts of the request for the page of a redirect.
     *
     * @param request the request that answers with the redirect.
     * @param target  the target of the redirect below the context path, or an absolute address.
     * @return {@code false} if toasts would be lost because the user has no session.
     */
    public boolean keep(final HttpServletRequest request, final String target) {
        List<UserToastRequested> toasts = take(request);
        if (toasts.isEmpty()) {
            return true;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        String path = normalized(URI.create(target).getPath());
        synchronized (WebUtils.getSessionMutex(session)) {
            ArrayList<StoredToast> waiting = waiting(session);
            toasts.forEach(toast -> waiting.add(StoredToast.of(toast, path, clock.instant())));
            session.setAttribute(SESSION_ATTRIBUTE, waiting);
        }
        return true;
    }

    /**
     * Puts the toasts of the request into the answer to an HTMX request; {@code messages.js} shows them.
     *
     * @param request  the HTMX request.
     * @param response the response, not committed yet.
     * @param locale   the language of the user.
     */
    public void answer(final HttpServletRequest request, final HttpServletResponse response, final Locale locale) {
        List<Sent> toasts = views(take(request), locale).stream()
                .map(toast -> new Sent(toast.severity().key(), toast.code(), toast.title(), toast.text())).toList();
        if (!toasts.isEmpty()) {
            response.setHeader(HX_TRIGGER, json.writeValueAsString(Map.of(EVENT, Map.of("toasts", toasts))));
        }
    }

    /**
     * A toast in the header, with the names that {@code messages.js} reads.
     *
     * @param severity the severity.
     * @param code     the code.
     * @param title    the title.
     * @param text     the text.
     */
    private record Sent(String severity, String code, String title, String text) {
    }

    /**
     * Publishes the request for a toast from a class without a publisher of its own, for example a redirect of the web
     * layer.
     *
     * @param request the request.
     * @param toast   the toast.
     * @return the component that delivers it; empty if the application has none.
     */
    public static Optional<UserToasts> publish(final HttpServletRequest request, final UserToastRequested toast) {
        Optional<UserToasts> toasts = find(request);
        toasts.ifPresent(found -> Objects.requireNonNull(WebApplicationContextUtils.getWebApplicationContext(
                request.getServletContext())).publishEvent(toast));
        return toasts;
    }

    /**
     * Takes the toasts of the page that is rendered now; the toast region of the shared layout parts calls it.
     *
     * @param locale the language of the page.
     * @return the toasts of the current request and those that waited for its page; empty outside of a request.
     */
    public static List<ToastView> forPage(final Locale locale) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes current)) {
            return List.of();
        }
        HttpServletRequest request = current.getRequest();
        return find(request).map(toasts -> toasts.views(toasts.take(request), locale)).orElse(List.of());
    }

    /**
     * @param request a request of the application.
     * @return the component of the application; empty if the application has none.
     */
    public static Optional<UserToasts> find(final HttpServletRequest request) {
        ApplicationContext context = WebApplicationContextUtils.getWebApplicationContext(request.getServletContext());
        return context == null ? Optional.empty()
                : Optional.ofNullable(context.getBeanProvider(UserToasts.class).getIfAvailable());
    }

    /**
     * Looks whether the page of a request will show toasts, without taking them, for example to leave out a message that
     * would only repeat a known state beside the result of an action.
     *
     * @param request the request whose page is rendered later.
     * @return whether toasts of the request or of a redirect wait for the page.
     */
    public static boolean waitFor(final HttpServletRequest request) {
        return find(request).map(toasts -> !requested(request).isEmpty() || toasts.waitInSession(request))
                .orElse(false);
    }

    private boolean waitInSession(final HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Instant oldest = clock.instant().minus(LIFETIME);
        String path = path(request);
        return session != null && waiting(session).stream()
                .anyMatch(toast -> toast.target().equals(path) && !toast.created().isBefore(oldest));
    }

    private static String path(final HttpServletRequest request) {
        return normalized(request.getRequestURI().substring(request.getContextPath().length()));
    }

    /** Takes the toasts of the request and those in the session that wait for its page; each is taken once. */
    private List<UserToastRequested> take(final HttpServletRequest request) {
        List<UserToastRequested> result = new ArrayList<>();
        HttpSession session = request.getSession(false);
        if (session != null) {
            result.addAll(takeWaiting(session, path(request)));
        }
        result.addAll(requested(request));
        request.removeAttribute(REQUEST_ATTRIBUTE);
        return result;
    }

    private List<UserToastRequested> takeWaiting(final HttpSession session, final String path) {
        synchronized (WebUtils.getSessionMutex(session)) {
            ArrayList<StoredToast> waiting = waiting(session);
            if (waiting.isEmpty()) {
                return List.of();
            }
            Instant oldest = clock.instant().minus(LIFETIME);
            waiting.removeIf(toast -> toast.created().isBefore(oldest));
            List<StoredToast> found = waiting.stream().filter(toast -> toast.target().equals(path)).toList();
            waiting.removeAll(found);
            if (waiting.isEmpty()) {
                session.removeAttribute(SESSION_ATTRIBUTE);
            } else {
                session.setAttribute(SESSION_ATTRIBUTE, waiting);
            }
            return found.stream().map(StoredToast::event).toList();
        }
    }

    @SuppressWarnings("unchecked")
    private static ArrayList<StoredToast> waiting(final HttpSession session) {
        return new ArrayList<>((List<StoredToast>) Objects.requireNonNullElse(session.getAttribute(SESSION_ATTRIBUTE),
                List.of()));
    }

    private static String normalized(final String path) {
        return path.isEmpty() ? "/" : path;
    }

    private List<ToastView> views(final List<UserToastRequested> toasts, final Locale locale) {
        var titles = MessageTexts.forLocale(locale);
        List<ToastView> result = new ArrayList<>();
        int before = 0;
        for (UserToastRequested toast : toasts) {
            ToastSeverity severity = ToastSeverity.valueOf(toast.severity().name());
            Optional<String> text = texts.stream().map(source -> source.text(toast.code(), toast.arguments(), locale))
                    .flatMap(Optional::stream).findFirst();
            if (text.isEmpty()) {
                log.warn("Toast not shown: no text for its code. code={}", toast.code());
                continue;
            }
            ToastView view = ToastView.builder().code(toast.code()).severity(severity)
                    .title(titles.apply("messages.severity." + severity.key())).text(text.get()).before(before)
                    .visible(true).build();
            result.add(view);
            if (allResults && view.autoHide()) {
                before++;
            }
        }
        return result;
    }
}
