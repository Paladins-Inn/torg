/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

import de.paladinsinn.torg.codex.api.dto.EntryTeaserDto;
import de.paladinsinn.torg.codex.api.dto.PublicationDetailDto;
import de.paladinsinn.torg.codex.api.dto.PublicationSummaryDto;
import de.paladinsinn.torg.codex.api.dto.TagDetailDto;
import de.paladinsinn.torg.codex.api.mapper.CosmMapper;
import de.paladinsinn.torg.codex.api.mapper.EntryTeaserMapper;
import de.paladinsinn.torg.codex.api.mapper.FactionMapper;
import de.paladinsinn.torg.codex.api.mapper.ItemMapper;
import de.paladinsinn.torg.codex.api.mapper.MiracleListMapper;
import de.paladinsinn.torg.codex.api.mapper.MiracleMapper;
import de.paladinsinn.torg.codex.api.mapper.PerkGroupMapper;
import de.paladinsinn.torg.codex.api.mapper.PerkMapper;
import de.paladinsinn.torg.codex.api.mapper.PowerListMapper;
import de.paladinsinn.torg.codex.api.mapper.PowerMapper;
import de.paladinsinn.torg.codex.api.mapper.PublicationMapper;
import de.paladinsinn.torg.codex.api.mapper.RaceMapper;
import de.paladinsinn.torg.codex.api.mapper.ShardMapper;
import de.paladinsinn.torg.codex.api.mapper.SpellListMapper;
import de.paladinsinn.torg.codex.api.mapper.SpellMapper;
import de.paladinsinn.torg.codex.api.mapper.TagMapper;
import de.paladinsinn.torg.codex.api.mapper.ThreatMapper;
import de.paladinsinn.torg.codex.api.mapper.VehicleMapper;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;

import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The catalog areas of the MCP reader tools: the area names, the restricted entries with the censoring mapper and the
 * teaser, the public reference data, and the decks filtered by the ownership (ADR-019, ADR-032).
 */
class CodexMcpCatalogTest {
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-00000000c001");
    private final Censor censor = mock(Censor.class);
    private final EntryTeaserMapper teasers = mock(EntryTeaserMapper.class);
    private final CodexMcpMapper results = Mappers.getMapper(CodexMcpMapper.class);

    @ParameterizedTest
    @CsvSource({"SPELL_LIST, SPELL_LIST", "spell_list, SPELL_LIST", "spell-list, SPELL_LIST", "spell-lists, SPELL_LIST",
        "groups, PERK_GROUP", "perk-groups, PERK_GROUP", " Spells , SPELL", "deck, DECK"})
    void areasAreFoundByNameAndUrlSegment(final String value, final CatalogArea area) {
        assertThat(CodexMcpCatalog.area(value)).isEqualTo(area);
    }

