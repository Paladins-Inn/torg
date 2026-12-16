/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.service.CatalogQueryService;
import de.paladinsinn.torg.codex.application.service.ReferencedEntryResolver;
import de.paladinsinn.torg.codex.application.service.RestrictedCatalogQueryService;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaCosmPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaItemPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaMiracleListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaMiraclePersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPerkGroupPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPerkPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPowerListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPowerPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaPublicationPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaRacePersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaShardPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellListPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaSpellPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaTagPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaThreatPersistenceAdapter;
import de.paladinsinn.torg.codex.data.adapter.out.persistence.JpaVehiclePersistenceAdapter;
import de.paladinsinn.torg.codex.data.mapper.CosmEntityMapper;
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
import de.paladinsinn.torg.codex.data.repository.ItemRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleListRepository;
import de.paladinsinn.torg.codex.data.repository.MiracleRepository;
import de.paladinsinn.torg.codex.data.repository.PerkGroupRepository;
import de.paladinsinn.torg.codex.data.repository.PerkRepository;
import de.paladinsinn.torg.codex.data.repository.PowerListRepository;
import de.paladinsinn.torg.codex.data.repository.PowerRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.codex.data.repository.RaceRepository;
import de.paladinsinn.torg.codex.data.repository.ShardRepository;
import de.paladinsinn.torg.codex.data.repository.SpellListRepository;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import de.paladinsinn.torg.codex.data.repository.TagRepository;
import de.paladinsinn.torg.codex.data.repository.ThreatRepository;
import de.paladinsinn.torg.codex.data.repository.VehicleRepository;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Composes the use cases of {@code codex-application} with the persistence adapters of {@code codex-data} for an
 * anonymous caller, who owns only the free tier (ADR-047). It is the wiring of {@code torg-codex}
 * ({@code CatalogQueryConfiguration}) without HTTP and without the web layer.
 */
@TestConfiguration
class FreeTierUseCases {

    /**
     * The use cases for an anonymous reader.
     *
     * @param catalog           the restricted queries of the 14 product-bound areas
     * @param publications      the query of the publications
     * @param tags              the query of the tags
     * @param withoutProducts   the entries that the use cases reported because they have no product
     */
    record Queries(Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> catalog,
                   CatalogQuery<Publication> publications, CatalogQuery<Tag> tags, List<String> withoutProducts) {
    }

    @Bean
    Queries freeTierQueries(final ApplicationContext context) {
        List<String> withoutProducts = new CopyOnWriteArrayList<>();
        CallerProductsPort anonymous = OwnedProducts::anonymous;
        CatalogAccessObserver observer = (area, id, name) -> withoutProducts.add(area + ":" + id);
        CatalogAccessPolicy policy = new CatalogAccessPolicy();
        Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> catalog = new EnumMap<>(EntityType.class);

        catalog.put(EntityType.COSM, plain(EntityType.COSM, new JpaCosmPersistenceAdapter(
                context.getBean(CosmRepository.class), context.getBean(CosmEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.ITEM, plain(EntityType.ITEM, new JpaItemPersistenceAdapter(
                context.getBean(ItemRepository.class), context.getBean(ItemEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.MIRACLE, plain(EntityType.MIRACLE, miracles(context), anonymous, observer, policy));
        catalog.put(EntityType.PERK, plain(EntityType.PERK, new JpaPerkPersistenceAdapter(
                context.getBean(PerkRepository.class), context.getBean(PerkEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.GROUP, plain(EntityType.GROUP, new JpaPerkGroupPersistenceAdapter(
                context.getBean(PerkGroupRepository.class), context.getBean(PerkGroupEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.POWER, plain(EntityType.POWER, powers(context), anonymous, observer, policy));
        catalog.put(EntityType.RACE, plain(EntityType.RACE, new JpaRacePersistenceAdapter(
                context.getBean(RaceRepository.class), context.getBean(RaceEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.SHARD, plain(EntityType.SHARD, new JpaShardPersistenceAdapter(
                context.getBean(ShardRepository.class), context.getBean(ShardEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.SPELL, plain(EntityType.SPELL, spells(context), anonymous, observer, policy));
        catalog.put(EntityType.THREAT, plain(EntityType.THREAT, new JpaThreatPersistenceAdapter(
                context.getBean(ThreatRepository.class), context.getBean(ThreatEntityMapper.class)), anonymous, observer, policy));
        catalog.put(EntityType.VEHICLE, plain(EntityType.VEHICLE, new JpaVehiclePersistenceAdapter(
                context.getBean(VehicleRepository.class), context.getBean(VehicleEntityMapper.class)), anonymous, observer, policy));
        // The lists filter their embedded references like the application does.
        catalog.put(EntityType.MIRACLE_LIST, RestrictedCatalogQueryService.withReferences(EntityType.MIRACLE_LIST,
                new JpaMiracleListPersistenceAdapter(context.getBean(MiracleListRepository.class),
                        context.getBean(MiracleListEntityMapper.class)),
                anonymous, observer, policy, new ReferencedEntryResolver<>(miracles(context), observer, policy)));
        catalog.put(EntityType.POWER_LIST, RestrictedCatalogQueryService.withReferences(EntityType.POWER_LIST,
                new JpaPowerListPersistenceAdapter(context.getBean(PowerListRepository.class),
                        context.getBean(PowerListEntityMapper.class)),
                anonymous, observer, policy, new ReferencedEntryResolver<>(powers(context), observer, policy)));
        catalog.put(EntityType.SPELL_LIST, RestrictedCatalogQueryService.withReferences(EntityType.SPELL_LIST,
                new JpaSpellListPersistenceAdapter(context.getBean(SpellListRepository.class),
                        context.getBean(SpellListEntityMapper.class)),
                anonymous, observer, policy, new ReferencedEntryResolver<>(spells(context), observer, policy)));

        return new Queries(catalog,
                new CatalogQueryService<>(CatalogArea.PUBLICATION, new JpaPublicationPersistenceAdapter(
                        context.getBean(PublicationRepository.class), context.getBean(PublicationEntityMapper.class)),
                        CatalogUsageObserver.NO_OP),
                new CatalogQueryService<>(CatalogArea.TAG, new JpaTagPersistenceAdapter(
                        context.getBean(TagRepository.class), context.getBean(TagEntityMapper.class)),
                        CatalogUsageObserver.NO_OP),
                withoutProducts);
    }

    private static JpaMiraclePersistenceAdapter miracles(final ApplicationContext context) {
        return new JpaMiraclePersistenceAdapter(context.getBean(MiracleRepository.class),
                context.getBean(MiracleEntityMapper.class));
    }

    private static JpaPowerPersistenceAdapter powers(final ApplicationContext context) {
        return new JpaPowerPersistenceAdapter(context.getBean(PowerRepository.class),
                context.getBean(PowerEntityMapper.class));
    }

    private static JpaSpellPersistenceAdapter spells(final ApplicationContext context) {
        return new JpaSpellPersistenceAdapter(context.getBean(SpellRepository.class),
                context.getBean(SpellEntityMapper.class));
    }

    private static <T extends ProductBoundEntry> RestrictedCatalogQuery<T> plain(
            final EntityType area, final CatalogPersistencePort<T> persistence, final CallerProductsPort caller,
            final CatalogAccessObserver observer, final CatalogAccessPolicy policy) {
        return new RestrictedCatalogQueryService<>(area, persistence, caller, observer, policy);
    }
}
