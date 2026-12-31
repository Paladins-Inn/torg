/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The text fields of a language variant (ADR-065), for example the fields that an editor translates with AI (ADR-071).
 */
public enum ArticleField {
    /** The title, plain text. */
    TITLE(false, ArticleVariant.MAX_TITLE),
    /** The teaser, Markdown. */
    TEASER(true, ArticleVariant.MAX_TEASER),
    /** The article text, Markdown. */
    TEXT(true, ArticleVariant.MAX_TEXT),
    /** The alternative text of the title image, plain text. */
    TITLE_IMAGE_ALT(false, ArticleVariant.MAX_ALT);

    private final boolean markdown;
    private final int maxLength;

    ArticleField(final boolean markdown, final int maxLength) {
        this.markdown = markdown;
        this.maxLength = maxLength;
    }

    /**
     * @return whether the field holds Markdown.
     */
    public boolean markdown() {
        return markdown;
    }

    /**
     * @return the longest text of the field.
     */
    public int maxLength() {
        return maxLength;
    }

    /**
     * @return the name of the field in forms and messages, for example {@code title-image-alt}.
     */
    public String code() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * @param code the name of a field in forms, for example {@code teaser}; may be {@code null}.
     * @return the field; empty for an unknown name.
     */
    public static Optional<ArticleField> of(final String code) {
        return Arrays.stream(values()).filter(field -> field.code().equals(code)).findFirst();
    }
}
