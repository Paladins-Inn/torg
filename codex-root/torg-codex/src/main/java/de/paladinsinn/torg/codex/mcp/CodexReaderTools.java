/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.dto.ArticleDetailDto;
import de.paladinsinn.torg.codex.api.dto.ArticleSummaryDto;
import de.paladinsinn.torg.codex.api.mapper.ArticleMapper;
import de.paladinsinn.torg.codex.api.security.CodexMcpReaderOwnership;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.CodexHomeOverview;
import de.paladinsinn.torg.codex.application.port.in.CodexOverviewQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.mcp.api.McpAccess;
import de.paladinsinn.torg.core.mcp.api.McpAudience;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The reading MCP tools of the catalog (ADR-019, ADR-032, ADR-070). They are thin like the REST controllers: every
 * tool calls a driving port and maps with the mappers of the REST API. Entries pass the censoring of the caller through
 * {@link CurrentUserCensorFactory} only, so an anonymous caller reads the free tier and an owner the owned content.
 * Like the controllers, the tools read in one read-only transaction.
 */
@Transactional(readOnly = true)
public class CodexReaderTools {
    private final CodexMcpCatalog catalog;
    private final CatalogBrowseQuery browse;
    private final CodexOverviewQuery overview;
    private final CatalogReferenceQuery references;
    private final DeckDownloadQuery downloads;
    private final ArticleQuery articles;
    private final ArticleMapper articleMapper;
    private final CallerProductsPort products;
    private final CurrentUserCensorFactory censors;
    private final CodexMcpMapper mapper;

    /**
     * @param catalog       the catalog areas.
     * @param browse        the filtered lists of the reader pages.
     * @param overview      the overview of the catalog.
     * @param references    the publications by codex id and product id.
     * @param downloads     the downloads of the decks.
     * @param articles      the file-based articles.
     * @param articleMapper the mapper of the articles of the REST API.
     * @param products      the owned products of the caller.
     * @param censors       the censor of the caller.
     * @param mapper        the mapper of the results.
     */
    @SuppressWarnings("java:S107") // the ports and mappers of the reader tools
    public CodexReaderTools(final CodexMcpCatalog catalog, final CatalogBrowseQuery browse,
                            final CodexOverviewQuery overview, final CatalogReferenceQuery references,
                            final DeckDownloadQuery downloads, final ArticleQuery articles,
                            final ArticleMapper articleMapper, final CallerProductsPort products,
                            final CurrentUserCensorFactory censors, final CodexMcpMapper mapper) {
        this.catalog = catalog;
        this.browse = browse;
        this.overview = overview;
        this.references = references;
        this.downloads = downloads;
        this.articles = articles;
        this.articleMapper = articleMapper;
        this.products = products;
        this.censors = censors;
        this.mapper = mapper;
    }

