/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.application.port.in.ReleasedArticleQuery;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.service.ReleasedArticleService;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.core.content.sitemap.RobotsRules;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntry;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntrySource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * The parts of Core Earth News in the shared sitemap of {@code torg-content} (ADR-065, ADR-069): the main page, the
 * category page of every kind, and every released article once, at the address without a faction. The articles come
 * from {@code torg-content}. The editor, admin, and profile pages never appear.
 */
@Configuration(proxyBeanMethods = false)
public class CenSitemapConfiguration {
    /** The paths that crawlers skip: the pages of the editors, the administrators, and the profiles, and the sign-in. */
    static final List<String> DISALLOWED = List.of("/editor/", "/admin/", "/user-profile", "/oauth2/", "/login",
            "/logout", "/actuator/", "/access-denied");

    /**
     * @param articles the articles.
     * @param factions the faction catalogue.
     * @return the released articles ({@code ReleasedArticleQuery}).
     */
    @Bean
    public ReleasedArticleService cenReleasedArticles(final ArticlePersistencePort articles,
                                                      final FactionCatalogue factions) {
        return new ReleasedArticleService(articles, factions);
    }

    /**
     * @param released the released articles.
     * @return the source of the pages of the readers.
     */
    @Bean
    public SitemapEntrySource cenSitemapSource(final ReleasedArticleQuery released) {
        return () -> {
            List<SitemapEntry> entries = new ArrayList<>();
            entries.add(SitemapEntry.of("/"));
            for (SourceKind kind : SourceKind.values()) {
                entries.add(SitemapEntry.of(CenFrame.CATEGORY_PATH + kind.area()));
            }
            released.released().forEach(article ->
                    entries.add(SitemapEntry.of("/news/" + article.id(), article.lastModified())));
            return entries;
        };
    }

    /**
     * @return the rules of {@code /robots.txt}.
     */
    @Bean
    public RobotsRules cenRobotsRules() {
        return new RobotsRules(List.of("Core Earth News - crawlers may index the public news."), null, DISALLOWED);
    }
}
