/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.mcp;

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
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.core.mcp.api.McpToolException;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The catalog areas of the MCP reader tools (ADR-019, ADR-070): for each area the driving port and the summary and
 * detail mappers of its REST controller. A product-bound entry passes the restricted query and the censoring mapper
 * exactly like the REST controller of its area: the censored detail, the purchase teaser, or nothing. The
 * publications and tags are public reference data, and the decks are filtered by the ownership (ADR-032).
 */
public class CodexMcpCatalog {
    /** The description of the argument {@code area}. */
    static final String AREAS = "The catalogue area: race, perk, perk_group, spell, spell_list, miracle, miracle_list,"
            + " power, power_list, item, vehicle, cosm, shard, threat, publication, tag, deck, or faction"
            + " (the name or the URL segment, for example spells).";

    /** One area: its summaries and its entries. */
    interface Area {
        /**
         * @param cosm the slug of a cosm, or {@code null} for all.
         * @return the summaries.
         */
        List<?> list(String cosm);

        /**
         * @param identifier the id or the slug.
         * @param censor     creates the censor of the caller.
         * @return the entry; empty if it is missing or unassigned.
         */
        Optional<Entry> entry(String identifier, Supplier<Censor> censor);
    }

    /**
     * An entry for the caller.
     *
     * @param access {@code granted} or {@code teaser}.
     * @param value  the detail DTO or the teaser DTO.
     */
    record Entry(String access, Object value) {
        static final String GRANTED = "granted";
        static final String TEASER = "teaser";
    }

    private final Map<CatalogArea, Area> areas = new EnumMap<>(CatalogArea.class);

    /**
     * @param ports   the driving ports of the areas.
     * @param mappers the mappers of the REST controllers.
     * @param decks   the decks.
     * @param teasers the mapper of the purchase teasers.
     * @param results the mapper of the decks.
     */
    public CodexMcpCatalog(final Ports ports, final Mappers mappers, final DeckCatalogQuery decks,
                           final EntryTeaserMapper teasers, final CodexMcpMapper results) {
        restricted(CatalogArea.RACE, ports.races(), mappers.races()::toSummary, mappers.races()::toDetail, teasers);
        restricted(CatalogArea.PERK, ports.perks(), mappers.perks()::toSummary, mappers.perks()::toDetail, teasers);
        restricted(CatalogArea.PERK_GROUP, ports.perkGroups(), mappers.perkGroups()::toSummary,
                mappers.perkGroups()::toDetail, teasers);
        restricted(CatalogArea.SPELL, ports.spells(), mappers.spells()::toSummary, mappers.spells()::toDetail,
                teasers);
        restricted(CatalogArea.SPELL_LIST, ports.spellLists(), mappers.spellLists()::toSummary,
                mappers.spellLists()::toDetail, teasers);
        restricted(CatalogArea.MIRACLE, ports.miracles(), mappers.miracles()::toSummary,
                mappers.miracles()::toDetail, teasers);
        restricted(CatalogArea.MIRACLE_LIST, ports.miracleLists(), mappers.miracleLists()::toSummary,
                mappers.miracleLists()::toDetail, teasers);
        restricted(CatalogArea.POWER, ports.powers(), mappers.powers()::toSummary, mappers.powers()::toDetail,
                teasers);
        restricted(CatalogArea.POWER_LIST, ports.powerLists(), mappers.powerLists()::toSummary,
                mappers.powerLists()::toDetail, teasers);
        restricted(CatalogArea.ITEM, ports.items(), mappers.items()::toSummary, mappers.items()::toDetail, teasers);
        restricted(CatalogArea.VEHICLE, ports.vehicles(), mappers.vehicles()::toSummary,
                mappers.vehicles()::toDetail, teasers);
        restricted(CatalogArea.COSM, ports.cosms(), mappers.cosms()::toSummary, mappers.cosms()::toDetail, teasers);
        restricted(CatalogArea.SHARD, ports.shards(), mappers.shards()::toSummary, mappers.shards()::toDetail,
                teasers);
        restricted(CatalogArea.THREAT, ports.threats(), mappers.threats()::toSummary, mappers.threats()::toDetail,
                teasers);
        restricted(CatalogArea.FACTION, ports.factions(), mappers.factions()::toSummary,
                mappers.factions()::toDetail, teasers);
        areas.put(CatalogArea.PUBLICATION, new PublicationArea(ports.publications(), mappers.publications()));
        areas.put(CatalogArea.TAG, new TagArea(ports.tags(), mappers.tags()));
        areas.put(CatalogArea.DECK, new DeckArea(decks, results));
    }

