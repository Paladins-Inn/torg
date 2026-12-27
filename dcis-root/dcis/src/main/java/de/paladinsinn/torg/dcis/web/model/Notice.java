/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.content.message.ToastAction;
import de.paladinsinn.torg.core.content.message.ToastSeverity;
import de.paladinsinn.torg.core.content.message.ToastView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.Arrays;
import java.util.Optional;

/**
 * The notifications that a page shows as a toast after a redirect: the request parameter {@code notice} names one of
 * them by its code. The codes are a fixed list; an unknown code shows nothing, and no free text ever reaches the page.
 * The parameter needs no session, so an anonymous visitor gets the notification without one (ADR-043, ADR-024).
 */
public enum Notice {
    /** A page needs a login. */
    LOGIN_REQUIRED("login-required", Severity.INFO),
    /** A page does not exist, or the visitor may not see the object it shows. */
    NOT_FOUND("not-found", Severity.INFO),
    /** The login at the identity provider did not succeed. */
    LOGIN_FAILED("login-failed", Severity.WARNING),
    /** The system information is saved (ADR-059). */
    SYSTEM_INFORMATION_SAVED("system-information-saved", Severity.INFO),
    /** The current system information is deleted (ADR-059). */
    SYSTEM_INFORMATION_DELETED("system-information-deleted", Severity.INFO),
    /** Another administrator changed the system information in the meantime (ADR-059). */
    SYSTEM_INFORMATION_CONFLICT("system-information-conflict", Severity.WARNING),
    /** An arbitration is started or saved (ADR-060). */
    ARBITRATION_SAVED("arbitration-saved", Severity.INFO),
    /** An arbitration is deleted (ADR-060). */
    ARBITRATION_DELETED("arbitration-deleted", Severity.INFO),
    /** A deleted arbitration is restored (ADR-060). */
    ARBITRATION_RESTORED("arbitration-restored", Severity.INFO),
    /** Another user changed the arbitration after the user opened it (ADR-060). */
    ARBITRATION_CONFLICT("arbitration-conflict", Severity.WARNING),
    /** The judge that an admin chose is barred from the arbitration; the text names no reason (ADR-060). */
    ARBITRATION_JUDGE_CONFLICT("arbitration-judge-conflict", Severity.WARNING),
    /** A new blacklist entry names the preceding judge of an arbitration of the user; the judge stays (ADR-060). */
    ARBITRATION_JUDGE_STAYS("arbitration-judge-stays", Severity.INFO),
    /** A signed-in user who is no admin opened an admin page (ADR-059). */
    ACCESS_DENIED_ADMIN("access-denied-admin", Severity.WARNING),
    /**
     * An HTMX request failed: a server error, a network error, or another client error than a missing object. The
     * page stays, and {@code dcis.js} shows the toast and an error mark (concept accessability.adoc, A11Y-19).
     */
    REQUEST_FAILED("request-failed", Severity.WARNING);

    /** The request parameter that carries the code. */
    public static final String PARAMETER = "notice";
    /**
     * The event that the header {@code HX-Trigger} of an HTMX answer fires on the element of the request; its detail
     * names the notification by its {@code code}, and {@code dcis.js} shows its toast without leaving the page.
     */
    public static final String EVENT = "dcis-notice";

    private final String code;
    private final Severity severity;

    Notice(final String code, final Severity severity) {
        this.code = code;
        this.severity = severity;
    }

    /**
     * @param code the value of the request parameter; may be {@code null}.
     * @return the notification of the code; empty for a missing or unknown code.
     */
    public static Optional<Notice> of(final String code) {
        return Arrays.stream(values()).filter(notice -> notice.code.equals(code)).findFirst();
    }

    /**
     * @return the code of the notification in the request parameter.
     */
    public String code() {
        return code;
    }

    /**
     * @return the key of the localised text of the notification.
     */
    public String key() {
        return "notice." + code;
    }

    /**
     * @return the severity, which decides the colour, the icon, the ARIA role, and the dismissal of the toast.
     */
    public Severity severity() {
        return severity;
    }

    /**
     * @return whether the toast offers the login to a visitor who is not signed in.
     */
    public boolean offersLogin() {
        return this != NOT_FOUND && this != REQUEST_FAILED;
    }

