/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.TorgArticlesAutoConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/**
 * Wires {@code /sitemap.xml} and {@code /robots.txt} (ADR-069) when {@code torg.sitemap.enabled} is {@code true}.
 * The sitemap lists the pages of every {@link SitemapEntrySource} bean, the file-based articles included. The
 * application declares its {@link RobotsRules}, permits {@value SitemapController#SITEMAP_PATH} and
 * {@value SitemapController#ROBOTS_PATH} to anonymous visitors, and leaves both out of the language switch
 * ({@code torg.i18n.excluded-paths}).
 */
@AutoConfiguration(after = TorgArticlesAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = TorgSitemapProperties.PREFIX, name = "enabled", havingValue = "true")
@EnableConfigurationProperties(TorgSitemapProperties.class)
public class TorgSitemapAutoConfiguration {

    @Bean
    @ConditionalOnBean(ArticleQuery.class)
    @ConditionalOnMissingBean
    ArticleSitemapSource torgArticleSitemapSource(final ArticleQuery articles) {
        return new ArticleSitemapSource(articles);
    }

    @Bean
    @ConditionalOnMissingBean
    RobotsRules torgRobotsRules() {
        return RobotsRules.allowAll();
    }

    @Bean
    @ConditionalOnMissingBean
    SitemapCatalog torgSitemapCatalog(final ObjectProvider<SitemapEntrySource> sources,
                                      final TorgSitemapProperties properties, final ObjectProvider<Clock> clock) {
        return new SitemapCatalog(sources.orderedStream().toList(), properties.getCacheTtl(),
                properties.getMaxEntries(), clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean
    SitemapController torgSitemapController(final SitemapCatalog catalog, final RobotsRules rules,
                                            final TorgSitemapProperties properties) {
        return new SitemapController(catalog, rules, properties.getPublicBaseUrl());
    }
}
