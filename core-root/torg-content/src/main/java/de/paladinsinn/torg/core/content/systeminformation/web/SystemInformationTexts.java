/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import de.paladinsinn.torg.core.content.text.BundleTexts;

import java.util.Locale;
import java.util.function.Function;

/**
 * The UI texts of the shared fragments of the system information (ADR-059), from the bundles
 * {@value #BUNDLE}{@code [_de|_es|_fr].properties} of {@code torg-content}. The fragments take a function from key to
 * text, so an application MAY pass these texts or its own, for example from its {@code MessageSource}.
 */
public final class SystemInformationTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-system-information";

    private SystemInformationTexts() {
    }

    /**
     * @param locale the language of the texts; {@code null} or an unknown language selects English.
     * @return a function from key to text; an unknown key returns the key itself.
     */
    public static Function<String, String> forLocale(final Locale locale) {
        return BundleTexts.forLocale(BUNDLE, locale);
    }
}
