/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The AI label of a teaser tile (ADR-071). All data is synthetic. */
class ArticleTeaserTest {
    private static final Instant NOW = Instant.parse("2027-01-01T12:00:00Z");
    private static final Article ARTICLE = Article.draft(new UUID(0, 1), "delphi-council",
            new SourceRef(SourceKind.MISSION, new UUID(0, 2)),
            new ArticleVariant("en", "SYN", "SYN", "SYN", "", true), NOW);

    private static boolean label(final Article article) {
        return ArticleTeaser.of(article, article.variantFor("en").orElseThrow(), null).aiLabel();
    }

    @Test
    void aTeaserShowsTheLabelOfAiOutputUnlessAnEditorHidIt() {
        assertThat(label(ARTICLE)).isTrue();
        assertThat(label(ARTICLE.withAiLabelHidden(true))).isFalse();
    }

    @Test
    void aTeaserCanBeBuiltWithoutTheLabel() {
        ArticleTeaser teaser = new ArticleTeaser(ARTICLE.id(), ARTICLE.faction(), SourceKind.MISSION, "en", false,
                "SYN", "SYN", null, "", null, null, null);

        assertThat(teaser.aiLabel()).isFalse();
    }
}
