/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A translation of the AI service fills only the blank fields of a language version (ADR-071). All data is synthetic. */
class ArticleTranslationTest {
    private static final ArticleVariant TRANSLATION = new ArticleVariant("de", "KI Titel", "KI Anriss", "KI Text",
            "KI Alt");

    @Test
    void aTranslationFillsOnlyTheBlankFields() {
        ArticleVariant typed = new ArticleVariant("de", "Mein Titel", "", "  ");

        assertThat(typed.filledWith(TRANSLATION))
                .isEqualTo(new ArticleVariant("de", "Mein Titel", "KI Anriss", "KI Text", "KI Alt"));
    }

    @Test
    void withoutABlankFieldOrATextNothingChanges() {
        ArticleVariant complete = new ArticleVariant("de", "a", "b", "c", "d");

        assertThat(complete.filledWith(TRANSLATION)).isSameAs(complete);
        assertThat(complete.filledWith(new ArticleVariant("de", "", "", ""))).isSameAs(complete);
        ArticleVariant empty = new ArticleVariant("de", "", "", "");
        assertThat(empty.filledWith(new ArticleVariant("de", "", "  ", ""))).isSameAs(empty);
    }
}
