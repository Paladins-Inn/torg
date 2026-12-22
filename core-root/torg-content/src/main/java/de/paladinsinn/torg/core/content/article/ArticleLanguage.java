/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import java.util.List;
import java.util.Locale;

/**
 * A language of an article for the language selection of the article page (ADR-054). The label is the name of the language
 * in this language, so that a reader finds the own language whatever the language of the page is.
 *
 * @param tag     the language code, for example {@code de}.
 * @param label   the name of the language in this language, for example {@code Deutsch}.
 * @param current {@code true} for the language of the page.
 */
public record ArticleLanguage(String tag, String label, boolean current) {
    /**
     * @param available the languages of the article.
     * @param current   the language of the page.
     * @return the entries of the language menu, in the order of {@code available}.
     */
    public static List<ArticleLanguage> of(final List<Locale> available, final Locale current) {
        return available.stream()
                .map(language -> new ArticleLanguage(language.getLanguage(), name(language),
                        language.getLanguage().equals(current.getLanguage())))
                .toList();
    }

    /**
     * @param shown     the language of the article that the page shows.
     * @param requested the language that the reader asked for.
     * @return {@code true} if the page shows the article in another language than the reader asked for, because the
     * article has no variant in the requested language (ADR-054).
     */
    public static boolean differs(final Locale shown, final Locale requested) {
        return !shown.getLanguage().equals(requested.getLanguage());
    }

    /**
     * @return the link of the entry: the same page in this language.
     */
    public String href() {
        return "?lang=" + tag;
    }

    /**
     * @return the file name of the flag of the language below {@code /torg/flags/}, {@code null} if there is none.
     */
    public String flag() {
        return switch (tag) {
            case "en" -> "gb.svg";
            case "de" -> "de.svg";
            case "es" -> "es.svg";
            case "fr" -> "fr.svg";
            default -> null;
        };
    }

    private static String name(final Locale language) {
        String name = language.getDisplayLanguage(language);
        return name.substring(0, 1).toUpperCase(language) + name.substring(1);
    }
}
