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
 * @param aiAssisted    whether an editor took the output of an AI service into the variant (ADR-071); the flag stays
 *                      when the text changes later.
 */
public record ArticleVariant(String language, String title, String teaser, String text, String titleImageAlt,
                             boolean aiAssisted) {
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
     * @param aiAssisted    whether the variant holds AI output.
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
     * Creates a variant without AI output.
     *
     * @param language      the language code.
     * @param title         the title.
     * @param teaser        the teaser.
     * @param text          the article text.
     * @param titleImageAlt the alternative text of the title image.
     */
    public ArticleVariant(final String language, final String title, final String teaser, final String text,
                          final String titleImageAlt) {
        this(language, title, teaser, text, titleImageAlt, false);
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
        this(language, title, teaser, text, "", false);
    }

    /**
     * @return the variant without the alternative text of the title image.
     */
    public ArticleVariant withoutTitleImageAlt() {
        return new ArticleVariant(language, title, teaser, text, "", aiAssisted);
    }

    /**
     * @param assisted whether the variant holds AI output.
     * @return the variant with the flag; the texts stay.
     */
    public ArticleVariant withAiAssisted(final boolean assisted) {
        return new ArticleVariant(language, title, teaser, text, titleImageAlt, assisted);
    }

    /**
     * @param field the field.
     * @return the text of the field.
     */
    public String field(final ArticleField field) {
        return switch (field) {
            case TITLE -> title;
            case TEASER -> teaser;
            case TEXT -> text;
            case TITLE_IMAGE_ALT -> titleImageAlt;
        };
    }

    /**
     * @param field the field.
     * @param value the new text of the field.
     * @return the variant with the text in the field; the other fields and the flag stay.
     */
    public ArticleVariant withField(final ArticleField field, final String value) {
        return new ArticleVariant(language, field == ArticleField.TITLE ? value : title,
                field == ArticleField.TEASER ? value : teaser, field == ArticleField.TEXT ? value : text,
                field == ArticleField.TITLE_IMAGE_ALT ? value : titleImageAlt, aiAssisted);
    }

    /**
     * @param other another variant, for example a translation.
     * @return the variant with the texts of {@code other} in the fields that are blank here; existing texts and the flag
     *         stay.
     */
    public ArticleVariant filledWith(final ArticleVariant other) {
        ArticleVariant filled = this;
        for (ArticleField field : ArticleField.values()) {
            if (field(field).isBlank() && !other.field(field).isBlank()) {
                filled = filled.withField(field, other.field(field));
            }
        }
        return filled;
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