    /**
     * @return the overview of the catalog for the caller.
     */
    @McpTool(name = "catalog_overview", description = "Shows the readable entries per catalogue area, the owned and"
            + " the missing publications, and the share of the unlocked content for the caller.",
            annotations = @McpTool.McpAnnotations(title = "Catalogue overview", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.Overview catalogOverview() {
        CodexHomeOverview home = overview.loadOverview();
        return new CodexMcpResults.Overview(ownership(), mapper.toCategories(home.categories()),
                mapper.toRefs(home.ownedPublications()), mapper.toRefs(home.missingPublications()),
                home.unlockedPercentage());
    }

    /**
     * @param area the area.
     * @param text the search text, or {@code null}.
     * @param cosm the slug of a cosm, or {@code null}.
     * @param tag  the slug of a tag, or {@code null}.
     * @return the matching entries.
     */
    @McpTool(name = "catalog_browse", description = "Searches a catalogue area like the reader pages: by text, cosm,"
            + " and tag. Lists the names and slugs of the entries that the caller may read.",
            annotations = @McpTool.McpAnnotations(title = "Browse a catalogue area", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.Browse catalogBrowse(
            @McpToolParam(description = CodexMcpCatalog.AREAS) final String area,
            @McpToolParam(description = "The search text.", required = false) final String text,
            @McpToolParam(description = "The slug of a cosm, for example aysle.", required = false) final String cosm,
            @McpToolParam(description = "The slug of a tag.", required = false) final String tag) {
        CatalogArea target = CodexMcpCatalog.area(area);
        return browseResult(target, browse.browse(target, criteria(text, cosm, tag)));
    }

    /**
     * @param area    the area of the list or group.
     * @param listKey the key of the list or group.
     * @param text    the search text, or {@code null}.
     * @return the readable members.
     */
    @McpTool(name = "catalog_members", description = "Lists the members of a spell list, miracle list, power list,"
            + " or perk group that the caller may read.",
            annotations = @McpTool.McpAnnotations(title = "Members of a list", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.Browse catalogMembers(
            @McpToolParam(description = "The area of the list: spell_list, miracle_list, power_list, or perk_group.")
            final String area,
            @McpToolParam(description = "The slug or id of the list.") final String listKey,
            @McpToolParam(description = "The search text.", required = false) final String text) {
        CatalogArea target = CodexMcpCatalog.area(area);
        return browse.browseMembers(target, listKey, criteria(text, null, null))
                .map(result -> browseResult(target, result)).orElseThrow(McpToolException::notFound);
    }

    /**
     * @param area the area.
     * @param cosm the slug of a cosm, or {@code null}.
     * @return the summary DTOs of the area.
     */
    @McpTool(name = "catalog_list", description = "Lists the summaries of a catalogue area, as GET /api/<area> does,"
            + " optionally of one cosm.",
            annotations = @McpTool.McpAnnotations(title = "List a catalogue area", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.CatalogList catalogList(
            @McpToolParam(description = CodexMcpCatalog.AREAS) final String area,
            @McpToolParam(description = "The slug of a cosm.", required = false) final String cosm) {
        CatalogArea target = CodexMcpCatalog.area(area);
        return new CodexMcpResults.CatalogList(target.name(), ownership(), catalog.list(target, blank(cosm)));
    }

    /**
     * @param area the area.
     * @param id   the id or slug.
     * @return the censored entry or its purchase teaser.
     */
    @McpTool(name = "catalog_entry", description = "Reads one catalogue entry, as GET /api/<area>/{id} does: the"
            + " entry with the content that the caller owns, or the purchase teaser of a locked entry.",
            annotations = @McpTool.McpAnnotations(title = "Read a catalogue entry", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.CatalogEntry catalogEntry(
            @McpToolParam(description = CodexMcpCatalog.AREAS) final String area,
            @McpToolParam(description = "The id or slug of the entry.") final String id) {
        CatalogArea target = CodexMcpCatalog.area(area);
        CodexMcpCatalog.Entry entry = catalog.entry(target, id, censors::create)
                .orElseThrow(McpToolException::notFound);
        return new CodexMcpResults.CatalogEntry(target.name(), entry.access(), ownership(), entry.value());
    }

    /**
     * @param codexId   the codex id, or {@code null}.
     * @param productId the DriveThruRPG product id, or {@code null}.
     * @return the matching publications.
     */
    @McpTool(name = "publication_lookup", description = "Finds the publications of a codex id or of a DriveThruRPG"
            + " product id.",
            annotations = @McpTool.McpAnnotations(title = "Find a publication", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public List<CodexMcpResults.PublicationRef> publicationLookup(
            @McpToolParam(description = "The codex id, for example core-rulebook.", required = false)
            final String codexId,
            @McpToolParam(description = "The DriveThruRPG product id.", required = false) final Integer productId) {
        if (productId != null) {
            return mapper.toReferenceRefs(references.findPublicationsByProductId(productId));
        }
        if (blank(codexId) == null) {
            throw McpToolException.invalid("codexId", "productId");
        }
        return references.findPublicationByCodexId(codexId)
                .map(found -> List.of(new CodexMcpResults.PublicationRef(found.id(), codexId, found.name())))
                .orElseGet(List::of);
    }

    /**
     * @param deck   the slug or id of the deck.
     * @param format the format.
     * @return the link of the download.
     */
    @McpTool(name = "deck_download_link", description = "Gives the link of the download of a card deck in the web UI;"
            + " the download needs the same ownership in the browser. Formats: cards_webp, cards_jpg, foundry_sdf.",
            annotations = @McpTool.McpAnnotations(title = "Link of a deck download", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public CodexMcpResults.DeckDownload deckDownloadLink(
            @McpToolParam(description = "The slug or id of the deck.") final String deck,
            @McpToolParam(description = "The format: cards_webp, cards_jpg, or foundry_sdf.") final String format) {
        DeckArchiveFormat wanted = Arrays.stream(DeckArchiveFormat.values())
                .filter(candidate -> candidate.name().equalsIgnoreCase(String.valueOf(format).replace('-', '_')))
                .findFirst().orElseThrow(() -> McpToolException.invalid("format"));
        return switch (downloads.prepare(deck, wanted)) {
            case DeckDownloadResult.Ready ready -> new CodexMcpResults.DeckDownload("/decks/"
                    + ready.plan().deckSlug() + "/" + wanted.name().toLowerCase(Locale.ROOT).replace('_', '-')
                    + ".zip", ready.plan().downloadFileName(), wanted.name().toLowerCase(Locale.ROOT));
            case DeckDownloadResult.Denied _ -> throw McpToolException.denied();
            case DeckDownloadResult.Absent _ -> throw McpToolException.notFound();
        };
    }

    /**
     * @param language the language, or {@code null} for all.
     * @return the summaries of the articles.
     */
    @McpTool(name = "article_list", description = "Lists the articles of the Torg Codex, for example the changelog,"
            + " optionally in one language (en, de, fr, es).",
            annotations = @McpTool.McpAnnotations(title = "List the articles", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public List<ArticleSummaryDto> articleList(
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        String wanted = blank(language);
        return (wanted == null ? articles.findAll() : articles.findAll(Locale.forLanguageTag(wanted))).stream()
                .map(articleMapper::toSummary).toList();
    }

    /**
     * @param slug     the slug.
     * @param language the language, or {@code null} for the default.
     * @return the censored article.
     */
    @McpTool(name = "article_get", description = "Reads an article of the Torg Codex by its slug, optionally in one"
            + " language (en, de, fr, es).",
            annotations = @McpTool.McpAnnotations(title = "Read an article", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.PUBLIC)
    public ArticleDetailDto articleGet(
            @McpToolParam(description = "The slug of the article, for example changelog.") final String slug,
            @McpToolParam(description = "The language: en, de, fr, or es.", required = false) final String language) {
        String wanted = blank(language);
        return (wanted == null ? articles.findBySlug(slug) : articles.findBySlug(slug, Locale.forLanguageTag(wanted)))
                .map(article -> articleMapper.toDetail(article, censors.create()))
                .orElseThrow(McpToolException::notFound);
    }

    /**
     * @return the owned publications of the caller and the state of its library.
     */
    @McpTool(name = "my_publications", description = "Lists the codex ids of the publications that the caller owns,"
            + " and whether the library of its user profile is still loading.",
            annotations = @McpTool.McpAnnotations(title = "My publications", readOnlyHint = true,
                    destructiveHint = false, idempotentHint = true, openWorldHint = false))
    @McpAccess(McpAudience.AUTHENTICATED)
    public CodexMcpResults.MyPublications myPublications() {
        return new CodexMcpResults.MyPublications(ownership(),
                products.current().codexIds().stream().sorted().toList());
    }

    private CodexMcpResults.Browse browseResult(final CatalogArea area, final CatalogBrowseResult result) {
        return new CodexMcpResults.Browse(area.name(), ownership(), result.totalAccessibleInCategory(),
                mapper.toBrowseEntries(result.entries()));
    }

    private static CatalogFilterCriteria criteria(final String text, final String cosm, final String tag) {
        return new CatalogFilterCriteria(text, set(cosm), Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC,
                new CatalogFilterCriteria.PublicationFilter.None(), set(tag));
    }

    private static Set<String> set(final String value) {
        String clean = blank(value);
        return clean == null ? Set.of() : Set.of(clean);
    }

    private static String blank(final String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String ownership() {
        return CodexMcpReaderOwnership.current().tag();
    }
}
