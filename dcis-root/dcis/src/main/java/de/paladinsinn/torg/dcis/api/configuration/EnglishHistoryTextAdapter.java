/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;

import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The texts of the history service in English (ADR-053): the default texts of the entries and the display names of the
 * data object types. History entries are written in English only, whatever the language of the request or of the
 * server. The texts therefore live in a file of their own ({@value #TEXTS_BUNDLE}), apart from the translated UI
 * bundles (ADR-044), and the adapter reads only that file, never a translation next to it.
 */
public class EnglishHistoryTextAdapter implements HistoryTextPort {
    /** The base name of the file with the English texts of the history entries. */
    public static final String TEXTS_BUNDLE = "dcis/history-texts";

    /** The placeholders {@code {0}}, {@code {1}}, ... of a text, as in the UI texts (ADR-044). */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private final ResourceBundle texts;

    /** Reads the English texts of {@value #TEXTS_BUNDLE}. */
    // Explicit constructor: it delegates with the default base name.
    public EnglishHistoryTextAdapter() {
        this(TEXTS_BUNDLE);
    }

    /**
     * @param baseName the base name of the file with the English texts.
     * @throws java.util.MissingResourceException if the file does not exist.
     */
    // Explicit constructor: it loads the resource bundle with a special control.
    EnglishHistoryTextAdapter(final String baseName) {
        // Locale.ROOT and no fallback: only the base file is read, neither the request's nor the server's language.
        this.texts = ResourceBundle.getBundle(Objects.requireNonNull(baseName, "baseName"), Locale.ROOT,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }

    /**
     * @param key       the key of the text.
     * @param arguments the arguments of the placeholders; missing or {@code null} arguments become empty.
     * @return the English text with its placeholders replaced; the key itself if there is no such text.
     */
    @Override
    public String text(final String key, final Object... arguments) {
        Matcher matcher = PLACEHOLDER.matcher(texts.containsKey(key) ? texts.getString(key) : key);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            Object value = index < arguments.length ? arguments[index] : null;
            matcher.appendReplacement(result, Matcher.quoteReplacement(value != null ? value.toString() : ""));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
