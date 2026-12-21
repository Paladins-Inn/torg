/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.article;


import java.util.Locale;
import java.util.UUID;

/**
 * Framework-free domain model for a standalone article (changelog, credits, rules notes).
 *
 * <p>Articles ship with the application as Markdown files (ADR-045). They are no catalog entry: they carry no
 * clearance, no products and no tags. {@code text} is the raw, un-rendered markup without the file's front matter;
 * product-gate censorship and markup rendering remain an adapter concern, exactly as for catalog text.
 *
 * @param id    stable identifier, kept from the former database row so API clients keep their references
 * @param slug  reader path segment ({@code /articles/<slug>}), the file name without its extension
 * @param title displayed page title
 * @param text  raw markup body
 * @param language language of the text; English is the default and the language of the file {@code <slug>.md}, a
 *                 variant is the file {@code <slug>.<lang>.md} (ADR-054)
 */
public record Article(
    UUID id,
    String slug,
    String title,
    String text,
    Locale language
) {
    /**
     * Normalises the language: a missing language means English, the default.
     */
    public Article {
        language = language == null ? Locale.ENGLISH : language;
    }

    /**
     * Creates an article in the default language, English.
     *
     * @param id    stable identifier
     * @param slug  reader path segment
     * @param title displayed page title
     * @param text  raw markup body
     */
    public Article(final UUID id, final String slug, final String title, final String text) {
        this(id, slug, title, text, Locale.ENGLISH);
    }

    /**
     * Tells whether this article is in the default language.
     *
     * @return {@code true} for English
     */
    public boolean isDefaultLanguage() {
        return Locale.ENGLISH.getLanguage().equals(language.getLanguage());
    }
}