    /**
     * @return whether an HTMX request shows the notification in place: as a toast and with an error mark at the
     *         element of the request, without leaving the page. The shared layout carries the toast of such a
     *         notification as a template, so the text comes from the bundles: a missing object, and a failed request
     *         that {@code dcis.js} reports itself.
     */
    public boolean inPlace() {
        return this == NOT_FOUND || this == REQUEST_FAILED;
    }

    /**
     * @return the key of the localised text of the error mark at the element of an HTMX request
     *         (see {@link #inPlace()}).
     */
    public String markKey() {
        return key() + ".mark";
    }

    /**
     * @return the value of the header {@code HX-Trigger} that shows the notification in place: the event
     *         {@value #EVENT} with the code as detail.
     */
    public String trigger() {
        return "{\"" + EVENT + "\":{\"code\":\"" + code + "\"}}";
    }

    /**
     * @return the path of the home page with the notification, below the context path.
     */
    public String path() {
        return at(Frame.HOME);
    }

    /**
     * @param path a path below the context path, without query.
     * @return the path with the notification, so the page shows its toast.
     */
    public String at(final String path) {
        return path + "?" + PARAMETER + "=" + code;
    }

    /**
     * @param t        the localizer of the page.
     * @param visible  whether the toast shows without JavaScript as well and carries its code: the toast of a loaded page,
     *                 not the content of a template.
     * @param loginUrl the start of the login that the toast offers; {@code null} for none.
     * @return the shared toast of {@code torg-content} (ADR-024).
     */
    public ToastView toast(final MessageLocalizer t, final boolean visible, final String loginUrl) {
        return ToastView.builder()
                .code(visible ? code : null)
                .severity(severity.shared())
                .title(t.text(severity.key()))
                .text(t.text(key()))
                .action(loginUrl == null ? null : new ToastAction(t.text("nav.login"), loginUrl, "bi-key-fill"))
                .visible(visible)
                .build();
    }

    /**
     * The severities of the toasts (ADR-024) with the shared rules of {@link ToastSeverity}: {@code INFO} closes itself
     * after {@value #AUTO_HIDE_DELAY_MS} ms,
     * {@code WARNING} stays until the visitor closes it. A toast with an action, for example the link to the login,
     * stays until closed whatever its severity (WCAG 2.2.1, A11Y-15). Every toast can be closed by hand.
     */
    public enum Severity {
        /** A hint; closes itself. */
        INFO(ToastSeverity.INFO),
        /** A problem the visitor should notice; stays until closed. */
        WARNING(ToastSeverity.WARNING);

        /** The time in milliseconds after which a toast that closes itself disappears (ADR-024). */
        public static final int AUTO_HIDE_DELAY_MS = ToastSeverity.AUTO_HIDE_DELAY_MS;

        private final ToastSeverity shared;

        Severity(final ToastSeverity shared) {
            this.shared = shared;
        }

        /**
         * @return the severity of the shared toast.
         */
        public ToastSeverity shared() {
            return shared;
        }

        /**
         * @return the lowercase name of the severity, the suffix of the CSS class {@code torg-toast-<name>}.
         */
        public String cssName() {
            return shared.key();
        }

        /**
         * @return the key of the localised title of the toast.
         */
        public String key() {
            return "notice.severity." + cssName();
        }

        /**
         * @return the Bootstrap Icons class of the toast.
         */
        public String icon() {
            return shared.icon();
        }

        /**
         * @return whether the toast closes itself.
         */
        public boolean autoHide() {
            return shared.autoHide(false);
        }

        /**
         * @return the delay in milliseconds before the toast closes itself; {@code 0} for a toast that stays.
         */
        public int delayMs() {
            return shared.delayMs(false);
        }

        /**
         * @param action whether the toast offers an action, for example the link to the login.
         * @return whether the toast closes itself: never with an action, so a keyboard user can reach it.
         */
        public boolean autoHide(final boolean action) {
            return shared.autoHide(action);
        }

        /**
         * @param action whether the toast offers an action.
         * @return the delay in milliseconds before the toast closes itself; {@code 0} for a toast that stays.
         */
        public int delayMs(final boolean action) {
            return shared.delayMs(action);
        }
    }
}
