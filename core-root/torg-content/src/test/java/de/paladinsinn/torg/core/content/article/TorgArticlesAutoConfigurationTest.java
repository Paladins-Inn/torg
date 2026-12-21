/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.application.article.ArticleRepositoryPort;
import de.paladinsinn.torg.core.application.article.ArticleViewObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The auto-configuration of the shared articles (ADR-054) wires the store, the read use case, and the renderer, reads the
 * optional directory from {@code torg.articles.location}, and yields to beans of the application.
 */
class TorgArticlesAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgArticlesAutoConfiguration.class));

    @Test
    void wiresTheArticlesOfTheClassPath() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(ArticleRenderer.class).hasSingleBean(ArticleRepositoryPort.class);
            assertThat(context.getBean(ArticleQuery.class).findBySlug("changelog")).isPresent();
            assertThat(context.getBean(ArticleQuery.class).viewBySlug("changelog")).isPresent();
        });
    }

    @Test
    void readsTheConfiguredDirectory(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("synthetic.md"),
                "---\nid: 5e000000-00a7-4000-8000-000000000002\ntitle: \"Synthetic\"\n---\nSYN-text\n");

        runner.withPropertyValues("torg.articles.location=" + directory.toUri())
                .run(context -> assertThat(context.getBean(ArticleQuery.class).findBySlug("synthetic")).isPresent());
    }

    @Test
    void applicationBeansReplaceTheDefaults() {
        List<String> views = new ArrayList<>();
        runner.withBean(ArticleViewObserver.class, () -> views::add).run(context -> {
            context.getBean(ArticleQuery.class).viewBySlug("changelog");

            assertThat(views).containsExactly("changelog");
        });
    }
}
