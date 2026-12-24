/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The value types of the image references of an article (ADR-054).
 */
class ArticleImageReferenceTest {
    @Test
    void splitsTheUrlAtTheFirstColonAndLowersTheScheme() {
        assertThat(ArticleImageReference.parse("Faction:delphi-council:logo"))
                .contains(new ArticleImageReference("faction", "delphi-council:logo"));
        assertThat(ArticleImageReference.parse("image:")).contains(new ArticleImageReference("image", ""));
    }

    @Test
    void aUrlWithoutSchemeIsNoReference() {
        assertThat(ArticleImageReference.parse(null)).isEmpty();
        assertThat(ArticleImageReference.parse("/images/x")).isEmpty();
        assertThat(ArticleImageReference.parse(":x")).isEmpty();
        assertThat(ArticleImageReference.parse("1x:y")).isEmpty();
        assertThat(ArticleImageReference.parse("plain")).isEmpty();
    }

    @Test
    void theContextReadsItsAttributesAndDefaultsMissingValues() {
        ArticleRenderContext context = new ArticleRenderContext(null, null);

        assertThat(context.contextPath()).isEmpty();
        assertThat(context.attribute("faction")).isEmpty();
        assertThat(new ArticleRenderContext("/x", Map.of("faction", "f")).attribute("faction")).contains("f");
        assertThat(ArticleRenderContext.EMPTY.attributes()).isEmpty();
    }

    @Test
    void anImageNeedsAnId() {
        assertThatNullPointerException().isThrownBy(() -> new ArticleImage(null, "alt"));
        assertThat(new ArticleImage(UUID.randomUUID(), null).alt()).isNull();
    }
}
