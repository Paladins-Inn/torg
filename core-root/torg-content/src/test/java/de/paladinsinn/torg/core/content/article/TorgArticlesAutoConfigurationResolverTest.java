/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The auto-configured renderer asks the {@link ArticleImageResolver} beans of the application (ADR-054).
 */
class TorgArticlesAutoConfigurationResolverTest {
    private static final UUID IMAGE = UUID.fromString("5e000000-0000-4000-8000-0000000000b1");

    @Test
    void theRendererUsesTheResolverBeansOfTheApplication() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgArticlesAutoConfiguration.class))
                .withBean(ArticleImageResolver.class, () -> new ArticleImageResolver() {
                    @Override
                    public boolean supports(final String scheme) {
                        return "test".equals(scheme);
                    }

                    @Override
                    public Optional<ArticleImage> resolve(final ArticleImageReference reference,
                                                          final ArticleRenderContext context) {
                        return Optional.of(new ArticleImage(IMAGE, null));
                    }
                })
                .run(context -> assertThat(context.getBean(ArticleRenderer.class).render("![x](test:y)"))
                        .contains("/images/" + IMAGE));
    }
}
