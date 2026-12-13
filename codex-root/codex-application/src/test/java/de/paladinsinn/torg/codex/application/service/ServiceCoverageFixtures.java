/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.AreaSource;
import de.paladinsinn.torg.codex.application.service.CatalogBrowseService.RawLookupResult;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Shared deterministic fixtures of the service coverage tests: fixed identities derived from names, minimal domain
 * records and in-memory sources standing in for driven ports.
 */
final class ServiceCoverageFixtures {

    private ServiceCoverageFixtures() {
    }

    /** A stable UUID derived from a seed, so test data does not depend on random identities. */
    static UUID id(final String seed) {
        return UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8));
    }

    static Publication publication(final String codexId, final String name) {
        return new Publication(id("publication:" + codexId), codexId, name, 0, null, Set.of());
    }

    static Spell spell(final String name, final Set<String> products, final String text) {
        return new Spell(id("spell:" + name), name, null, products, null, Map.of(), null, null, null, null, text,
                null);
    }

    static Perk perk(final String name, final Set<String> products, final String group, final String prerequisites) {
        return new Perk(id("perk:" + name), name, null, products, false, Set.of(), group, prerequisites, null, null);
    }

    static PerkGroup group(final String name, final Set<String> products) {
        return new PerkGroup(id("group:" + name), name, null, products, null, null, null);
    }

    static SpellList spellList(final String name, final Set<String> products, final List<UUID> spells) {
        return new SpellList(id("list:" + name), name, null, products, Set.of(), Set.of(), spells, null, null, null,
                null);
    }

    /** A browse source over fixed entries; lookups are resolved by the given function. */
    static AreaSource source(final CatalogArea area, final List<? extends CatalogEntry> entries,
                             final Function<String, RawLookupResult> lookup) {
        return new AreaSource() {
            @Override
            public CatalogArea area() {
                return area;
            }

            @Override
            public List<? extends CatalogEntry> findAllWithUsage() {
                return entries;
            }

            @Override
            public List<? extends CatalogEntry> peekAll() {
                return entries;
            }

            @Override
            public RawLookupResult findByIdentifier(final String slugOrId) {
                return lookup.apply(slugOrId);
            }
        };
    }

    /** A browse source over fixed entries that finds nothing by identifier. */
    static AreaSource source(final CatalogArea area, final List<? extends CatalogEntry> entries) {
        return source(area, entries, ignored -> new RawLookupResult.NotFound());
    }

    /** In-memory persistence of fixed records; cosm lookups find nothing. */
    static <T extends CatalogEntry> CatalogPersistencePort<T> memory(final List<T> records) {
        return new CatalogPersistencePort<>() {
            @Override
            public List<T> findAll() {
                return records;
            }

            @Override
            public Optional<T> findById(final UUID id) {
                return records.stream().filter(record -> record.id().equals(id)).findFirst();
            }

            @Override
            public List<T> findByCosm(final String cosm) {
                return List.of();
            }
        };
    }

    /** A public reference query over fixed records. */
    static <T extends CatalogEntry> CatalogQuery<T> query(final List<T> records) {
        return new CatalogQueryService<>(memory(records));
    }

    /** The real restricted query of an area over fixed records, authorized by the given editorial permissions. */
    static <T extends ProductBoundEntry> RestrictedCatalogQuery<T> restricted(
            final EntityType type, final List<T> records, final EditorialPermissionsPort permissions) {
        return new RestrictedCatalogQueryService<>(type, memory(records), OwnedProducts::anonymous,
                (area, id, name) -> { }, new CatalogAccessPolicy(), CatalogUsageObserver.NO_OP, permissions);
    }
}
