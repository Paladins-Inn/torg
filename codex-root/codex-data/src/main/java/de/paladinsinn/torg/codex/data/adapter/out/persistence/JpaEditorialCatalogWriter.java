/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.data.mapper.EditorialEntityMapper;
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
import de.paladinsinn.torg.codex.data.model.TorgEntity;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Transactional editorial writer of all 17 categories (T020, T027, T029, T034). An update atomically compares
 * and advances the record's editorial revision, pins the legacy slug seed on the first rename, applies the proposed
 * fields to the managed entity (keeping UUID and unnamed collection members), compares and advances the related
 * records of relationship deltas, applies the deltas through {@link JpaEditorialRelationships} and appends the
 * metadata-only audit entries. A creation serializes per area, checks unique identifiers, inserts the record with
 * a generated UUID, reserves a collision-free slug seed, applies the relationship additions and appends the audit
 * entries. A deletion is soft, exists only for factions, and compares and advances the revision like an update. Any
 * failure rolls back everything.
 */
@Repository
@RequiredArgsConstructor
public class JpaEditorialCatalogWriter implements EditorialCatalogWritePort {
    private static final String UPDATE_ACTION = "update";
    private static final String CREATE_ACTION = "create";
    private static final String DELETE_ACTION = "delete";
    /** Namespace of the per-area advisory locks serializing slug seed reservations ("torg" in ASCII). */
    private static final long LOCK_PREFIX = 0x746f7267L;
    private static final long LOCK_NAMESPACE = LOCK_PREFIX << Integer.SIZE;
    private static final Map<CatalogArea, EntityType> ENTITY_TYPES = entities();
    private final EntityManager entities;
    private final EditorialEntityMapper mapper;
    private final JpaEditorialAuditAdapter audit;
    private final JpaEditorialRelationships relationships;
    private final JpaEntryTagAdapter tags;
    private final Clock clock = Clock.systemUTC();

    private static Map<CatalogArea, EntityType> entities() {
        Map<CatalogArea, EntityType> types = new EnumMap<>(CatalogArea.class);
        types.put(CatalogArea.RACE, entity(Race.class, Race::new));
        types.put(CatalogArea.PERK, entity(Perk.class, Perk::new));
        types.put(CatalogArea.PERK_GROUP, entity(PerkGroup.class, PerkGroup::new));
        types.put(CatalogArea.SPELL, entity(Spell.class, Spell::new));
        types.put(CatalogArea.SPELL_LIST, entity(SpellList.class, SpellList::new));
        types.put(CatalogArea.MIRACLE, entity(Miracle.class, Miracle::new));
        types.put(CatalogArea.MIRACLE_LIST, entity(MiracleList.class, MiracleList::new));
        types.put(CatalogArea.POWER, entity(Power.class, Power::new));
        types.put(CatalogArea.POWER_LIST, entity(PowerList.class, PowerList::new));
        types.put(CatalogArea.ITEM, entity(Item.class, Item::new));
        types.put(CatalogArea.VEHICLE, entity(Vehicle.class, Vehicle::new));
        types.put(CatalogArea.COSM, entity(Cosm.class, Cosm::new));
        types.put(CatalogArea.SHARD, entity(Shard.class, Shard::new));
        types.put(CatalogArea.THREAT, entity(Threat.class, Threat::new));
        types.put(CatalogArea.PUBLICATION, entity(Publication.class, Publication::new));
        types.put(CatalogArea.TAG, entity(Tag.class, Tag::new));
        types.put(CatalogArea.FACTION, entity(Faction.class, Faction::new));
        return Map.copyOf(types);
    }

    @Override
    @Transactional(readOnly = true)
    public OptionalLong revision(CatalogArea area, UUID id) {
        var revisions = entities.createQuery("SELECT e.editorialRevision FROM " + entity(area) + " e WHERE e.id = :id",
                Long.class).setParameter("id", id).getResultList();
        return revisions.isEmpty() ? OptionalLong.empty() : OptionalLong.of(revisions.getFirst());
    }

    @Override
    @Transactional
    public long update(CatalogArea area, CatalogEntry proposed, long expectedRevision, Relations relations, UUID actor) {
        Object entity = advance(area, proposed.id(), expectedRevision);
        if (entity instanceof TorgEntity torg && torg.getSlugSeed() == null
                && !Objects.equals(torg.getName(), proposed.name())) {
            // Pin the legacy base so canonical reader URLs, Codex links and slug-backed relations keep resolving.
            torg.setSlugSeed(CatalogSlugs.normalize(torg.getName()));
        }
        apply(proposed, entity);
        relate(entity, relations, actor);
        tag(area, proposed.id(), relations.tagging(), actor);
        long revision = expectedRevision + 1;
        commit(() -> audit.append(actor, area.singularTag(), proposed.id(), UPDATE_ACTION, revision));
        return revision;
    }

