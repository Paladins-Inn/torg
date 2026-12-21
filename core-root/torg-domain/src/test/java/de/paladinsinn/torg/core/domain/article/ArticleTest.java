/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.article;

import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the file-based {@link Article} (ADR-045): it carries its stable id, reader slug, title and raw text.
 */
class ArticleTest {

    @Test
    void carriesIdSlugTitleAndRawText() {
        UUID id = UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3");

        Article article = new Article(id, "changelog", "Changelog", "## Version 1.3.1");

        assertThat(article.id()).isEqualTo(id);
        assertThat(article.slug()).isEqualTo("changelog");
        assertThat(article.title()).isEqualTo("Changelog");
        assertThat(article.text()).isEqualTo("## Version 1.3.1");
    }

    @Test
    void anArticleWithoutLanguageIsEnglishAndTheDefault() {
        UUID id = UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3");

        assertThat(new Article(id, "imprint", "Imprint", "text").language()).isEqualTo(Locale.ENGLISH);
        assertThat(new Article(id, "imprint", "Imprint", "text", null).language()).isEqualTo(Locale.ENGLISH);
        assertThat(new Article(id, "imprint", "Imprint", "text").isDefaultLanguage()).isTrue();
    }

    @Test
    void aVariantInAnotherLanguageIsNoDefault() {
        UUID id = UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3");

        Article german = new Article(id, "imprint", "Impressum", "Text", Locale.GERMAN);

        assertThat(german.language()).isEqualTo(Locale.GERMAN);
        assertThat(german.isDefaultLanguage()).isFalse();
    }
}
