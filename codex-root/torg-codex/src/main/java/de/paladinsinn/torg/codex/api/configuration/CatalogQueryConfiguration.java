/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.springframework.beans.factory.ObjectProvider;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaCatalogReferenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaCosmPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaFactionPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaItemPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaMiraclePersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaMiracleListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPerkPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPerkGroupPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPowerPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPowerListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPublicationPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaRacePersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaShardPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaTagPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaThreatPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaVehiclePersistenceAdapter;
import de.paladinsinn.torg.codex.data.mapper.CatalogReferenceEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.CosmEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.FactionEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ItemEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.MiracleEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.MiracleListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PerkEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PerkGroupEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PowerEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PowerListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.PublicationEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.RaceEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ShardEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.SpellEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.SpellListEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.TagEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.ThreatEntityMapper;
import de.paladinsinn.torg.codex.data.mapper.VehicleEntityMapper;
import de.paladinsinn.torg.codex.data.repository.CosmRepository;
import de.paladinsinn.torg.codex.data.repository.FactionRepository;
import de.paladinsinn.torg.codex.data.repository.ItemRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleListRepository;
import de.paladinsinn.torg.codex.data.repository.PerkRepository;
import de.paladinsinn.torg.codex.data.repository.PerkGroupRepository;
import de.paladinsinn.torg.codex.data.repository.PowerRepository;
import de.paladinsinn.torg.codex.data.repository.PowerListRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.codex.data.repository.RaceRepository;
import de.paladinsinn.torg.codex.data.repository.ShardRepository;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import de.paladinsinn.torg.codex.data.repository.SpellListRepository;
import de.paladinsinn.torg.codex.data.repository.TagRepository;
import de.paladinsinn.torg.codex.data.repository.ThreatRepository;
import de.paladinsinn.torg.codex.data.repository.VehicleRepository;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogSnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.SitemapCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.GatedAssetPort;
import de.paladinsinn.torg.codex.application.port.out.DeckUsageObserver;
import de.paladinsinn.torg.codex.application.service.CatalogQueryService;
import de.paladinsinn.torg.codex.application.service.CatalogReferenceQueryService;
import de.paladinsinn.torg.codex.application.service.CatalogEntrySnapshotService;
import de.paladinsinn.torg.codex.application.service.CatalogSnapshotService;
import de.paladinsinn.torg.codex.application.service.DeckCatalogService;
import de.paladinsinn.torg.codex.application.service.ReferencedEntryResolver;
import de.paladinsinn.torg.codex.application.service.RestrictedCatalogQueryService;
import de.paladinsinn.torg.codex.application.service.SitemapCatalogService;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaDeckPersistenceAdapter;
import de.paladinsinn.torg.codex.data.mapper.DeckEntityMapper;
import de.paladinsinn.torg.codex.data.repository.DeckRepository;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Composition root that connects framework-specific persistence adapters to use cases.
 *
 * <p>Each catalog area's driving-port bean is typed against its framework-independent domain
 * model and wired to the corresponding outbound {@code Jpa{Area}PersistenceAdapter}, which maps
 * JPA entities to domain models via MapStruct. Product-gate rendering (censoring) is applied at
 * the inbound (web) boundary in the controllers/DTO mappers, not here.
 *
 * <p>The 15 product-bound areas are exposed only as {@link RestrictedCatalogQuery} beans that
 * apply the domain-level product-ownership DRM (ADR-019). Unrestricted {@link CatalogQuery} beans
 * exist only for the public reference data: publications and tags. Caller ownership
 * is wired through the {@link CallerProductsPort} interface type only. Spell, miracle and power
 * lists filter their embedded references through a {@link ReferencedEntryResolver} backed by the
 * batched persistence adapter of the referenced area.
 */
@Configuration
@RequiredArgsConstructor
public class CatalogQueryConfiguration {

    private final CallerProductsPort callerProducts;
    private final CatalogAccessObserver observer;
    private final CatalogUsageObserver usageObserver;
    private final ObjectProvider<EditorialPermissionsPort> editorialProvider;
    private final CatalogAccessPolicy policy;
    private final DeckAccessPolicy deckAccessPolicy;

