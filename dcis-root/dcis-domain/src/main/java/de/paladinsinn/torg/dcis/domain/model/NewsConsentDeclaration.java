/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.List;
import java.util.Objects;

/**
 * The declaration that a handler confirms with the consent to the naming of an operative in Core Earth News (ADR-041),
 * in one language. The version is a date in ISO 8601; all languages of a version have the same content. The text of a
 * version never changes.
 *
 * @param version    the version.
 * @param language   the ISO 639-1 code of the language.
 * @param paragraphs the paragraphs of the text, as plain text.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentDeclaration(String version, String language, List<String> paragraphs) {
    /**
     * Validates the declaration.
     *
     * @param version    the version.
     * @param language   the language.
     * @param paragraphs the paragraphs of the text.
     */
    public NewsConsentDeclaration {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(language, "language");
        paragraphs = List.copyOf(paragraphs);
        if (paragraphs.isEmpty()) {
            throw new IllegalArgumentException("A declaration has a text. version=" + version + ", language=" + language);
        }
    }

    /**
     * @return the text; an empty line separates the paragraphs.
     */
    public String text() {
        return String.join("\n\n", paragraphs);
    }
}
