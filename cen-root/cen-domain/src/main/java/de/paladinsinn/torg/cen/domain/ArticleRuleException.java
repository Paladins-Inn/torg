/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import lombok.Getter;

import java.util.List;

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
    /** The article has no variant in the language. */
    public static final String NO_VARIANT = "no-variant";
    /** An article keeps at least one variant. */
    public static final String LAST_VARIANT = "last-variant";
    /** A released article keeps at least one complete variant. */
    public static final String LAST_COMPLETE = "last-complete";
    /** The title image must be one of the images of the article. */
    public static final String IMAGE_NOT_ATTACHED = "image-not-attached";

    /** The article is about an operative whose handler does not consent to the naming (ADR-041). */
    public static final String OPERATIVE_CONSENT = "operative-consent";
    /** The article links to an operative whose handler does not consent to the naming, or that CEN does not know. */
    public static final String LINK_CONSENT = "link-consent";

    /** The code of the violated rule. */
    private final String code;
    /** The operatives without a consent; empty for every other rule. */
    private final transient List<SourceRef> operatives;

    /**
     * @param code the code of the violated rule.
     */
    public ArticleRuleException(final String code) {
        this(code, List.of());
    }

    /**
     * @param code       {@link #OPERATIVE_CONSENT} or {@link #LINK_CONSENT}.
     * @param operatives the operatives without a consent.
     */
    public ArticleRuleException(final String code, final List<SourceRef> operatives) {
        super("Article rule violated: " + code);
        this.code = code;
        this.operatives = List.copyOf(operatives);
    }
}
