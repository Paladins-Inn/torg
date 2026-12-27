/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The languages of the article variants (ADR-044, ADR-065). Drafts are generated in {@link #EN}.
 */
public enum ArticleLanguage {
    /** English (en-GB), the language of the drafts and the first fallback. */
    EN("en"),
    /** German. */
    DE("de"),
    /** French. */
    FR("fr"),
    /** Spanish (es-ES). */
    ES("es");

    /** The code of the default language. */
    public static final String DEFAULT = "en";

    private final String code;

    ArticleLanguage(final String code) {
        this.code = code;
    }

    /**
     * @return the language code, for example {@code en}.
     */
    public String code() {
        return code;
    }

    /**
     * @param code a language code; may be {@code null}.
     * @return the language of the code; empty for unknown codes.
     */
    public static Optional<ArticleLanguage> of(final String code) {
        return Arrays.stream(values()).filter(language -> language.code.equals(code)).findFirst();
    }
}
