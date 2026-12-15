/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.in.ArticleQuery;
import de.paladinsinn.torg.codex.application.port.out.ArticleRepositoryPort;
import de.paladinsinn.torg.codex.application.port.out.ArticleViewObserver;
import de.paladinsinn.torg.codex.application.service.ArticleQueryService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the read use cases of the file-based articles (ADR-045) over the read-only article store; reader views are
 * reported to the {@link ArticleViewObserver}.
 */
@Configuration
public class ArticleConfiguration {

    @Bean
    ArticleQuery articleQuery(final ArticleRepositoryPort repository, final ArticleViewObserver viewObserver) {
        return new ArticleQueryService(repository, viewObserver);
    }
}
