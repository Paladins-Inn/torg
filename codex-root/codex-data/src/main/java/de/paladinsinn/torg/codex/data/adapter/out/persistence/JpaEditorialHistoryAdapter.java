/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Kind;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort;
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
import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.model.Faction;
import de.paladinsinn.torg.codex.data.model.Item;
import de.paladinsinn.torg.codex.data.model.Miracle;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.Power;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.model.Race;
import de.paladinsinn.torg.codex.data.model.Shard;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.Tag;
import de.paladinsinn.torg.codex.data.model.Threat;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Reads the change log of the catalog entries with {@link ChangeLog} of torg-persistence (ADR-066) and gives the states as
 * domain records, so that the editorial scope checks them like the present ones.
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaEditorialHistoryAdapter implements EditorialHistoryPort {
    private static final Map<CatalogArea, Type<?, ?>> TYPES = Map.ofEntries(
            Map.entry(CatalogArea.COSM, type(Cosm.class, CosmEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.FACTION, type(Faction.class, FactionEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.ITEM, type(Item.class, ItemEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.MIRACLE, type(Miracle.class, MiracleEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.MIRACLE_LIST, type(MiracleList.class, MiracleListEntityMapper.class,
                    mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.PERK, type(Perk.class, PerkEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.PERK_GROUP, type(PerkGroup.class, PerkGroupEntityMapper.class,
                    mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.POWER, type(Power.class, PowerEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.POWER_LIST, type(PowerList.class, PowerListEntityMapper.class,
                    mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.PUBLICATION, type(Publication.class, PublicationEntityMapper.class,
                    mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.RACE, type(Race.class, RaceEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.SHARD, type(Shard.class, ShardEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.SPELL, type(Spell.class, SpellEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.SPELL_LIST, type(SpellList.class, SpellListEntityMapper.class,
                    mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.TAG, type(Tag.class, TagEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.THREAT, type(Threat.class, ThreatEntityMapper.class, mapper -> mapper::toDomain)),
            Map.entry(CatalogArea.VEHICLE, type(Vehicle.class, VehicleEntityMapper.class, mapper -> mapper::toDomain)));

    private final ChangeLog changeLog;
    /** The mappers of the categories. */
    private final BeanFactory beans;

    @Override
    public RevisionPage revisions(CatalogArea area, UUID id, int page, int size) {
        var found = changeLog.findRevisions(TYPES.get(area).entity(), id, page, size);
        return new RevisionPage(found.content().stream().map(revision -> new Revision(revision.revision(),
                revision.created(), revision.actor(), Kind.valueOf(revision.kind().name()))).toList(), found.total());
    }

    @Override
    public Optional<RecordedChange> change(CatalogArea area, UUID id, long revision) {
        return change(TYPES.get(area), id, revision);
    }

    private <E, M> Optional<RecordedChange> change(Type<E, M> type, UUID id, long revision) {
        Function<E, CatalogEntry> domain = type.conversion().apply(beans.getBean(type.mapper()));
        return changeLog.findEntities(type.entity(), id, revision).map(change -> new RecordedChange(
                Kind.valueOf(change.revision().kind().name()), change.previousKnown(), change.fields(),
                domain.apply(change.before()), domain.apply(change.after())));
    }

    private static <E, M> Type<E, M> type(Class<E> entity, Class<M> mapper,
                                          Function<M, Function<E, CatalogEntry>> conversion) {
        return new Type<>(entity, mapper, conversion);
    }

    /**
     * The entity of a category with its mapper.
     *
     * @param entity     the audited entity
     * @param mapper     the mapper of the entity
     * @param conversion the conversion of the mapper; it turns {@code null} into {@code null}
     * @param <E>        the entity
     * @param <M>        the mapper
     */
    private record Type<E, M>(Class<E> entity, Class<M> mapper, Function<M, Function<E, CatalogEntry>> conversion) {
    }
}
