/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * The UI texts of the shared display of a history (ADR-044), from the bundles
 * {@value #BUNDLE}{@code [_de|_es|_fr].properties}. A text with arguments uses the patterns of {@link MessageFormat}.
 */
public final class HistoryTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-history";

    private final ResourceBundle resources;
    private final Locale locale;

    private HistoryTexts(final ResourceBundle resources, final Locale locale) {
        this.resources = resources;
        this.locale = locale;
    }

    /**
     * @param locale the language of the texts; an unknown language selects English.
     * @return the texts.
     */
    public static HistoryTexts forLocale(final Locale locale) {
        return new HistoryTexts(ResourceBundle.getBundle(BUNDLE, locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES)), locale);
    }

    /**
     * @return the language of the texts.
     */
    public Locale locale() {
        return locale;
    }

    /**
     * @param key  the key, which the bundles have.
     * @param args the arguments of the pattern; none for a plain text.
     * @return the text.
     */
    public String text(final String key, final Object... args) {
        String pattern = resources.getString(key);
        return args.length == 0 ? pattern : new MessageFormat(pattern, locale).format(args);
    }
}
