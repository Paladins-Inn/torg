/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import lombok.Getter;

/**
 * A command violates a rule of the articles (ADR-065). The code names the rule, so the UI can show a localised text.
 */
@Getter
public class ArticleRuleException extends RuntimeException {
    /** The language is not one of {@link ArticleLanguage}. */
    public static final String LANGUAGE = "language";
    /** A title, teaser, or text is too long. */
    public static final String TOO_LONG = "too-long";
    /** The command is not allowed in the state of the article. */
    public static final String STATE = "state";
    /** A release needs a variant with title, teaser, and text. */
    public static final String INCOMPLETE = "incomplete";
    /** The title image must be one of the images of the article. */
    public static final String IMAGE_NOT_ATTACHED = "image-not-attached";

    /** The code of the violated rule. */
    private final String code;

    /**
     * @param code the code of the violated rule.
     */
    public ArticleRuleException(final String code) {
        super("Article rule violated: " + code);
        this.code = code;
    }
}
