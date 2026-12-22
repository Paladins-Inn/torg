/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The view counter of the article pages (ADR-054): one counter for each slug, and no caller identity in the tags.
 */
class ArticleViewObservabilityAdapterTest {
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ArticleViewObservabilityAdapter adapter = new ArticleViewObservabilityAdapter(registry);

    @Test
    void countsTheViewsOfEachArticleUnderItsSlug() {
        adapter.articleViewed("imprint");
        adapter.articleViewed("imprint");
        adapter.articleViewed("changelog");

        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", "imprint").counter().count())
                .isEqualTo(2.0);
        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", "changelog").counter()
                .count()).isEqualTo(1.0);
        assertThat(registry.get(ArticleViewObservabilityAdapter.VIEW_COUNTER).counters()).hasSize(2);
    }
}
