/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The AI provenance and the authors of an article (ADR-071): the flag of a variant stays with later changes, the label
 * shows only for a variant with AI output and without the switch of an editor, and every editor who saves is an author
 * once, with the present display name.
 */
class AiProvenanceTest {
    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private static final UUID EDITOR = new UUID(0, 0xe1);
    private static final UUID OTHER = new UUID(0, 0xe2);

    private static Article draft() {
        return Article.draft(new UUID(0, 1), "synthetic-faction", new SourceRef(SourceKind.MISSION, new UUID(0, 2)),
                new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW);
    }

    @Test
    void aVariantKeepsItsFlagThroughLaterChanges() {
        Article assisted = draft().withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN", "", true), NOW);
        Article changed = assisted.withVariant(new ArticleVariant("de", "SYN changed", "SYN", "SYN"), NOW);

        assertThat(changed.variants().get("de").aiAssisted()).isTrue();
        assertThat(changed.withVariant(new ArticleVariant("en", "SYN", "SYN", "SYN"), NOW).variants().get("en")
                .aiAssisted()).isFalse();
        assertThat(changed.withoutVariant("de", NOW).withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN"), NOW)
                .variants().get("de").aiAssisted()).as("a new variant").isFalse();
        assertThat(changed.isAiAssisted()).isTrue();
        assertThat(draft().isAiAssisted()).isFalse();
    }

    @Test
    void theLabelShowsForAVariantWithAiOutputUntilAnEditorHidesIt() {
        Article assisted = draft().withVariant(new ArticleVariant("de", "SYN", "SYN", "SYN", "", true), NOW);

        assertThat(assisted.showsAiLabel("de")).isTrue();
        assertThat(assisted.showsAiLabel("en")).isFalse();
        assertThat(assisted.showsAiLabel("fr")).isFalse();
        Article hidden = assisted.withAiLabelHidden(true);
        assertThat(hidden.showsAiLabel("de")).isFalse();
        assertThat(hidden.state()).isEqualTo(assisted.state());
        assertThat(hidden.modified()).isEqualTo(assisted.modified());
    }

    @Test
    void everyEditorIsAnAuthorOnceWithThePresentName() {
        Article article = draft().withAuthor(EDITOR, "SYN First").withAuthor(OTHER, "SYN Second");

        assertThat(article.authors()).containsExactly(new ArticleAuthor(EDITOR, "SYN First"),
                new ArticleAuthor(OTHER, "SYN Second"));
        assertThat(article.withAuthor(EDITOR, "SYN First")).isSameAs(article);
        assertThat(article.withAuthor(EDITOR, "SYN Renamed").authors()).containsExactly(
                new ArticleAuthor(EDITOR, "SYN Renamed"), new ArticleAuthor(OTHER, "SYN Second"));
        assertThat(article.withAuthor(null, "SYN")).isSameAs(article);
        assertThat(article.withAuthor(EDITOR, null)).isSameAs(article);
        assertThat(article.withAuthor(EDITOR, " ")).isSameAs(article);
    }

    @Test
    void anAuthorNeedsANameThatFitsTheColumn() {
        assertThatThrownBy(() -> new ArticleAuthor(EDITOR, " ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new ArticleAuthor(null, " SYN ").name()).isEqualTo("SYN");
        assertThat(new ArticleAuthor(EDITOR, "S".repeat(300)).name()).hasSize(ArticleAuthor.MAX_NAME);
    }

    @Test
    void theFieldsOfAVariantCanBeReadAndReplaced() {
        ArticleVariant variant = new ArticleVariant("en", "T", "Te", "Tx", "Alt", true);

        assertThat(variant.field(ArticleField.TITLE)).isEqualTo("T");
        assertThat(variant.field(ArticleField.TEASER)).isEqualTo("Te");
        assertThat(variant.field(ArticleField.TEXT)).isEqualTo("Tx");
        assertThat(variant.field(ArticleField.TITLE_IMAGE_ALT)).isEqualTo("Alt");
        assertThat(variant.withField(ArticleField.TITLE, "N")).isEqualTo(new ArticleVariant("en", "N", "Te", "Tx", "Alt", true));
        assertThat(variant.withField(ArticleField.TEASER, "N")).isEqualTo(new ArticleVariant("en", "T", "N", "Tx", "Alt", true));
        assertThat(variant.withField(ArticleField.TEXT, "N")).isEqualTo(new ArticleVariant("en", "T", "Te", "N", "Alt", true));
        assertThat(variant.withField(ArticleField.TITLE_IMAGE_ALT, "N"))
                .isEqualTo(new ArticleVariant("en", "T", "Te", "Tx", "N", true));
        assertThat(variant.withoutTitleImageAlt()).isEqualTo(new ArticleVariant("en", "T", "Te", "Tx", "", true));
        assertThat(variant.withAiAssisted(false).aiAssisted()).isFalse();
        assertThat(new ArticleVariant("en", "T", "Te", "Tx", "Alt").aiAssisted()).isFalse();
    }

    @Test
    void theFieldsHaveCodesAndLimits() {
        assertThat(ArticleField.TITLE_IMAGE_ALT.code()).isEqualTo("title-image-alt");
        assertThat(ArticleField.of("teaser")).contains(ArticleField.TEASER);
        assertThat(ArticleField.of("SYN")).isEmpty();
        assertThat(ArticleField.of(null)).isEmpty();
        assertThat(ArticleField.TEXT.markdown()).isTrue();
        assertThat(ArticleField.TITLE.markdown()).isFalse();
        assertThat(ArticleField.TEASER.maxLength()).isEqualTo(ArticleVariant.MAX_TEASER);
    }
}