    /**
     * @param value the name of an area, for example {@code SPELL_LIST} or {@code spell_list}, or its URL segment, for
     *              example {@code spell-lists}.
     * @return the area.
     * @throws McpToolException {@code invalid} with the violation {@code area} for an unknown area.
     */
    static CatalogArea area(final String value) {
        String wanted = value == null ? "" : value.strip();
        return Arrays.stream(CatalogArea.values())
                .filter(area -> area.name().equalsIgnoreCase(wanted.replace('-', '_')))
                .findFirst()
                .or(() -> CatalogArea.fromPathSegment(wanted.toLowerCase(Locale.ROOT)))
                .orElseThrow(() -> McpToolException.invalid("area"));
    }

    /**
     * @param area the area.
     * @param cosm the slug of a cosm, or {@code null} for all.
     * @return the summaries of the area.
     */
    List<?> list(final CatalogArea area, final String cosm) {
        return areas.get(area).list(cosm);
    }

    /**
     * @param area       the area.
     * @param identifier the id or the slug.
     * @param censor     creates the censor of the caller.
     * @return the entry for the caller; empty if it is missing or unassigned.
     */
    Optional<Entry> entry(final CatalogArea area, final String identifier, final Supplier<Censor> censor) {
        return areas.get(area).entry(identifier, censor);
    }

    private <T extends ProductBoundEntry> void restricted(final CatalogArea area,
                                                          final RestrictedCatalogQuery<T> query,
                                                          final Function<T, ?> summary,
                                                          final BiFunction<T, Censor, ?> detail,
                                                          final EntryTeaserMapper teasers) {
        areas.put(area, new RestrictedArea<>(query, summary, detail, teasers));
    }

    /**
     * A product-bound area behind the restricted query (ADR-019).
     *
     * @param query   the restricted query.
     * @param summary the summary mapper.
     * @param detail  the censoring detail mapper.
     * @param teasers the teaser mapper.
     * @param <T>     the type of the entries.
     */
    record RestrictedArea<T extends ProductBoundEntry>(RestrictedCatalogQuery<T> query, Function<T, ?> summary,
                                                       BiFunction<T, Censor, ?> detail, EntryTeaserMapper teasers)
            implements Area {
        @Override
        public List<?> list(final String cosm) {
            return (cosm == null ? query.findAll() : query.findByCosm(cosm)).stream().map(summary).toList();
        }

        @Override
        public Optional<Entry> entry(final String identifier, final Supplier<Censor> censor) {
            return switch (query.findByIdentifier(identifier)) {
                case EntryAccess.Granted<T> granted ->
                        Optional.of(new Entry(Entry.GRANTED, detail.apply(granted.entry(), censor.get())));
                case EntryAccess.Teaser<T> teaser -> Optional.of(new Entry(Entry.TEASER, teasers.toDto(teaser)));
                case EntryAccess.Absent<T> _ -> Optional.empty();
            };
        }
    }

    /**
     * The publications, public reference data. The query names its type, so the rule A2 of the DRM sees that it reads
     * no product-bound entry.
     *
     * @param query  the query.
     * @param mapper the mapper of the REST controller.
     */
    record PublicationArea(CatalogQuery<Publication> query, PublicationMapper mapper) implements Area {
        @Override
        public List<?> list(final String cosm) {
            return (cosm == null ? query.findAll() : query.findByCosm(cosm)).stream().map(mapper::toSummary).toList();
        }

        @Override
        public Optional<Entry> entry(final String identifier, final Supplier<Censor> censor) {
            return granted(query.findByIdentifier(identifier).map(mapper::toDetail));
        }
    }

    /**
     * The tags, public reference data.
     *
     * @param query  the query.
     * @param mapper the mapper of the REST controller.
     */
    record TagArea(CatalogQuery<Tag> query, TagMapper mapper) implements Area {
        @Override
        public List<?> list(final String cosm) {
            return (cosm == null ? query.findAll() : query.findByCosm(cosm)).stream().map(mapper::toSummary).toList();
        }

        @Override
        public Optional<Entry> entry(final String identifier, final Supplier<Censor> censor) {
            return granted(query.findByIdentifier(identifier).map(mapper::toDetail));
        }
    }

