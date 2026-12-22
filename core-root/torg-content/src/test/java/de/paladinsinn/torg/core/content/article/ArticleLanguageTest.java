/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The entries of the language menu of an article page (ADR-054): the name of a language is written in this language,
 * with a capital letter, and the entry of the language of the page is marked.
 */
class ArticleLanguageTest {
    @Test
    void namesEachLanguageInItselfAndMarksTheCurrentOne() {
        List<ArticleLanguage> entries = ArticleLanguage.of(
                List.of(Locale.ENGLISH, Locale.GERMAN, Locale.forLanguageTag("es")), Locale.GERMAN);

        assertThat(entries).containsExactly(
                new ArticleLanguage("en", "English", false),
                new ArticleLanguage("de", "Deutsch", true),
                new ArticleLanguage("es", "Español", false));
    }

    @Test
    void linksTheSamePageInTheLanguage() {
        assertThat(new ArticleLanguage("de", "Deutsch", false).href()).isEqualTo("?lang=de");
    }

    @Test
    void showsTheFlagsOfTheSupportedLanguagesOnly() {
        assertThat(new ArticleLanguage("en", "English", false).flag()).isEqualTo("gb.svg");
        assertThat(new ArticleLanguage("de", "Deutsch", false).flag()).isEqualTo("de.svg");
        assertThat(new ArticleLanguage("es", "Español", false).flag()).isEqualTo("es.svg");
        assertThat(new ArticleLanguage("fr", "Français", false).flag()).isEqualTo("fr.svg");
        assertThat(new ArticleLanguage("it", "Italiano", false).flag()).isNull();
    }

    @Test
    void anArticleInAnotherLanguageThanRequestedDiffers() {
        assertThat(ArticleLanguage.differs(Locale.ENGLISH, Locale.GERMAN)).isTrue();
        assertThat(ArticleLanguage.differs(Locale.GERMAN, Locale.GERMANY)).isFalse();
        assertThat(ArticleLanguage.differs(Locale.ENGLISH, Locale.UK)).isFalse();
    }

    @Test
    void marksTheLanguageOfTheCurrentLocaleWhateverItsCountry() {
        assertThat(ArticleLanguage.of(List.of(Locale.GERMAN), Locale.GERMANY)).extracting(ArticleLanguage::current)
                .containsExactly(true);
    }
}
