/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EditorialReferenceLookup;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Resolves the targets of newly authored Codex markup and of editorial references with the reader's canonical
 * slug rules, including persisted stable slug seeds, reading only identities, seeds and names.
 */
@Repository
@RequiredArgsConstructor
public class JpaEditorialReferenceAdapter implements EditorialReferenceLookup {
    private final EntityManager entities;

    @Override
    @Transactional(readOnly = true)
    public Set<String> knownPublications(Set<String> codexIds) {
        if (codexIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(entities.createQuery("SELECT p.codexId FROM Publication p WHERE p.codexId IN :ids", String.class)
                .setParameter("ids", codexIds).getResultList());
    }

    @Override
    @Transactional(readOnly = true)
    // java:S2077: the JPQL names only an entity from a switch over the enum CatalogArea and a fixed column
    // expression; every value is a bound parameter. No caller input reaches the query text.
    @SuppressWarnings("java:S2077")
    public Set<String> resolvableReferences(EntityType type, Set<String> identifiers) {
        if (identifiers.isEmpty()) {
            return Set.of();
        }
        String entity = entity(CatalogArea.fromEntityType(type));
        String base = type == EntityType.COSM || type == EntityType.FACTION ? "e.slug" : "COALESCE(e.slugSeed, e.name)";
        List<Object[]> rows = entities.createQuery("SELECT e.id, " + base + " FROM " + entity + " e", Object[].class)
                .getResultList();
        Set<String> known = new HashSet<>(CatalogSlugs.resolveCanonicalSlugs(rows, row -> (UUID) row[0],
                row -> (String) row[1]).values());
        rows.forEach(row -> known.add(row[0].toString()));
        return identifiers.stream().filter(known::contains).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    // java:S2077: the JPQL names only an entity from a switch over the enum CatalogArea; every value is a bound
    // parameter. No caller input reaches the query text.
    @SuppressWarnings("java:S2077")
    public Set<UUID> existing(CatalogArea area, Set<UUID> ids) {
        if (ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(entities.createQuery("SELECT e.id FROM " + entity(area) + " e WHERE e.id IN :ids", UUID.class)
                .setParameter("ids", ids).getResultList());
    }

    private static String entity(CatalogArea area) {
        return switch (area) {
            case PERK_GROUP -> "PerkGroup";
            case SPELL_LIST -> "SpellList";
            case MIRACLE_LIST -> "MiracleList";
            case POWER_LIST -> "PowerList";
            default -> area.name().charAt(0) + area.name().substring(1).toLowerCase(java.util.Locale.ROOT);
        };
    }
}