    // The JPA adapters are beans of their own, so that Spring can proxy them (@Transactional) and tests can replace them.
    @Bean
    JpaCosmPersistenceAdapter jpaCosmPersistenceAdapter(CosmRepository repository, CosmEntityMapper mapper) {
        return new JpaCosmPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaSpellListPersistenceAdapter jpaSpellListPersistenceAdapter(
            SpellListRepository repository, SpellListEntityMapper mapper) {
        return new JpaSpellListPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaCatalogReferenceAdapter jpaCatalogReferenceAdapter(
            CosmRepository cosmRepository, PublicationRepository publicationRepository,
            CatalogReferenceEntityMapper referenceMapper) {
        return new JpaCatalogReferenceAdapter(cosmRepository, publicationRepository, referenceMapper);
    }

    @Bean
    JpaDeckPersistenceAdapter jpaDeckPersistenceAdapter(DeckRepository repository, DeckEntityMapper mapper) {
        return new JpaDeckPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaFactionPersistenceAdapter jpaFactionPersistenceAdapter(FactionRepository repository, FactionEntityMapper mapper) {
        return new JpaFactionPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaItemPersistenceAdapter jpaItemPersistenceAdapter(ItemRepository repository, ItemEntityMapper mapper) {
        return new JpaItemPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaMiracleListPersistenceAdapter jpaMiracleListPersistenceAdapter(MiracleListRepository repository, MiracleListEntityMapper mapper) {
        return new JpaMiracleListPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaMiraclePersistenceAdapter jpaMiraclePersistenceAdapter(MiracleRepository repository, MiracleEntityMapper mapper) {
        return new JpaMiraclePersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaPerkGroupPersistenceAdapter jpaPerkGroupPersistenceAdapter(PerkGroupRepository repository, PerkGroupEntityMapper mapper) {
        return new JpaPerkGroupPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaPerkPersistenceAdapter jpaPerkPersistenceAdapter(PerkRepository repository, PerkEntityMapper mapper) {
        return new JpaPerkPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaPowerListPersistenceAdapter jpaPowerListPersistenceAdapter(PowerListRepository repository, PowerListEntityMapper mapper) {
        return new JpaPowerListPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaPowerPersistenceAdapter jpaPowerPersistenceAdapter(PowerRepository repository, PowerEntityMapper mapper) {
        return new JpaPowerPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaPublicationPersistenceAdapter jpaPublicationPersistenceAdapter(PublicationRepository repository, PublicationEntityMapper mapper) {
        return new JpaPublicationPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaRacePersistenceAdapter jpaRacePersistenceAdapter(RaceRepository repository, RaceEntityMapper mapper) {
        return new JpaRacePersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaShardPersistenceAdapter jpaShardPersistenceAdapter(ShardRepository repository, ShardEntityMapper mapper) {
        return new JpaShardPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaSpellPersistenceAdapter jpaSpellPersistenceAdapter(SpellRepository repository, SpellEntityMapper mapper) {
        return new JpaSpellPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaTagPersistenceAdapter jpaTagPersistenceAdapter(TagRepository repository, TagEntityMapper mapper) {
        return new JpaTagPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaThreatPersistenceAdapter jpaThreatPersistenceAdapter(ThreatRepository repository, ThreatEntityMapper mapper) {
        return new JpaThreatPersistenceAdapter(repository, mapper);
    }

    @Bean
    JpaVehiclePersistenceAdapter jpaVehiclePersistenceAdapter(VehicleRepository repository, VehicleEntityMapper mapper) {
        return new JpaVehiclePersistenceAdapter(repository, mapper);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Cosm> cosmCatalogQuery(
            CatalogPersistencePort<de.paladinsinn.torg.codex.domain.model.Cosm> persistence) {
        return restricted(EntityType.COSM, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Faction> factionCatalogQuery(
            JpaFactionPersistenceAdapter persistence) {
        return restricted(EntityType.FACTION, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Item> itemCatalogQuery(
            JpaItemPersistenceAdapter persistence) {
        return restricted(EntityType.ITEM, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Miracle> miracleCatalogQuery(
            JpaMiraclePersistenceAdapter persistence) {
        return restricted(EntityType.MIRACLE, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.MiracleList> miracleListCatalogQuery(
            JpaMiracleListPersistenceAdapter persistence, JpaMiraclePersistenceAdapter referenced) {
        return RestrictedCatalogQueryService.withReferences(EntityType.MIRACLE_LIST,
                persistence, accessPorts(), observer, policy,
                new ReferencedEntryResolver<>(referenced, observer, policy),
                usageObserver);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Perk> perkCatalogQuery(
            JpaPerkPersistenceAdapter persistence) {
        return restricted(EntityType.PERK, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.PerkGroup> perkGroupCatalogQuery(
            JpaPerkGroupPersistenceAdapter persistence) {
        return restricted(EntityType.GROUP, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Power> powerCatalogQuery(
            JpaPowerPersistenceAdapter persistence) {
        return restricted(EntityType.POWER, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.PowerList> powerListCatalogQuery(
            JpaPowerListPersistenceAdapter persistence, JpaPowerPersistenceAdapter referenced) {
        return RestrictedCatalogQueryService.withReferences(EntityType.POWER_LIST,
                persistence, accessPorts(), observer, policy,
                new ReferencedEntryResolver<>(referenced, observer, policy),
                usageObserver);
    }

    @Bean
    CatalogQuery<de.paladinsinn.torg.codex.domain.model.Publication> publicationCatalogQuery(
            JpaPublicationPersistenceAdapter persistence) {
        return new CatalogQueryService<>(CatalogArea.PUBLICATION, persistence, usageObserver);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Race> raceCatalogQuery(
            JpaRacePersistenceAdapter persistence) {
        return restricted(EntityType.RACE, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Shard> shardCatalogQuery(
            JpaShardPersistenceAdapter persistence) {
        return restricted(EntityType.SHARD, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Spell> spellCatalogQuery(
            JpaSpellPersistenceAdapter persistence) {
        return restricted(EntityType.SPELL, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.SpellList> spellListCatalogQuery(
            JpaSpellListPersistenceAdapter persistence, JpaSpellPersistenceAdapter referenced) {
        return RestrictedCatalogQueryService.withReferences(EntityType.SPELL_LIST,
                persistence, accessPorts(), observer, policy,
                new ReferencedEntryResolver<>(referenced, observer, policy),
                usageObserver);
    }

    @Bean
    CatalogQuery<de.paladinsinn.torg.codex.domain.model.Tag> tagCatalogQuery(
            JpaTagPersistenceAdapter persistence) {
        return new CatalogQueryService<>(CatalogArea.TAG, persistence, usageObserver);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Threat> threatCatalogQuery(
            JpaThreatPersistenceAdapter persistence) {
        return restricted(EntityType.THREAT, persistence);
    }

    @Bean
    RestrictedCatalogQuery<de.paladinsinn.torg.codex.domain.model.Vehicle> vehicleCatalogQuery(
            JpaVehiclePersistenceAdapter persistence) {
        return restricted(EntityType.VEHICLE, persistence);
    }

    /**
     * One bean satisfying both {@link de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery} and
     * {@link de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery}: a second
     * {@code @Bean} method merely casting this one to the other interface would register a second
     * bean definition of the same runtime type, making every autowiring site ambiguous.
     */
    @Bean
    DeckCatalogService deckCatalogService(
            JpaDeckPersistenceAdapter persistence, GatedAssetPort assets, DeckUsageObserver deckUsage) {
        return new DeckCatalogService(persistence, assets, callerProducts,
                deckAccessPolicy, usageObserver, deckUsage);
    }

    @Bean
    de.paladinsinn.torg.codex.application.service.DeckArchiveAssembler deckArchiveAssembler(GatedAssetPort assets) {
        return new de.paladinsinn.torg.codex.application.service.DeckArchiveAssembler(assets);
    }

    @Bean
    CatalogReferenceQuery catalogReferenceQuery(JpaCatalogReferenceAdapter persistence) {
        return new CatalogReferenceQueryService(persistence, observer, policy);
    }

    /**
     * The public state of the factions and cosms for other systems (ADR-003). It works without a caller: its two queries,
     * which are no beans, find every entry, and {@link CatalogSnapshotService} returns only what an anonymous reader sees.
     */
    @Bean
    CatalogSnapshotQuery catalogSnapshotQuery(
            JpaFactionPersistenceAdapter factions,
            CatalogPersistencePort<de.paladinsinn.torg.codex.domain.model.Cosm> cosms, EditorialCatalogWritePort writer) {
        return new CatalogSnapshotService(everyEntry(EntityType.FACTION, factions), everyEntry(EntityType.COSM, cosms),
                writer, policy);
    }

    /**
     * The reader pages of the sitemap (ADR-069). Its queries are no beans: they see the free tier only
     * ({@link OwnedProducts#anonymous()}), record no usage, report no entry without products, and have no editorial
     * access, so the sitemap is the same for every visitor and never names a gated entry (ADR-019).
     */
    @Bean
    @SuppressWarnings("java:S107") // One persistence adapter of each catalog area, as in the rest of this class.
    SitemapCatalogQuery sitemapCatalogQuery(
            CatalogPersistencePort<de.paladinsinn.torg.codex.domain.model.Cosm> cosms,
            JpaFactionPersistenceAdapter factions, JpaItemPersistenceAdapter items,
            JpaMiraclePersistenceAdapter miracles, JpaMiracleListPersistenceAdapter miracleLists,
            JpaPerkPersistenceAdapter perks, JpaPerkGroupPersistenceAdapter perkGroups,
            JpaPowerPersistenceAdapter powers, JpaPowerListPersistenceAdapter powerLists,
            JpaRacePersistenceAdapter races, JpaShardPersistenceAdapter shards, JpaSpellPersistenceAdapter spells,
            JpaSpellListPersistenceAdapter spellLists, JpaThreatPersistenceAdapter threats,
            JpaVehiclePersistenceAdapter vehicles, JpaPublicationPersistenceAdapter publications,
            JpaTagPersistenceAdapter tags, JpaDeckPersistenceAdapter decks, GatedAssetPort assets) {
        Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> areas = new EnumMap<>(EntityType.class);
        areas.put(EntityType.COSM, anonymous(EntityType.COSM, cosms));
        areas.put(EntityType.FACTION, anonymous(EntityType.FACTION, factions));
        areas.put(EntityType.ITEM, anonymous(EntityType.ITEM, items));
        areas.put(EntityType.MIRACLE, anonymous(EntityType.MIRACLE, miracles));
        areas.put(EntityType.MIRACLE_LIST, anonymous(EntityType.MIRACLE_LIST, miracleLists));
        areas.put(EntityType.PERK, anonymous(EntityType.PERK, perks));
        areas.put(EntityType.GROUP, anonymous(EntityType.GROUP, perkGroups));
        areas.put(EntityType.POWER, anonymous(EntityType.POWER, powers));
        areas.put(EntityType.POWER_LIST, anonymous(EntityType.POWER_LIST, powerLists));
        areas.put(EntityType.RACE, anonymous(EntityType.RACE, races));
        areas.put(EntityType.SHARD, anonymous(EntityType.SHARD, shards));
        areas.put(EntityType.SPELL, anonymous(EntityType.SPELL, spells));
        areas.put(EntityType.SPELL_LIST, anonymous(EntityType.SPELL_LIST, spellLists));
        areas.put(EntityType.THREAT, anonymous(EntityType.THREAT, threats));
        areas.put(EntityType.VEHICLE, anonymous(EntityType.VEHICLE, vehicles));
        return new SitemapCatalogService(areas,
                new CatalogQueryService<>(CatalogArea.PUBLICATION, publications, CatalogUsageObserver.NO_OP),
                new CatalogQueryService<>(CatalogArea.TAG, tags, CatalogUsageObserver.NO_OP),
                new DeckCatalogService(decks, assets, OwnedProducts::anonymous, deckAccessPolicy,
                        CatalogUsageObserver.NO_OP),
                policy, deckAccessPolicy);
    }

    private <T extends ProductBoundEntry> RestrictedCatalogQuery<T> anonymous(
            EntityType area, CatalogPersistencePort<T> persistence) {
        // This constructor gives the query no editorial access.
        return new RestrictedCatalogQueryService<>(area, persistence, OwnedProducts::anonymous,
                (entryArea, id, name) -> { }, policy, CatalogUsageObserver.NO_OP);
    }

    /**
     * The public state of the other catalog entries for other systems (ADR-003). Like {@link #catalogSnapshotQuery}, it
     * works without a caller: its queries find every entry, and {@link CatalogEntrySnapshotService} decides for an
     * anonymous reader ({@link OwnedProducts#anonymous()}), never with the products of the current caller.
     */
    @Bean
    CatalogEntrySnapshotQuery catalogEntrySnapshotQuery(
            JpaRacePersistenceAdapter races, JpaPerkPersistenceAdapter perks, JpaPerkGroupPersistenceAdapter groups,
            JpaSpellPersistenceAdapter spells, JpaSpellListPersistenceAdapter spellLists,
            JpaMiraclePersistenceAdapter miracles, JpaMiracleListPersistenceAdapter miracleLists,
            JpaPowerPersistenceAdapter powers, JpaPowerListPersistenceAdapter powerLists, JpaItemPersistenceAdapter items,
            JpaVehiclePersistenceAdapter vehicles, JpaShardPersistenceAdapter shards, JpaThreatPersistenceAdapter threats,
            JpaPublicationPersistenceAdapter publications, JpaTagPersistenceAdapter tags,
            EditorialCatalogWritePort writer) {
        Map<CatalogArea, RestrictedCatalogQuery<? extends ProductBoundEntry>> entries = new EnumMap<>(CatalogArea.class);
        entries.put(CatalogArea.RACE, everyEntry(EntityType.RACE, races));
        entries.put(CatalogArea.PERK, everyEntry(EntityType.PERK, perks));
        entries.put(CatalogArea.PERK_GROUP, everyEntry(EntityType.GROUP, groups));
        entries.put(CatalogArea.SPELL, everyEntry(EntityType.SPELL, spells));
        entries.put(CatalogArea.SPELL_LIST, everyEntry(EntityType.SPELL_LIST, spellLists));
        entries.put(CatalogArea.MIRACLE, everyEntry(EntityType.MIRACLE, miracles));
        entries.put(CatalogArea.MIRACLE_LIST, everyEntry(EntityType.MIRACLE_LIST, miracleLists));
        entries.put(CatalogArea.POWER, everyEntry(EntityType.POWER, powers));
        entries.put(CatalogArea.POWER_LIST, everyEntry(EntityType.POWER_LIST, powerLists));
        entries.put(CatalogArea.ITEM, everyEntry(EntityType.ITEM, items));
        entries.put(CatalogArea.VEHICLE, everyEntry(EntityType.VEHICLE, vehicles));
        entries.put(CatalogArea.SHARD, everyEntry(EntityType.SHARD, shards));
        entries.put(CatalogArea.THREAT, everyEntry(EntityType.THREAT, threats));
        return new CatalogEntrySnapshotService(entries, Map.of(CatalogArea.SPELL, spells::findAllById,
                CatalogArea.MIRACLE, miracles::findAllById, CatalogArea.POWER, powers::findAllById,
                CatalogArea.ITEM, items::findAllById), new CatalogQueryService<>(publications),
                new CatalogQueryService<>(tags), writer, policy);
    }

    private <T extends ProductBoundEntry> RestrictedCatalogQuery<T> everyEntry(
            EntityType area, CatalogPersistencePort<T> persistence) {
        return new RestrictedCatalogQueryService<>(area, persistence, OwnedProducts::anonymous, observer, policy,
                CatalogUsageObserver.NO_OP, () -> new EditorialScope.Grants(true, Set.of()));
    }

    private <T extends ProductBoundEntry> RestrictedCatalogQuery<T> restricted(
            EntityType area, CatalogPersistencePort<T> persistence) {
        return new RestrictedCatalogQueryService<>(area, persistence, callerProducts, observer, policy, usageObserver,
                editorialPermissions());
    }

    private EditorialPermissionsPort editorialPermissions() {
        // Non-web jobs have no credential context.
        return editorialProvider.getIfAvailable(() -> () -> EditorialScope.Grants.NONE);
    }

    private RestrictedCatalogQueryService.AccessPorts accessPorts() {
        return new RestrictedCatalogQueryService.AccessPorts(callerProducts, editorialPermissions());
    }
}
