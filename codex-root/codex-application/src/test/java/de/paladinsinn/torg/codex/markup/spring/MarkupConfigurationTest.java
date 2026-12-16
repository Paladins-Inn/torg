/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.markup.spring;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.BlockContentResolver;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link MarkupConfiguration} wires the framework-free
 * {@code de.paladinsinn.torg.codex.domain.markup} pipeline into a Spring context,
 * exposing the six processors and the aggregating {@link TorgMarkupService} as
 * injectable beans (ADR-016 framework-binding adapter pattern; ADR-030 added the sixth,
 * {@link EntityBlockProcessor}). A minimal stub {@link CatalogBrowseQuery} bean stands in for the
 * real catalog so this slice context does not need the full application wiring.
 */
@SpringJUnitConfig({MarkupConfiguration.class, MarkupConfigurationTest.StubCatalogBrowseQueryConfig.class})
class MarkupConfigurationTest {

    @Autowired
    private ConditionalBlockProcessor conditionalBlockProcessor;

    @Autowired
    private EntityReferenceProcessor entityReferenceProcessor;

    @Autowired
    private RawHtmlProcessor rawHtmlProcessor;

    @Autowired
    private EntityBlockProcessor entityBlockProcessor;

    @Autowired
    private BlockContentResolver blockContentResolver;

    @Autowired
    private GameTokenProcessor gameTokenProcessor;

    @Autowired
    private MarkdownProcessor markdownProcessor;

    @Autowired
    private TorgMarkupService torgMarkupService;

    @Test
    void allMarkupProcessorBeansAreInjectable() {
        assertThat(conditionalBlockProcessor).isNotNull();
        assertThat(entityReferenceProcessor).isNotNull();
        assertThat(rawHtmlProcessor).isNotNull();
        assertThat(entityBlockProcessor).isNotNull();
        assertThat(blockContentResolver).isNotNull();
        assertThat(gameTokenProcessor).isNotNull();
        assertThat(markdownProcessor).isNotNull();
    }

    @Test
    void torgMarkupServiceBeanIsInjectableAndRenders() {
        assertThat(torgMarkupService).isNotNull();
        assertThat(torgMarkupService.render("**bold**", java.util.Set.of()))
                .contains("<strong>bold</strong>");
    }

    @Configuration
    static class StubCatalogBrowseQueryConfig {

        @Bean
        CatalogBrowseQuery catalogBrowseQuery() {
            return new CatalogBrowseQuery() {
                @Override
                public CatalogBrowseResult browse(final CatalogArea area, final CatalogFilterCriteria criteria) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public java.util.Optional<CatalogBrowseResult> browseMembers(
                        final CatalogArea listArea, final String listKey, final CatalogFilterCriteria criteria) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public CatalogDetailResult findDetail(final CatalogArea area, final String slugOrId) {
                    return new CatalogDetailResult.Absent(area);
                }
            };
        }
    }
}
