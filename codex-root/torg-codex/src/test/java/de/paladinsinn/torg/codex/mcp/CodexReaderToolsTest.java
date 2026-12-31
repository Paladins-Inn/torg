/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.dto.ArticleDetailDto;
import de.paladinsinn.torg.codex.api.dto.ArticleSummaryDto;
import de.paladinsinn.torg.codex.api.mapper.ArticleMapper;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries;
import de.paladinsinn.torg.codex.api.security.CodexMcpReaderOwnership;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.CodexHomeOverview;
import de.paladinsinn.torg.codex.application.port.in.CodexOverviewQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The reading MCP tools of the catalog with mocked driving ports: each calls its port and the mappers of the REST API,
 * entries pass the censor of the caller, and every result names the state of the library.
 */
class CodexReaderToolsTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000c0d1");
    private final CodexMcpCatalog catalog = mock(CodexMcpCatalog.class);
    private final CatalogBrowseQuery browse = mock(CatalogBrowseQuery.class);
    private final CodexOverviewQuery overview = mock(CodexOverviewQuery.class);
    private final CatalogReferenceQuery references = mock(CatalogReferenceQuery.class);
    private final DeckDownloadQuery downloads = mock(DeckDownloadQuery.class);
    private final ArticleQuery articles = mock(ArticleQuery.class);
    private final ArticleMapper articleMapper = mock(ArticleMapper.class);
    private final CallerProductsPort products = mock(CallerProductsPort.class);
    private final CurrentUserCensorFactory censors = mock(CurrentUserCensorFactory.class);
    private final Censor censor = mock(Censor.class);
    private final CodexReaderTools tools = new CodexReaderTools(catalog, browse, overview, references, downloads,
            articles, articleMapper, products, censors, Mappers.getMapper(CodexMcpMapper.class));

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void loading() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CodexMcpReaderOwnership.ATTRIBUTE, CodexMcpLibraries.State.LOADING);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    void theOverviewNamesCategoriesPublicationsAndOwnership() {
        when(overview.loadOverview()).thenReturn(new CodexHomeOverview(
                List.of(new CodexHomeOverview.CategorySummary(CatalogArea.SPELL, 3)), List.of(), List.of(), 12.5));
        loading();

        CodexMcpResults.Overview result = tools.catalogOverview();

        assertThat(result.ownership()).isEqualTo("loading");
        assertThat(result.categories()).containsExactly(new CodexMcpResults.Category("SPELL", 3));
        assertThat(result.unlockedPercentage()).isEqualTo(12.5);
    }

    @Test
    void browsingFiltersByTextCosmAndTag() {
        CatalogEntry entry = mock(CatalogEntry.class);
        when(entry.id()).thenReturn(ID);
        when(entry.name()).thenReturn("Fireball");
        when(browse.browse(eq(CatalogArea.SPELL), any())).thenReturn(result(entry));

        CodexMcpResults.Browse result = tools.catalogBrowse("spells", " fire ", "aysle", "attack");

        ArgumentCaptor<CatalogFilterCriteria> criteria = ArgumentCaptor.forClass(CatalogFilterCriteria.class);
        verify(browse).browse(eq(CatalogArea.SPELL), criteria.capture());
        assertThat(criteria.getValue().query()).isEqualTo("fire");
        assertThat(criteria.getValue().cosms()).containsExactly("aysle");
        assertThat(criteria.getValue().tags()).containsExactly("attack");
        assertThat(result.ownership()).isEqualTo("free");
        assertThat(result.entries()).containsExactly(new CodexMcpResults.BrowseEntry(ID, "Fireball", "fireball"));

        tools.catalogBrowse("spells", null, " ", null);
        verify(browse, org.mockito.Mockito.times(2)).browse(eq(CatalogArea.SPELL), criteria.capture());
        assertThat(criteria.getValue().cosms()).isEmpty();
        assertThat(criteria.getValue().tags()).isEmpty();
    }

    @Test
    void membersOfAListOrNotFound() {
        when(browse.browseMembers(eq(CatalogArea.SPELL_LIST), eq("fire"), any()))
                .thenReturn(Optional.of(result()));
        when(browse.browseMembers(eq(CatalogArea.SPELL_LIST), eq("none"), any())).thenReturn(Optional.empty());

        assertThat(tools.catalogMembers("spell_list", "fire", null).area()).isEqualTo("SPELL_LIST");
        assertThat(code(() -> tools.catalogMembers("spell_list", "none", "x"))).isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void listsAndEntriesUseTheCatalogAndTheCensorOfTheCaller() {
        when(catalog.list(CatalogArea.FACTION, "aysle")).thenAnswer(call -> List.of("summary"));
        when(catalog.list(CatalogArea.FACTION, null)).thenAnswer(call -> List.of());
        when(censors.create()).thenReturn(censor);
        when(catalog.entry(eq(CatalogArea.SPELL), eq("fireball"), any())).thenAnswer(call -> {
            Supplier<Censor> supplier = call.getArgument(2);
            return Optional.of(new CodexMcpCatalog.Entry("granted", supplier.get() == censor ? "censored" : "x"));
        });
        when(catalog.entry(eq(CatalogArea.SPELL), eq("none"), any())).thenReturn(Optional.empty());

        assertThat(new java.util.ArrayList<Object>(tools.catalogList("factions", "aysle").entries()))
                .containsExactly("summary");
        assertThat(tools.catalogList("factions", " ").entries()).isEmpty();
        CodexMcpResults.CatalogEntry entry = tools.catalogEntry("spell", "fireball");
        assertThat(entry).isEqualTo(new CodexMcpResults.CatalogEntry("SPELL", "granted", "free", "censored"));
        assertThat(code(() -> tools.catalogEntry("spell", "none"))).isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void publicationsAreFoundByProductOrCodexId() {
        UUID other = UUID.randomUUID();
        when(references.findPublicationsByProductId(216248)).thenReturn(List.of(
                new CatalogPublicationReference(ID, "Core", "core-rulebook")));
        when(references.findPublicationByCodexId("core-rulebook")).thenReturn(Optional.of(
                new CatalogReference(other, "Core")));
        when(references.findPublicationByCodexId("none")).thenReturn(Optional.empty());

        assertThat(tools.publicationLookup(null, 216248))
                .containsExactly(new CodexMcpResults.PublicationRef(ID, "core-rulebook", "Core"));
        assertThat(tools.publicationLookup("core-rulebook", null))
                .containsExactly(new CodexMcpResults.PublicationRef(other, "core-rulebook", "Core"));
        assertThat(tools.publicationLookup("none", null)).isEmpty();
        assertThatThrownBy(() -> tools.publicationLookup(" ", null)).isInstanceOfSatisfying(McpToolException.class,
                failure -> assertThat(failure.getViolations()).containsExactly("codexId", "productId"));
    }

    @Test
    void aDeckDownloadIsALinkOrRefused() {
        when(downloads.prepare("destiny", DeckArchiveFormat.FOUNDRY_SDF)).thenReturn(new DeckDownloadResult.Ready(
                new DeckArchivePlan("destiny", DeckArchiveFormat.FOUNDRY_SDF, "destiny.zip", List.of(), "m", "")));
        when(downloads.prepare("locked", DeckArchiveFormat.CARDS_JPG)).thenReturn(
                new DeckDownloadResult.Denied(new TreeSet<>(Set.of("paid"))));
        when(downloads.prepare("none", DeckArchiveFormat.CARDS_WEBP)).thenReturn(new DeckDownloadResult.Absent());

        assertThat(tools.deckDownloadLink("destiny", "foundry-sdf"))
                .isEqualTo(new CodexMcpResults.DeckDownload("/decks/destiny/foundry-sdf.zip", "destiny.zip",
                        "foundry_sdf"));
        assertThat(code(() -> tools.deckDownloadLink("locked", "CARDS_JPG"))).isEqualTo(McpErrorCode.DENIED);
        assertThat(code(() -> tools.deckDownloadLink("none", "cards_webp"))).isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(code(() -> tools.deckDownloadLink("none", "pdf"))).isEqualTo(McpErrorCode.INVALID);
        assertThat(code(() -> tools.deckDownloadLink("none", null))).isEqualTo(McpErrorCode.INVALID);
    }

    @Test
    void articlesAreListedAndCensoredPerLanguage() {
        Article english = new Article(ID, "changelog", "Changelog", "text", Locale.ENGLISH);
        ArticleSummaryDto summary = mock(ArticleSummaryDto.class);
        ArticleDetailDto detail = mock(ArticleDetailDto.class);
        when(articles.findAll()).thenReturn(List.of(english));
        when(articles.findAll(Locale.GERMAN)).thenReturn(List.of());
        when(articleMapper.toSummary(english)).thenReturn(summary);
        when(articles.findBySlug("changelog")).thenReturn(Optional.of(english));
        when(articles.findBySlug("changelog", Locale.GERMAN)).thenReturn(Optional.empty());
        when(censors.create()).thenReturn(censor);
        when(articleMapper.toDetail(english, censor)).thenReturn(detail);

        assertThat(tools.articleList(null)).containsExactly(summary);
        assertThat(tools.articleList("de")).isEmpty();
        assertThat(tools.articleGet("changelog", " ")).isSameAs(detail);
        assertThat(code(() -> tools.articleGet("changelog", "de"))).isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void myPublicationsAreTheOwnedCodexIds() {
        when(products.current()).thenReturn(OwnedProducts.of(Set.of("paid")));

        CodexMcpResults.MyPublications result = tools.myPublications();

        assertThat(result.codexIds()).containsExactly(OwnedProducts.FREE_TIER, "paid");
        assertThat(result.ownership()).isEqualTo("free");
    }

    private static CatalogBrowseResult result(final CatalogEntry... entries) {
        return new CatalogBrowseResult(CatalogArea.SPELL, null, java.util.Arrays.stream(entries)
                .map(entry -> new CatalogBrowseResult.ResolvedEntry(entry, "fireball")).toList(), entries.length,
                List.of(), Map.of(), CatalogFilterCriteria.empty());
    }

    private static McpErrorCode code(final Runnable call) {
        try {
            call.run();
        } catch (McpToolException failure) {
            return failure.getCode();
        }
        throw new AssertionError("no failure");
    }
}