    @Override
    @Transactional
    public long delete(CatalogArea area, UUID id, long expectedRevision, UUID actor) {
        if (!area.isDeletable()) {
            throw new UnsupportedOperationException("No editorial deletion for " + area);
        }
        Faction faction = (Faction) advance(area, id, expectedRevision);
        faction.setDeleted(OffsetDateTime.now(clock));
        long revision = expectedRevision + 1;
        commit(() -> audit.append(actor, area.singularTag(), id, DELETE_ACTION, revision));
        return revision;
    }

    /** Compares and advances the revision of a record and returns its managed entity. */
    private Object advance(CatalogArea area, UUID id, long expectedRevision) {
        int advanced = entities.createQuery("UPDATE " + entity(area) + " e SET e.editorialRevision = "
                        + "e.editorialRevision + 1 WHERE e.id = :id AND e.editorialRevision = :expected")
                .setParameter("id", id).setParameter("expected", expectedRevision).executeUpdate();
        if (advanced != 1) {
            throw revision(area, id).isPresent() ? new StaleRevisionException() : new MissingRecordException();
        }
        Object entity = entities.find(type(area), id);
        if (entity == null) {
            throw new MissingRecordException();
        }
        return entity;
    }

    @Override
    @Transactional
    public UUID create(CatalogArea area, CatalogEntry proposed, Relations relations, UUID actor) {
        lock(area);
        if (proposed instanceof de.paladinsinn.torg.codex.domain.model.Publication publication
                && exists("SELECT count(p) FROM Publication p WHERE p.codexId = :key", publication.codexId())) {
            throw new ConflictException("codexId");
        }
        if (proposed instanceof de.paladinsinn.torg.codex.domain.model.Cosm cosm
                && exists("SELECT count(c) FROM Cosm c WHERE c.slug = :key", cosm.slug())) {
            throw new ConflictException("slug");
        }
        if (proposed instanceof de.paladinsinn.torg.codex.domain.model.Faction faction && slugTaken(faction.slug())) {
            throw new ConflictException("slug");
        }
        Object entity = instantiate(area);
        apply(proposed, entity);
        commit(() -> entities.persist(entity));
        UUID id = entity instanceof Publication publication ? publication.getId() : ((TorgEntity) entity).getId();
        if (entity instanceof TorgEntity torg && !(entity instanceof Cosm) && !(entity instanceof Faction)) {
            torg.setSlugSeed(CatalogSlugs.reserveSeed(proposed.name(), id, claimed(area, id)));
        }
        relate(entity, relations, actor);
        tag(area, id, relations.tagging(), actor);
        commit(() -> audit.append(actor, area.singularTag(), id, CREATE_ACTION, 0L));
        return id;
    }

    /** Slug bases and canonical slugs used by the other records of an area. */
    private Set<String> claimed(CatalogArea area, UUID created) {
        List<Object[]> rows = entities.createQuery("SELECT e.id, e.slugSeed, e.name FROM " + entity(area)
                + " e WHERE e.id <> :id", Object[].class).setParameter("id", created).getResultList();
        Set<String> claimed = new HashSet<>(CatalogSlugs.resolveCanonicalSlugs(rows, row -> (UUID) row[0],
                row -> CatalogSlugs.seedOrName((String) row[1], (String) row[2])).values());
        rows.forEach(row -> claimed.add(CatalogSlugs.normalize(CatalogSlugs.seedOrName((String) row[1], (String) row[2]))));
        return claimed;
    }

    /** Guards the related records first, so none of them is loaded before its revision is advanced. */
    private void relate(Object entity, Relations relations, UUID actor) {
        if (relations.memberships().isEmpty() && relations.guards().isEmpty()) {
            return;
        }
        commit(() -> {
            relationships.guard(relations.guards(), actor);
            relationships.apply(entity, relations);
        });
    }

    /**
     * Replaces the entry's tags (ADR-035), creating the named new tags first: each as a public root tag with a
     * reserved slug seed and its own audit entry, or reusing a tag of the same name ignoring case.
     */
    private void tag(CatalogArea area, UUID entry, Tagging tagging, UUID actor) {
        if (tagging == null) {
            return;
        }
        commit(() -> {
            Set<UUID> assigned = new LinkedHashSet<>(tagging.assigned());
            tagging.created().forEach(name -> assigned.add(createTag(name, actor)));
            tags.replace(area, entry, assigned);
        });
    }

