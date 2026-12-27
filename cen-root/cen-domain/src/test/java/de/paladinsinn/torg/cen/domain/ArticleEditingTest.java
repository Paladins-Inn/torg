/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The rules of the editing page (ADR-065): the alternative text of the title image for each language, only complete
 * variants for readers, no released article without a complete variant, and the end of an unedited draft.
 */
class ArticleEditingTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final ArticleVariant EN = new ArticleVariant("en", "SYN", "SYN", "SYN", " SYN alt ");
    private static final ArticleVariant DE = new ArticleVariant("de", "SYN", "SYN", "SYN", "SYN Alternativtext");

    private static Article article(final SourceKind kind) {
        return Article.draft(UUID.randomUUID(), "delphi-council", new SourceRef(kind, UUID.randomUUID()), EN, NOW);
    }

    private static Article titled() {
        return article(SourceKind.MISSION).attachImage(FIRST, NOW).attachImage(SECOND, NOW)
                .withTitleImage(FIRST, NOW).withVariant(EN, NOW).withVariant(DE, NOW);
    }

    @Test
    void theAlternativeTextIsTrimmedLimitedAndOptional() {
        assertThat(EN.titleImageAlt()).isEqualTo("SYN alt");
        assertThat(new ArticleVariant("en", "a", "b", "c", null).titleImageAlt()).isEmpty();
        assertThat(new ArticleVariant("en", "a", "b", "c")).isEqualTo(
                new ArticleVariant("en", "a", "b", "c", "x").withoutTitleImageAlt());
        String tooLong = "x".repeat(ArticleVariant.MAX_ALT + 1);
        assertThatThrownBy(() -> new ArticleVariant("en", "a", "b", "c", tooLong))
                .isInstanceOf(ArticleRuleException.class).extracting("code").isEqualTo(ArticleRuleException.TOO_LONG);
    }

    @Test
    void theAlternativeTextsGoWithTheirTitleImage() {
        Article titled = titled();

        assertThat(titled.withTitleImage(FIRST, NOW).sortedVariants()).containsExactly(DE, EN);
        assertThat(titled.detachImage(SECOND, NOW).sortedVariants()).containsExactly(DE, EN);
        assertThat(titled.withTitleImage(SECOND, NOW).sortedVariants()).extracting(ArticleVariant::titleImageAlt)
                .containsExactly("", "");
        assertThat(titled.detachImage(FIRST, NOW).sortedVariants()).extracting(ArticleVariant::titleImageAlt)
                .containsExactly("", "");
    }

    @Test
    void readersGetOnlyCompleteVariants() {
        ArticleVariant inWork = new ArticleVariant("fr", "SYN", "", "");
        Article article = titled().withVariant(inWork, NOW);

        assertThat(article.completeVariants()).containsExactly(DE, EN);
        assertThat(article.readerVariant("de")).contains(new Article.ResolvedVariant(DE, false));
        assertThat(article.readerVariant("fr")).contains(new Article.ResolvedVariant(EN, true));
        assertThat(article.variantFor("fr")).contains(new Article.ResolvedVariant(inWork, false));
        assertThat(article.toBuilder().variants(Map.of("fr", inWork)).build().readerVariant("fr")).isEmpty();
    }

    @Test
    void aReleasedArticleKeepsACompleteVariant() {
        ArticleVariant empty = new ArticleVariant("en", "SYN", "", "SYN");
        Article released = article(SourceKind.MISSION).release(NOW);

        assertThatThrownBy(() -> released.withVariant(empty, NOW)).isInstanceOf(ArticleRuleException.class)
                .extracting("code").isEqualTo(ArticleRuleException.INCOMPLETE);
        assertThat(released.withVariant(DE, NOW).withVariant(empty, NOW).state()).isEqualTo(ArticleState.RELEASED);
        assertThat(article(SourceKind.MISSION).withVariant(empty, NOW).state()).isEqualTo(ArticleState.IN_EDIT);
    }

    @Test
    void onlyAnUneditedDraftOfNoDecisionPointHasAnEnd() {
        Duration expiry = Duration.ofDays(30);

        assertThat(article(SourceKind.MISSION).expires(expiry)).contains(NOW.plus(expiry));
        assertThat(article(SourceKind.DECISION_POINT).expires(expiry)).isEmpty();
        assertThat(titled().expires(expiry)).isEmpty();
        assertThat(article(SourceKind.MISSION).toBuilder().modified(null).build().expires(expiry)).isEmpty();
    }
}
