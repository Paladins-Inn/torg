/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.options.Cookie;

import java.util.List;

/**
 * The decision of a visitor about the optional cookies (ADR-067). Without it, the consent dialog lies modally over
 * every page of an application, so a UI test of anything else makes the decision before its first page.
 */
public final class UiConsent {
    /** The cookie with the decision of the visitor. */
    public static final String COOKIE = "TORG_CONSENT";
    private static final String ALL = "1.lang.tz";

    private UiConsent() {
    }

    /**
     * Allows all optional cookies in a browser context.
     *
     * @param context the browser context of the test
     * @param baseUrl the address of the application
     */
    public static void allowAll(BrowserContext context, String baseUrl) {
        context.addCookies(List.of(new Cookie(COOKIE, ALL).setUrl(baseUrl)));
    }
}
