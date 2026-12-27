/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Objects;

/**
 * One language variant of an article (ADR-065). Teaser and text are Markdown; an image of the article is referenced as
 * {@code image:<uuid>}.
 *
 * @param language      the language code ({@link ArticleLanguage}).
 * @param title         the title.
 * @param teaser        the teaser (short text).
 * @param text          the article text.
 * @param titleImageAlt the alternative text of the title image in this language; empty for a decorative title image.
 */
public record ArticleVariant(String language, String title, String teaser, String text, String titleImageAlt) {
    /** The longest title (column {@code title}). */
    public static final int MAX_TITLE = 200;
    /** The longest teaser (column {@code teaser}). */
    public static final int MAX_TEASER = 2000;
    /** The longest text (column {@code text}). */
    public static final int MAX_TEXT = 50000;
    /** The longest alternative text of the title image (column {@code title_image_alt}). */
    public static final int MAX_ALT = 250;

    /**
     * Checks the language and the lengths; {@code null} texts become empty.
     *
     * @param language the language code.
     * @param title    the title.
     * @param teaser   the teaser.
     * @param text     the article text.
     * @param titleImageAlt the alternative text of the title image.
     * @throws ArticleRuleException if the language is unknown or a text is too long.
     */
    public ArticleVariant {
        if (ArticleLanguage.of(language).isEmpty()) {
            throw new ArticleRuleException(ArticleRuleException.LANGUAGE);
        }
        title = Objects.toString(title, "");
        teaser = Objects.toString(teaser, "");
        text = Objects.toString(text, "");
        titleImageAlt = Objects.toString(titleImageAlt, "").strip();
        if (title.length() > MAX_TITLE || teaser.length() > MAX_TEASER || text.length() > MAX_TEXT
                || titleImageAlt.length() > MAX_ALT) {
            throw new ArticleRuleException(ArticleRuleException.TOO_LONG);
        }
    }

    /**
     * Creates a variant without an alternative text of the title image, for example of a generated draft.
     *
     * @param language the language code.
     * @param title    the title.
     * @param teaser   the teaser.
     * @param text     the article text.
     */
    public ArticleVariant(final String language, final String title, final String teaser, final String text) {
        this(language, title, teaser, text, "");
    }

    /**
     * @return the variant without the alternative text of the title image.
     */
    public ArticleVariant withoutTitleImageAlt() {
        return new ArticleVariant(language, title, teaser, text);
    }

    /**
     * Creates a variant from generated texts and cuts them to the longest allowed lengths, so a long DCIS text never
     * stops the creation of a draft.
     *
     * @param language the language code.
     * @param title    the title; may be {@code null}.
     * @param teaser   the teaser; may be {@code null}.
     * @param text     the article text; may be {@code null}.
     * @return the variant.
     */
    public static ArticleVariant fitted(final String language, final String title, final String teaser,
                                        final String text) {
        return new ArticleVariant(language, cut(title, MAX_TITLE), cut(teaser, MAX_TEASER), cut(text, MAX_TEXT));
    }

    private static String cut(final String value, final int max) {
        String text = Objects.toString(value, "");
        return text.length() > max ? text.substring(0, max) : text;
    }

    /**
     * @return {@code true} if title, teaser, and text are not blank, which a release needs.
     */
    public boolean isComplete() {
        return !title.isBlank() && !teaser.isBlank() && !text.isBlank();
    }
}