    private static Optional<Entry> granted(final Optional<?> detail) {
        return detail.map(value -> new Entry(Entry.GRANTED, value));
    }

    /**
     * The card decks, filtered by the ownership of the caller (ADR-032).
     *
     * @param decks   the query of the decks.
     * @param results the mapper of the decks.
     */
    record DeckArea(DeckCatalogQuery decks, CodexMcpMapper results) implements Area {
        @Override
        public List<?> list(final String cosm) {
            return results.toSummaries(decks.listDecks().stream()
                    .filter(deck -> cosm == null || cosm.equals(deck.cosmSlug())).toList());
        }

        @Override
        public Optional<Entry> entry(final String identifier, final Supplier<Censor> censor) {
            return switch (decks.findByIdentifier(identifier)) {
                case DeckAccess.Granted granted -> Optional.of(new Entry(Entry.GRANTED, new CodexMcpResults.DeckView(
                        results.toSummary(granted.ownedView()), results.toCardRefs(granted.ownedView().cards()),
                        List.copyOf(granted.ownedProducts()), List.copyOf(granted.lockedProducts()))));
                case DeckAccess.Teaser teaser -> Optional.of(new Entry(Entry.TEASER, new CodexMcpResults.DeckView(
                        results.toSummary(teaser.deck()), List.of(), List.of(),
                        List.copyOf(teaser.requiredProducts()))));
                case DeckAccess.Absent _ -> Optional.empty();
            };
        }
    }

    /**
     * The driving ports of the areas.
     *
     * @param races        races.
     * @param perks        perks.
     * @param perkGroups   perk groups.
     * @param spells       spells.
     * @param spellLists   spell lists.
     * @param miracles     miracles.
     * @param miracleLists miracle lists.
     * @param powers       powers.
     * @param powerLists   power lists.
     * @param items        items.
     * @param vehicles     vehicles.
     * @param cosms        cosms.
     * @param shards       shards.
     * @param threats      threats.
     * @param factions     factions.
     * @param publications publications.
     * @param tags         tags.
     */
    @SuppressWarnings("java:S107") // one restricted query per catalog area, as in the composition root
    public record Ports(RestrictedCatalogQuery<Race> races, RestrictedCatalogQuery<Perk> perks,
                        RestrictedCatalogQuery<PerkGroup> perkGroups, RestrictedCatalogQuery<Spell> spells,
                        RestrictedCatalogQuery<SpellList> spellLists, RestrictedCatalogQuery<Miracle> miracles,
                        RestrictedCatalogQuery<MiracleList> miracleLists, RestrictedCatalogQuery<Power> powers,
                        RestrictedCatalogQuery<PowerList> powerLists, RestrictedCatalogQuery<Item> items,
                        RestrictedCatalogQuery<Vehicle> vehicles, RestrictedCatalogQuery<Cosm> cosms,
                        RestrictedCatalogQuery<Shard> shards, RestrictedCatalogQuery<Threat> threats,
                        RestrictedCatalogQuery<Faction> factions, CatalogQuery<Publication> publications,
                        CatalogQuery<Tag> tags) {
    }

    /**
     * The mappers of the REST controllers of the areas.
     *
     * @param races        races.
     * @param perks        perks.
     * @param perkGroups   perk groups.
     * @param spells       spells.
     * @param spellLists   spell lists.
     * @param miracles     miracles.
     * @param miracleLists miracle lists.
     * @param powers       powers.
     * @param powerLists   power lists.
     * @param items        items.
     * @param vehicles     vehicles.
     * @param cosms        cosms.
     * @param shards       shards.
     * @param threats      threats.
     * @param factions     factions.
     * @param publications publications.
     * @param tags         tags.
     */
    @SuppressWarnings("java:S107") // one mapper per catalog area, as in the REST controllers
    public record Mappers(RaceMapper races, PerkMapper perks, PerkGroupMapper perkGroups, SpellMapper spells,
                          SpellListMapper spellLists, MiracleMapper miracles, MiracleListMapper miracleLists,
                          PowerMapper powers, PowerListMapper powerLists, ItemMapper items, VehicleMapper vehicles,
                          CosmMapper cosms, ShardMapper shards, ThreatMapper threats, FactionMapper factions,
                          PublicationMapper publications, TagMapper tags) {
    }
}
