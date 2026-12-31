/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.sitemap;

import de.paladinsinn.torg.codex.application.port.in.SitemapCatalogQuery;
import de.paladinsinn.torg.core.content.sitemap.RobotsRules;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntry;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntrySource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * The parts of the Torg Codex in the shared sitemap (ADR-069): the reader pages that an anonymous reader may open,
 * and the rules of {@code /robots.txt}. Crawlers may index the public catalog, slowly, and skip everything that is no
 * reader page.
 */
@Configuration
public class CodexSitemapConfiguration {
    /** The seconds that a crawler waits between two requests (ReaderLoadProtectionTest). */
    static final Duration CRAWL_DELAY = Duration.ofSeconds(10);

    /** The paths that crawlers skip: no reader page, or a page of a signed-in user. */
    static final List<String> DISALLOWED = List.of("/api/", "/admin/", "/gated/", "/library", "/login", "/logout",
            "/notifications/", "/actuator/", "/user-profile", "/discord/");

    /**
     * @param query the reader pages of an anonymous reader.
     * @return the source of the catalog pages; the articles come from {@code torg-content}.
     */
    @Bean
    SitemapEntrySource codexCatalogSitemapSource(final SitemapCatalogQuery query) {
        return () -> query.publicPaths().stream().map(SitemapEntry::of).toList();
    }

    /**
     * @return the rules of {@code /robots.txt}.
     */
    @Bean
    RobotsRules codexRobotsRules() {
        return new RobotsRules(List.of("Torg Codex – crawlers may index the public catalog, slowly.",
                "Crawl-delay is honoured by e.g. Bing and Yandex; Googlebot ignores it."), CRAWL_DELAY, DISALLOWED);
    }
}
