/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.UnaryOperator;

/** The texts of the consent dialog and of the cookie settings, from {@value #BUNDLE} (ADR-044, ADR-067). */
public final class CookieTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "torg/i18n/cookies";

    private static final ResourceBundle.Control NO_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private CookieTexts() {
    }

    /**
     * @param locale the language; an unknown language selects English.
     * @return a function from key to text.
     */
    public static UnaryOperator<String> forLocale(final Locale locale) {
        return ResourceBundle.getBundle(BUNDLE, locale, CookieTexts.class.getClassLoader(), NO_FALLBACK)::getString;
    }
}
