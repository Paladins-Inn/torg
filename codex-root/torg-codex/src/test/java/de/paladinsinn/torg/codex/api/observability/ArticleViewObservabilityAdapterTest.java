/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Views of the file-based articles (ADR-045) as the counter {@code torg.codex.article.views}, tagged with the slug of
 * the article.
 */
class ArticleViewObservabilityAdapterTest {
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ArticleViewObservabilityAdapter adapter = new ArticleViewObservabilityAdapter(registry);

    @Test
    void countsTheViewsOfEachArticleUnderItsSlug() {
        adapter.articleViewed("credits");
        adapter.articleViewed("credits");
        adapter.articleViewed("changelog");

        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", "credits").counter().count())
                .isEqualTo(2.0);
        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", "changelog").counter()
                .count()).isEqualTo(1.0);
        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).counters()).hasSize(2);
    }
}
