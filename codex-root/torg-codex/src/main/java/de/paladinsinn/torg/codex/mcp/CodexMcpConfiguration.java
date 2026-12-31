/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.admin.EditorialApiMapper;
import de.paladinsinn.torg.codex.api.admin.EditorialAuthors;
import de.paladinsinn.torg.codex.api.mapper.ArticleMapper;
import de.paladinsinn.torg.codex.api.mapper.EntryTeaserMapper;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogRepeatCommand;
import de.paladinsinn.torg.codex.application.port.in.CodexOverviewQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.systeminformation.CodexSystemInformationCallers;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCommand;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationQuery;
import de.paladinsinn.torg.core.content.systeminformation.TorgSystemInformationProperties;
import de.paladinsinn.torg.core.content.systeminformation.api.SystemInformationDtoMapperImpl;
import de.paladinsinn.torg.core.security.api.UserProfileApiMapperImpl;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.time.Clock;

/**
 * The MCP tools of the Torg Codex (ADR-070), with the MCP server of torg-mcp ({@code torg.mcp.enabled}). The tools of
 * the user profiles need the profiles of torg-security ({@code torg.security.enabled}), the tools of the system
 * information the system information of torg-content ({@code torg.system-information.enabled}).
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "torg.mcp", name = "enabled", havingValue = "true")
@Import({CodexMcpCatalog.Ports.class, CodexMcpCatalog.Mappers.class})
public class CodexMcpConfiguration {
    /**
     * @param ports   the driving ports of the areas.
     * @param mappers the mappers of the REST controllers.
     * @param decks   the decks.
     * @param teasers the mapper of the purchase teasers.
     * @param results the mapper of the results.
     * @return the catalog areas.
     */
    @Bean
    CodexMcpCatalog codexMcpCatalog(final CodexMcpCatalog.Ports ports, final CodexMcpCatalog.Mappers mappers,
                                    final DeckCatalogQuery decks, final EntryTeaserMapper teasers,
                                    final CodexMcpMapper results) {
        return new CodexMcpCatalog(ports, mappers, decks, teasers, results);
    }

    /**
     * @return the failures of the driving ports as MCP failures.
     */
    @Bean
    CodexMcpExceptions codexMcpExceptions() {
        return new CodexMcpExceptions();
    }

    /**
     * @param catalog       the catalog areas.
     * @param browse        the filtered lists of the reader pages.
     * @param overview      the overview of the catalog.
     * @param references    the publications by codex id and product id.
     * @param downloads     the downloads of the decks.
     * @param articles      the file-based articles.
     * @param articleMapper the mapper of the articles.
     * @param products      the owned products of the caller.
     * @param censors       the censor of the caller.
     * @param mapper        the mapper of the results.
     * @return the reading tools of the catalog.
     */
    @Bean
    @SuppressWarnings("java:S107") // the ports and mappers of the reader tools
    CodexReaderTools codexReaderTools(final CodexMcpCatalog catalog, final CatalogBrowseQuery browse,
                                      final CodexOverviewQuery overview, final CatalogReferenceQuery references,
                                      final DeckDownloadQuery downloads, final ArticleQuery articles,
                                      final ArticleMapper articleMapper, final CallerProductsPort products,
                                      final CurrentUserCensorFactory censors, final CodexMcpMapper mapper) {
        return new CodexReaderTools(catalog, browse, overview, references, downloads, articles, articleMapper,
                products, censors, mapper);
    }

    /**
     * @param catalog the editorial catalog.
     * @param history the change log of the records.
     * @param mapper  the mapper of the editorial admin API.
     * @param authors the authors of the changes.
     * @return the editorial tools.
     */
    @Bean
    CodexEditorialTools codexEditorialTools(final EditorialCatalog catalog, final EditorialHistoryQuery history,
                                            final EditorialApiMapper mapper, final EditorialAuthors authors) {
        return new CodexEditorialTools(catalog, history, mapper, authors);
    }

    /**
     * @param repeat sends the catalog events again.
     * @return the tool that sends the catalog events again.
     */
    @Bean
    CodexCatalogEventTools codexCatalogEventTools(final CatalogRepeatCommand repeat) {
        return new CodexCatalogEventTools(repeat);
    }

    /** The tools of the user profiles, with the profiles of torg-security. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.security", name = "enabled", havingValue = "true")
    static class Profiles {
        @Bean
        @SuppressWarnings("java:S107") // the ports of the profile REST API
        CodexProfileTools codexProfileTools(final UserProfileQuery query, final UserProfileCommand command,
                                            final AccountLifecycle lifecycle, final ProfileHistoryChangeQuery changes,
                                            final ProfileAccess access, final SecurityCallerFactory callers) {
            return new CodexProfileTools(query, command, lifecycle, changes, access, callers,
                    new UserProfileApiMapperImpl());
        }
    }

    /** The tools of the system information, with the system information of torg-content. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "torg.system-information", name = "enabled", havingValue = "true")
    static class SystemInformation {
        @Bean
        CodexSystemInformationTools codexSystemInformationTools(final SystemInformationQuery query,
                                                                final SystemInformationCommand command,
                                                                final CodexSystemInformationCallers callers,
                                                                final TorgSystemInformationProperties properties,
                                                                final ObjectProvider<Clock> clocks) {
            return new CodexSystemInformationTools(query, command, callers, new SystemInformationDtoMapperImpl(),
                    properties.getDefaultLanguage(), clocks.getIfAvailable(Clock::systemUTC));
        }
    }
}
