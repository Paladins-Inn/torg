/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.application.article.ArticleQueryService;
import de.paladinsinn.torg.core.application.article.ArticleRepositoryPort;
import de.paladinsinn.torg.core.application.article.ArticleViewObserver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Auto-configuration of the shared file-based articles (ADR-045, ADR-054): the read-only store over the class path and
 * the optional directory {@value ClassPathArticleRepository#LOCATION_PROPERTY}, the read use case, and the renderer.
 * The renderer asks every {@link ArticleImageResolver} bean of the application for the image references of an
 * article, in bean order. An application replaces a part by declaring its own bean, for example an {@link ArticleViewObserver} that counts the
 * views.
 */
@AutoConfiguration
public class TorgArticlesAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(ArticleRepositoryPort.class)
    ArticleRepositoryPort articleRepository(
            @Value("${" + ClassPathArticleRepository.LOCATION_PROPERTY + ":}") final String location) {
        return new ClassPathArticleRepository(location);
    }

    @Bean
    @ConditionalOnMissingBean(ArticleViewObserver.class)
    ArticleViewObserver articleViewObserver() {
        return ArticleViewObserver.NO_OP;
    }

    @Bean
    @ConditionalOnMissingBean(ArticleQuery.class)
    ArticleQuery articleQuery(final ArticleRepositoryPort repository, final ArticleViewObserver viewObserver) {
        return new ArticleQueryService(repository, viewObserver);
    }

    @Bean
    @ConditionalOnMissingBean(ArticleRenderer.class)
    ArticleRenderer articleRenderer(final ObjectProvider<ArticleImageResolver> resolvers) {
        return new ArticleRenderer(resolvers.orderedStream().toList());
    }
}
