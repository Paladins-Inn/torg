/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import de.paladinsinn.torg.core.content.article.TorgArticlesAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The sitemap is opt-in, lists the articles and the sources of the application, and yields to its beans (ADR-069). */
class TorgSitemapAutoConfigurationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgArticlesAutoConfiguration.class,
                    TorgSitemapAutoConfiguration.class));

    @Test
    void theSitemapIsOffByDefault() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SitemapController.class)
                .doesNotHaveBean(SitemapCatalog.class));
    }

    @Test
    void theSitemapNeedsAWebApplication() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgSitemapAutoConfiguration.class))
                .withPropertyValues("torg.sitemap.enabled=true")
                .run(context -> assertThat(context).doesNotHaveBean(SitemapController.class));
    }

    @Test
    void theSwitchWiresTheArticlesTheSourcesAndTheDefaultRules() {
        runner.withPropertyValues("torg.sitemap.enabled=true")
                .withBean("homeSource", SitemapEntrySource.class, () -> () -> List.of(SitemapEntry.of("/")))
                .run(context -> {
                    assertThat(context).hasSingleBean(SitemapController.class)
                            .hasSingleBean(ArticleSitemapSource.class);
                    assertThat(context.getBean(RobotsRules.class)).isEqualTo(RobotsRules.allowAll());
                    assertThat(context.getBean(SitemapCatalog.class).entries()).extracting(SitemapEntry::path)
                            .contains("/", "/articles/data-protection?lang=de", "/articles/changelog");
                });
    }

    @Test
    void theRulesAndTheLimitsOfTheApplicationApply() {
        RobotsRules rules = new RobotsRules(List.of(), Duration.ofSeconds(5), List.of("/api/"));
        runner.withPropertyValues("torg.sitemap.enabled=true", "torg.sitemap.max-entries=1",
                        "torg.sitemap.cache-ttl=5m", "torg.sitemap.public-base-url=https://x.example.org")
                .withBean(RobotsRules.class, () -> rules)
                .run(context -> {
                    assertThat(context.getBean(RobotsRules.class)).isSameAs(rules);
                    assertThat(context.getBean(SitemapCatalog.class).entries()).hasSize(1);
                    TorgSitemapProperties properties = context.getBean(TorgSitemapProperties.class);
                    assertThat(properties.getCacheTtl()).isEqualTo(Duration.ofMinutes(5));
                    assertThat(properties.getPublicBaseUrl()).isEqualTo("https://x.example.org");
                });
    }

    @Test
    void withoutArticlesTheSitemapHasOnlyTheSourcesOfTheApplication() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgSitemapAutoConfiguration.class))
                .withPropertyValues("torg.sitemap.enabled=true")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(ArticleSitemapSource.class);
                    assertThat(context.getBean(SitemapCatalog.class).entries()).isEmpty();
                });
    }
}