    private UUID createTag(String name, UUID actor) {
        lock(CatalogArea.TAG);
        var existing = entities.createQuery("SELECT t.id FROM Tag t WHERE lower(t.name) = lower(:name) ORDER BY t.id",
                UUID.class).setParameter("name", name).setMaxResults(1).getResultList();
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        Tag tag = new Tag();
        tag.setName(name);
        entities.persist(tag);
        entities.flush();
        tag.setSlugSeed(CatalogSlugs.reserveSeed(name, tag.getId(), claimed(CatalogArea.TAG, tag.getId())));
        audit.append(actor, CatalogArea.TAG.singularTag(), tag.getId(), CREATE_ACTION, 0L);
        return tag.getId();
    }

    private void lock(CatalogArea area) {
        entities.createNativeQuery("SELECT count(*) FROM (SELECT pg_advisory_xact_lock(:key)) AS l")
                .setParameter("key", LOCK_NAMESPACE + area.ordinal()).getSingleResult();
    }

    /** Whether a faction has the slug, a deleted one included, which no JPQL query finds. */
    private boolean slugTaken(String slug) {
        return ((Number) entities.createNativeQuery("SELECT count(*) FROM torg_faction WHERE slug = :slug")
                .setParameter("slug", slug).getSingleResult()).longValue() > 0;
    }

    private boolean exists(String query, String key) {
        return entities.createQuery(query, Long.class).setParameter("key", key).getSingleResult() > 0;
    }

    private void commit(Runnable step) {
        try {
            entities.flush();
            step.run();
            entities.flush();
        } catch (PersistenceException rejected) {
            throw new RejectedWriteException();
        }
    }

    private static Object instantiate(CatalogArea area) {
        Object entity = entityType(area).factory().get();
        if (entity instanceof Publication publication) {
            publication.setId(UUID.randomUUID());
        }
        return entity;
    }

    private void apply(CatalogEntry proposed, Object entity) {
        switch (proposed) {
            case de.paladinsinn.torg.codex.domain.model.Cosm e -> mapper.update(e, (Cosm) entity);
            case de.paladinsinn.torg.codex.domain.model.Faction e -> mapper.update(e, (Faction) entity);
            case de.paladinsinn.torg.codex.domain.model.Item e -> mapper.update(e, (Item) entity);
            case de.paladinsinn.torg.codex.domain.model.Miracle e -> mapper.update(e, (Miracle) entity);
            case de.paladinsinn.torg.codex.domain.model.MiracleList e -> mapper.update(e, (MiracleList) entity);
            case de.paladinsinn.torg.codex.domain.model.Perk e -> mapper.update(e, (Perk) entity);
            case de.paladinsinn.torg.codex.domain.model.PerkGroup e -> mapper.update(e, (PerkGroup) entity);
            case de.paladinsinn.torg.codex.domain.model.Power e -> mapper.update(e, (Power) entity);
            case de.paladinsinn.torg.codex.domain.model.PowerList e -> mapper.update(e, (PowerList) entity);
            case de.paladinsinn.torg.codex.domain.model.Publication e -> mapper.update(e, (Publication) entity);
            case de.paladinsinn.torg.codex.domain.model.Race e -> mapper.update(e, (Race) entity);
            case de.paladinsinn.torg.codex.domain.model.Shard e -> mapper.update(e, (Shard) entity);
            case de.paladinsinn.torg.codex.domain.model.Spell e -> mapper.update(e, (Spell) entity);
            case de.paladinsinn.torg.codex.domain.model.SpellList e -> mapper.update(e, (SpellList) entity);
            case de.paladinsinn.torg.codex.domain.model.Tag e -> mapper.update(e, (Tag) entity);
            case de.paladinsinn.torg.codex.domain.model.Threat e -> mapper.update(e, (Threat) entity);
            case de.paladinsinn.torg.codex.domain.model.Vehicle e -> mapper.update(e, (Vehicle) entity);
            default -> throw new UnsupportedOperationException("No editorial write for " + proposed.catalogArea());
        }
    }

    private static Class<?> type(CatalogArea area) {
        return entityType(area).type();
    }

    private static EntityType entityType(CatalogArea area) {
        EntityType type = ENTITY_TYPES.get(area);
        if (type == null) {
            throw new UnsupportedOperationException("No editorial revision for " + area);
        }
        return type;
    }

    /** The entity type of an area: the compiler checks that the constructor creates an instance of the class. */
    private static <T> EntityType entity(Class<T> type, Supplier<T> constructor) {
        return new EntityType(type, constructor::get);
    }

    /**
     * The JPA entity class of an area and the constructor of a new instance.
     *
     * @param type    the JPA entity class
     * @param factory the constructor of a new, empty instance of the class
     */
    private record EntityType(Class<?> type, Supplier<Object> factory) {
    }

    /** JPQL entity name of an area. */
    static String entity(CatalogArea area) {
        return type(area).getSimpleName();
    }
}
