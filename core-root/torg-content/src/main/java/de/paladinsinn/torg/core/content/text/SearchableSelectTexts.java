/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.text;

import java.util.Locale;
import java.util.function.Function;

/**
 * The UI texts of the shared searchable select boxes (ADR-034, ADR-044), from the bundles
 * {@value #BUNDLE}{@code [_de|_es|_fr].properties} of {@code torg-content}. The layout of the application passes them
 * as data attributes to the script {@code /torg/js/searchable-selects.js}; the script fills the placeholder
 * {@code {0}}.
 */
public final class SearchableSelectTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-searchable-selects";

    private SearchableSelectTexts() {
    }

    /**
     * @param locale the language of the texts; {@code null} or an unknown language selects English.
     * @return a function from key to text; an unknown key returns the key itself.
     */
    public static Function<String, String> forLocale(final Locale locale) {
        return BundleTexts.forLocale(BUNDLE, locale);
    }
}