    @Test
    void anUnknownAreaIsInvalid() {
        for (String value : new String[] {"unknown", null}) {
            assertThatThrownBy(() -> CodexMcpCatalog.area(value)).isInstanceOfSatisfying(McpToolException.class,
                    failure -> {
                        assertThat(failure.getCode()).isEqualTo(McpErrorCode.INVALID);
                        assertThat(failure.getViolations()).containsExactly("area");
                    });
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void aRestrictedEntryIsCensoredGrantedOrTeasedOrAbsent() {
        RestrictedCatalogQuery<ProductBoundEntry> query = mock(RestrictedCatalogQuery.class);
        ProductBoundEntry entry = mock(ProductBoundEntry.class);
        var area = new CodexMcpCatalog.RestrictedArea<ProductBoundEntry>(query, found -> "summary",
                (found, used) -> used == censor ? "censored detail" : "wrong censor", teasers);
        EntryAccess.Teaser<ProductBoundEntry> teaser = new EntryAccess.Teaser<>(ID, "Locked", EntityType.SPELL,
                new TreeSet<>(List.of("paid")));
        EntryTeaserDto teaserDto = new EntryTeaserDto(ID, "Locked", "spell", List.of());
        when(teasers.toDto(teaser)).thenReturn(teaserDto);
        when(query.findByIdentifier("granted")).thenReturn(EntryAccess.granted(entry));
        when(query.findByIdentifier("teaser")).thenReturn(teaser);
        when(query.findByIdentifier("absent")).thenReturn(EntryAccess.absent());

        assertThat(area.entry("granted", () -> censor))
                .contains(new CodexMcpCatalog.Entry(CodexMcpCatalog.Entry.GRANTED, "censored detail"));
        assertThat(area.entry("teaser", () -> censor))
                .contains(new CodexMcpCatalog.Entry(CodexMcpCatalog.Entry.TEASER, teaserDto));
        assertThat(area.entry("absent", () -> censor)).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void restrictedSummariesAreListedOfAllOrOneCosm() {
        RestrictedCatalogQuery<ProductBoundEntry> query = mock(RestrictedCatalogQuery.class);
        ProductBoundEntry entry = mock(ProductBoundEntry.class);
        when(query.findAll()).thenReturn(List.of(entry, entry));
        when(query.findByCosm("aysle")).thenReturn(List.of(entry));
        var area = new CodexMcpCatalog.RestrictedArea<ProductBoundEntry>(query, found -> "summary",
                (found, used) -> "detail", teasers);

        assertThat(items(area.list(null))).containsExactly("summary", "summary");
        assertThat(items(area.list("aysle"))).containsExactly("summary");
    }

    @Test
    @SuppressWarnings("unchecked")
    void publicReferenceDataIsListedAndReadWithoutCensor() {
        CatalogQuery<Publication> publications = mock(CatalogQuery.class);
        PublicationMapper publicationMapper = mock(PublicationMapper.class);
        Publication publication = mock(Publication.class);
        PublicationSummaryDto summary = mock(PublicationSummaryDto.class);
        PublicationDetailDto detail = mock(PublicationDetailDto.class);
        when(publications.findAll()).thenReturn(List.of(publication, publication));
        when(publications.findByCosm("aysle")).thenReturn(List.of(publication));
        when(publications.findByIdentifier("a")).thenReturn(Optional.of(publication));
        when(publications.findByIdentifier("x")).thenReturn(Optional.empty());
        when(publicationMapper.toSummary(publication)).thenReturn(summary);
        when(publicationMapper.toDetail(publication)).thenReturn(detail);
        var area = new CodexMcpCatalog.PublicationArea(publications, publicationMapper);

        assertThat(items(area.list(null))).containsExactly(summary, summary);
        assertThat(items(area.list("aysle"))).containsExactly(summary);
        assertThat(area.entry("a", () -> censor))
                .contains(new CodexMcpCatalog.Entry(CodexMcpCatalog.Entry.GRANTED, detail));
        assertThat(area.entry("x", () -> censor)).isEmpty();

        CatalogQuery<Tag> tags = mock(CatalogQuery.class);
        TagMapper tagMapper = mock(TagMapper.class);
        Tag tag = mock(Tag.class);
        TagDetailDto tagDetail = mock(TagDetailDto.class);
        when(tags.findAll()).thenReturn(List.of(tag));
        when(tags.findByCosm("aysle")).thenReturn(List.of());
        when(tags.findByIdentifier("t")).thenReturn(Optional.of(tag));
        when(tagMapper.toDetail(tag)).thenReturn(tagDetail);
        var tagArea = new CodexMcpCatalog.TagArea(tags, tagMapper);

        assertThat(tagArea.list(null)).hasSize(1);
        assertThat(tagArea.list("aysle")).isEmpty();
        assertThat(tagArea.entry("t", () -> censor))
                .contains(new CodexMcpCatalog.Entry(CodexMcpCatalog.Entry.GRANTED, tagDetail));
        verifyNoInteractions(censor);
    }

    @Test
    void decksAreFilteredByCosmAndOwnership() {
        DeckCatalogQuery decks = mock(DeckCatalogQuery.class);
        Deck aysle = deck("aysle-deck", "aysle", new DeckCard("A1", "paid", 1));
        Deck core = deck("core-deck", "core", new DeckCard("C1", "core-rulebook", 1));
        when(decks.listDecks()).thenReturn(List.of(aysle, core));
        when(decks.findByIdentifier("core-deck")).thenReturn(new DeckAccess.Granted(core,
                new TreeSet<>(List.of("core-rulebook")), new TreeSet<>(List.of("paid"))));
        when(decks.findByIdentifier("aysle-deck")).thenReturn(new DeckAccess.Teaser(aysle,
                new TreeSet<>(List.of("paid"))));
        when(decks.findByIdentifier("none")).thenReturn(new DeckAccess.Absent());
        var area = new CodexMcpCatalog.DeckArea(decks, results);

        assertThat(area.list(null)).hasSize(2);
        assertThat(area.list("aysle")).extracting("slug").containsExactly("aysle-deck");
        CodexMcpResults.DeckView granted = (CodexMcpResults.DeckView) area.entry("core-deck", () -> censor)
                .orElseThrow().value();
        assertThat(granted.cards()).containsExactly(new CodexMcpResults.DeckCardRef("C1", "core-rulebook"));
        assertThat(granted.ownedProducts()).containsExactly("core-rulebook");
        assertThat(granted.missingProducts()).containsExactly("paid");
        var teaser = area.entry("aysle-deck", () -> censor).orElseThrow();
        assertThat(teaser.access()).isEqualTo(CodexMcpCatalog.Entry.TEASER);
        assertThat(((CodexMcpResults.DeckView) teaser.value()).cards()).isEmpty();
        assertThat(area.entry("none", () -> censor)).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyAreaHasItsPortAndMappers() {
        RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Spell> spells =
                mock(RestrictedCatalogQuery.class);
        CatalogQuery<de.paladinsinn.torg.codex.domain.model.Tag> tags = mock(CatalogQuery.class);
        var ports = new CodexMcpCatalog.Ports(mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), spells, mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class),
                mock(RestrictedCatalogQuery.class), mock(RestrictedCatalogQuery.class), mock(CatalogQuery.class), tags);
        var mappers = new CodexMcpCatalog.Mappers(mock(RaceMapper.class), mock(PerkMapper.class),
                mock(PerkGroupMapper.class), mock(SpellMapper.class), mock(SpellListMapper.class),
                mock(MiracleMapper.class), mock(MiracleListMapper.class), mock(PowerMapper.class),
                mock(PowerListMapper.class), mock(ItemMapper.class), mock(VehicleMapper.class), mock(CosmMapper.class),
                mock(ShardMapper.class), mock(ThreatMapper.class), mock(FactionMapper.class),
                mock(PublicationMapper.class), mock(TagMapper.class));
        when(spells.findAll()).thenReturn(List.of());
        when(tags.findByIdentifier("x")).thenReturn(Optional.empty());
        var catalog = new CodexMcpCatalog(ports, mappers, mock(DeckCatalogQuery.class), teasers, results);

        for (CatalogArea area : CatalogArea.values()) {
            assertThat(catalog.list(area, null)).as("area %s", area).isNotNull();
        }
        assertThat(catalog.entry(CatalogArea.TAG, "x", () -> censor)).isEmpty();
    }

    private static List<Object> items(final List<?> values) {
        return new java.util.ArrayList<Object>(values);
    }

    private static Deck deck(final String slug, final String cosm, final DeckCard card) {
        return new Deck(UUID.randomUUID(), slug, slug, DeckType.values()[0], cosm, cosm, 1, List.of(card));
    }
}
