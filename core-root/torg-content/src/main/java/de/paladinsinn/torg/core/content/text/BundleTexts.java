/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.text;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.function.Function;

/**
 * Reads the UI texts of the shared fragments and scripts from the resource bundles of {@code torg-content} (ADR-044).
 */
public final class BundleTexts {
    private BundleTexts() {
    }

    /**
     * @param baseName the base name of the bundles, for example {@code i18n/torg-messages}.
     * @param locale   the language of the texts; {@code null} or an unknown language selects English.
     * @return a function from key to text; an unknown key returns the key itself.
     */
    public static Function<String, String> forLocale(final String baseName, final Locale locale) {
        var bundle = ResourceBundle.getBundle(baseName, locale == null ? Locale.ROOT : locale,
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
