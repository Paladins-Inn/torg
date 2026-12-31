/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CodexHomeOverview;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.model.Publication;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/**
 * Maps the values of the driving ports to the results of the MCP tools that the REST API has no DTO for (ADR-014,
 * ADR-070). It maps names, ids, and slugs only, never text of an entry.
 */
@Mapper(componentModel = "spring")
public interface CodexMcpMapper {
    /**
     * @param resolved an entry of a browse result.
     * @return its id, name, and slug.
     */
    @Mapping(target = "id", expression = "java(resolved.entry().id())")
    @Mapping(target = "name", expression = "java(resolved.entry().name())")
    @Mapping(target = "slug", source = "canonicalSlug")
    CodexMcpResults.BrowseEntry toBrowseEntry(CatalogBrowseResult.ResolvedEntry resolved);

    /**
     * @param entries entries of a browse result.
     * @return their ids, names, and slugs.
     */
    List<CodexMcpResults.BrowseEntry> toBrowseEntries(List<CatalogBrowseResult.ResolvedEntry> entries);

    /**
     * @param category the readable entries of an area.
     * @return the category.
     */
    @Mapping(target = "area", expression = "java(category.area().name())")
    CodexMcpResults.Category toCategory(CodexHomeOverview.CategorySummary category);

    /**
     * @param categories the readable entries of the areas.
     * @return the categories.
     */
    List<CodexMcpResults.Category> toCategories(List<CodexHomeOverview.CategorySummary> categories);

    /**
     * @param publication a publication.
     * @return its id, codex id, and name.
     */
    @Mapping(target = "id", expression = "java(publication.id())")
    @Mapping(target = "codexId", expression = "java(publication.codexId())")
    @Mapping(target = "name", expression = "java(publication.name())")
    CodexMcpResults.PublicationRef toRef(Publication publication);

    /**
     * @param publications publications.
     * @return their ids, codex ids, and names.
     */
    List<CodexMcpResults.PublicationRef> toRefs(List<Publication> publications);

    /**
     * @param reference the reference of a publication.
     * @return its id, codex id, and name.
     */
    CodexMcpResults.PublicationRef toRef(CatalogPublicationReference reference);

    /**
     * @param references references of publications.
     * @return their ids, codex ids, and names.
     */
    List<CodexMcpResults.PublicationRef> toReferenceRefs(List<CatalogPublicationReference> references);

    /**
     * @param deck a deck.
     * @return its summary.
     */
    @Mapping(target = "type", expression = "java(deck.type().name())")
    @Mapping(target = "cosm", source = "cosmSlug")
    @Mapping(target = "cards", expression = "java(deck.cardCount())")
    CodexMcpResults.DeckSummary toSummary(Deck deck);

    /**
     * @param decks decks.
     * @return their summaries.
     */
    List<CodexMcpResults.DeckSummary> toSummaries(List<Deck> decks);

    /**
     * @param card a card.
     * @return its code and publication.
     */
    @Mapping(target = "publication", source = "publicationCodexId")
    CodexMcpResults.DeckCardRef toRef(DeckCard card);

    /**
     * @param cards cards.
     * @return their codes and publications.
     */
    List<CodexMcpResults.DeckCardRef> toCardRefs(List<DeckCard> cards);
}
