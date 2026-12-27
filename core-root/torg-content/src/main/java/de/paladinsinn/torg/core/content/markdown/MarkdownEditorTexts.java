/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.markdown;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.function.Function;

/**
 * The UI texts of the shared Markdown editor (ADR-026, ADR-044), from the bundles
 * {@value #BUNDLE}{@code [_de|_es|_fr].properties} of {@code torg-content}.
 */
public final class MarkdownEditorTexts {
    /** The base name of the bundles. */
    public static final String BUNDLE = "i18n/torg-markdown-editor";

    private MarkdownEditorTexts() {
    }

    /**
     * @param locale the language of the texts; {@code null} or an unknown language selects English.
     * @return a function from key to text; an unknown key returns the key itself.
     */
    public static Function<String, String> forLocale(final Locale locale) {
        var bundle = ResourceBundle.getBundle(BUNDLE, locale == null ? Locale.ROOT : locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
        return key -> {
            try {
                return bundle.getString(key);
            } catch (MissingResourceException e) {
                return key;
            }
        };
    }
}
