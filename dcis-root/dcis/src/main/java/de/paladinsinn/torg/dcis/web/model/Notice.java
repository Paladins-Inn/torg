/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The notifications that the home page shows after a redirect: the request parameter {@code notice} names one of them
 * by its code. The codes are a fixed list; an unknown code shows nothing, and no free text ever reaches the page. The
 * parameter needs no session, so an anonymous visitor gets the notification without one (ADR-043).
 */
public enum Notice {
    /** A page needs a login. */
    LOGIN_REQUIRED("login-required"),
    /** A page does not exist, or the visitor may not see the object it shows. */
    NOT_FOUND("not-found");

    /** The request parameter that carries the code. */
    public static final String PARAMETER = "notice";

    private final String code;

    Notice(final String code) {
        this.code = code;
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
     * @return the path of the home page with the notification, below the context path.
     */
    public String path() {
        return Frame.HOME + "?" + PARAMETER + "=" + code;
    }
}
