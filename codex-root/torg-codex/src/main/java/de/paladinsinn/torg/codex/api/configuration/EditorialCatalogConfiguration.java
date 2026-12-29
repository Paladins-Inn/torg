/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.drivethru.adapter.out.event.SpringDomainEventPublisherAdapter;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.EditorialActorPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialImagePort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.application.port.out.EditorialRelationshipLookup;
import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.application.service.EditorialCatalogService;
import de.paladinsinn.torg.codex.application.service.EditorialDraftPreview;
import de.paladinsinn.torg.codex.application.service.EditorialHistoryService;
import de.paladinsinn.torg.codex.application.service.EditorialMarkupValidator;
import de.paladinsinn.torg.codex.application.service.EditorialRelationships;
import de.paladinsinn.torg.codex.application.service.EditorialTags;
import de.paladinsinn.torg.codex.application.service.EditorialSources;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Faction;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.ResolvableType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Composition root of the editorial use cases shared by the admin browser and API. It binds the restricted
 * queries of the 15 product-bound areas, the public reference queries, the effective editorial permissions, the
 * transactional write port, the relationship lookup and the publication registry through interface types only. Without editorial
 * credentials (non-web contexts) every operation fails closed and nothing is registered. Both admin surfaces receive
 * the observed operations, which record low-cardinality results without source, credentials or subject identifiers.
 */
@Configuration
public class EditorialCatalogConfiguration {
    private static final Map<CatalogArea, Class<?>> RESTRICTED = restricted();
    /** The images that entries refer to; without an image function (ADR-042) no image exists. */
    private EditorialImagePort images = EditorialImagePort.NONE;

    /**
     * Reads the images of the entries from the shared image function (ADR-042).
     *
     * @param query the images; absent where the image function is off
     */
    @Autowired
    void images(ObjectProvider<ImageQuery> query) {
        images = id -> Optional.ofNullable(query.getIfAvailable()).flatMap(stored -> stored.findById(id))
                .map(image -> new EditorialImagePort.StoredImage(image.getContentType(), image.getWidth(),
                        image.getHeight()));
    }

    private static Map<CatalogArea, Class<?>> restricted() {
        Map<CatalogArea, Class<?>> types = new EnumMap<>(CatalogArea.class);
        types.put(CatalogArea.COSM, Cosm.class);
        types.put(CatalogArea.RACE, Race.class);
        types.put(CatalogArea.PERK, Perk.class);
        types.put(CatalogArea.PERK_GROUP, PerkGroup.class);
        types.put(CatalogArea.SPELL, Spell.class);
        types.put(CatalogArea.SPELL_LIST, SpellList.class);
        types.put(CatalogArea.MIRACLE, Miracle.class);
        types.put(CatalogArea.MIRACLE_LIST, MiracleList.class);
        types.put(CatalogArea.POWER, Power.class);
        types.put(CatalogArea.POWER_LIST, PowerList.class);
        types.put(CatalogArea.ITEM, Item.class);
        types.put(CatalogArea.VEHICLE, Vehicle.class);
        types.put(CatalogArea.SHARD, Shard.class);
        types.put(CatalogArea.THREAT, Threat.class);
        types.put(CatalogArea.FACTION, Faction.class);
        return Map.copyOf(types);
    }

    @Bean
    EditorialSources editorialSources(ListableBeanFactory beans, CatalogQuery<Publication> publicationCatalogQuery,
                                      CatalogQuery<Tag> tagCatalogQuery,
                                      ObjectProvider<EditorialPermissionsPort> permissions) {
        var sources = EditorialSources.builder(publicationCatalogQuery, grants(permissions))
                .tags(tagCatalogQuery);
        RESTRICTED.forEach((area, type) -> sources.restricted(area, beans.<RestrictedCatalogQuery<?>>getBeanProvider(
                ResolvableType.forClassWithGenerics(RestrictedCatalogQuery.class, type)).getObject()));
        return sources.build();
    }

    @Bean
    EditorialRelationships editorialRelationships(EditorialSources sources, EditorialRelationshipLookup lookup,
                                                  EditorialCatalogWritePort writer) {
        return new EditorialRelationships(sources, lookup, writer);
    }

    @Bean
    EditorialCatalogService editorialCatalog(EditorialSources sources, ObjectProvider<EditorialPermissionsPort> permissions,
                                             ObjectProvider<EditorialActorPort> actors, EditorialCatalogWritePort writer,
                                             EditorialReferenceLookup references,
                                             EditorialRelationships relationships, EditorialTags editorialTags,
                                             ApplicationEventPublisher publisher) {
        return new EditorialCatalogService(sources, grants(permissions), actors.getIfAvailable(() -> Optional::empty),
                writer, references, relationships,
                editorialMarkupValidator(references))
                .withTags(editorialTags).withEvents(new SpringDomainEventPublisherAdapter(publisher))
                .withImages(images);
    }

    /** Shared markup check of editorial drafts and saves, resolving references through the reference lookup. */
    @Bean
    EditorialMarkupValidator editorialMarkupValidator(EditorialReferenceLookup references) {
        return new EditorialMarkupValidator(references);
    }

    /** Tags of catalog entries (ADR-035): all public tags as choices and the stored assignments. */
    @Bean
    EditorialTags editorialTags(CatalogQuery<Tag> tagCatalogQuery, EntryTagPort entryTags) {
        return new EditorialTags(tagCatalogQuery::peekAll, entryTags);
    }

    @Bean
    EditorialDraftPreview editorialPreview(EditorialCatalogService editorialCatalog, TorgMarkupService markupService,
                                           CatalogAccessPolicy catalogAccessPolicy,
                                           ConditionalBlockProcessor conditionalBlockProcessor) {
        return new EditorialDraftPreview(editorialCatalog, markupService, catalogAccessPolicy,
                conditionalBlockProcessor);
    }

    /**
     * The editorial use cases as injected into both admin surfaces: every operation records its low-cardinality
     * result (Micrometer and ECS) and an unavailable authorization service fails closed as a shared outcome.
     */
    @Bean
    @Primary
    ObservedEditorialCatalog editorialOperations(EditorialCatalogService editorialCatalog,
                                                 EditorialDraftPreview editorialPreview, MeterRegistry meters) {
        return new ObservedEditorialCatalog(editorialCatalog, editorialPreview, meters);
    }

    /** The changes of the catalog entries within the editorial scope (ADR-066). */
    @Bean
    EditorialHistoryService editorialHistory(EditorialSources sources, ObjectProvider<EditorialPermissionsPort> permissions,
                                             EditorialRelationships relationships, EditorialHistoryPort history) {
        return new EditorialHistoryService(sources, grants(permissions), relationships, history);
    }

    /** The history as injected into both admin surfaces, observed like the other editorial operations. */
    @Bean
    @Primary
    ObservedEditorialHistory editorialHistoryOperations(EditorialHistoryService editorialHistory, MeterRegistry meters) {
        return new ObservedEditorialHistory(editorialHistory, meters);
    }

    private static EditorialPermissionsPort grants(ObjectProvider<EditorialPermissionsPort> permissions) {
        return permissions.getIfAvailable(() -> () -> EditorialScope.Grants.NONE);
    }
}
