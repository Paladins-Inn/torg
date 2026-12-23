/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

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
    LOGIN_FAILED("login-failed", Severity.WARNING);

    /** The request parameter that carries the code. */
    public static final String PARAMETER = "notice";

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
        return this != NOT_FOUND;
    }

    /**
     * @return the path of the home page with the notification, below the context path.
     */
    public String path() {
        return Frame.HOME + "?" + PARAMETER + "=" + code;
    }

    /**
     * The severities of the toasts (ADR-024): {@code INFO} closes itself after {@value #AUTO_HIDE_DELAY_MS} ms,
     * {@code WARNING} stays until the visitor closes it. Both can be closed by hand.
     */
    public enum Severity {
        /** A hint; polite announcement, closes itself. */
        INFO("info", "bi-info-circle-fill", "status", "polite", true),
        /** A problem the visitor should notice; assertive announcement, stays until closed. */
        WARNING("warning", "bi-exclamation-triangle-fill", "alert", "assertive", false);

        /** The time in milliseconds after which a toast that closes itself disappears (ADR-024). */
        public static final int AUTO_HIDE_DELAY_MS = 6000;

        private final String name;
        private final String icon;
        private final String ariaRole;
        private final String ariaLive;
        private final boolean autoHide;

        Severity(final String name, final String icon, final String ariaRole, final String ariaLive,
                 final boolean autoHide) {
            this.name = name;
            this.icon = icon;
            this.ariaRole = ariaRole;
            this.ariaLive = ariaLive;
            this.autoHide = autoHide;
        }

        /**
         * @return the lowercase name of the severity, the suffix of the CSS class {@code dcis-toast-<name>}.
         */
        public String cssName() {
            return name;
        }

        /**
         * @return the key of the localised title of the toast.
         */
        public String key() {
            return "notice.severity." + name;
        }

        /**
         * @return the Bootstrap Icons class of the toast.
         */
        public String icon() {
            return icon;
        }

        /**
         * @return the ARIA role of the toast: {@code status} or {@code alert}.
         */
        public String ariaRole() {
            return ariaRole;
        }

        /**
         * @return the ARIA live politeness of the toast: {@code polite} or {@code assertive}.
         */
        public String ariaLive() {
            return ariaLive;
        }

        /**
         * @return whether the toast closes itself.
         */
        public boolean autoHide() {
            return autoHide;
        }

        /**
         * @return the delay in milliseconds before the toast closes itself; {@code 0} for a toast that stays.
         */
        public int delayMs() {
            return autoHide ? AUTO_HIDE_DELAY_MS : 0;
        }
    }
}
