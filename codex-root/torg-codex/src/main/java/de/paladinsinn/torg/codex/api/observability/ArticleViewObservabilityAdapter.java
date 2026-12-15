/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.application.port.out.ArticleViewObserver;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Driven Micrometer adapter counting the reader views of the file-based articles (ADR-045) as
 * {@value #VIEW_COUNTER}, tagged with the article's {@code slug}. The use case reports only existing articles, so the
 * tag values are bounded by the article files. Never records caller identity.
 */
@Component
public class ArticleViewObservabilityAdapter implements ArticleViewObserver {
    /** Counter of the reader views of one article. */
    public static final String VIEW_COUNTER = "torg.codex.article.views";

    private final MeterRegistry registry;

    /**
     * @param registry registry of the application's meters
     */
    public ArticleViewObservabilityAdapter(final MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void articleViewed(final String slug) {
        Counter.builder(VIEW_COUNTER)
                .description("Reader views of a file-based article")
                .tag("slug", slug)
                .register(registry)
                .increment();
    }
}
