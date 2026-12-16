/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.data.model.EntryTag;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tag assignments of catalog entries (ADR-035), read for readers and editors and replaced by the editorial writer
 * within the save transaction of the entry.
 */
@Repository
@RequiredArgsConstructor
public class JpaEntryTagAdapter implements EntryTagPort {
    private final EntityManager entities;

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Set<UUID>> tagsOf(CatalogArea area, Collection<UUID> entries) {
        if (entries.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Set<UUID>> tags = new LinkedHashMap<>();
        // Identifiers only: no assignment becomes managed, so a later replacement in the same context cannot clash.
        entities.createQuery("SELECT t.entryId, t.tagId FROM EntryTag t WHERE t.entryArea = :area"
                        + " AND t.entryId IN :entries ORDER BY t.entryId, t.tagId", Object[].class)
                .setParameter("area", area.name()).setParameter("entries", entries).getResultList()
                .forEach(row -> tags.computeIfAbsent((UUID) row[0], key -> new LinkedHashSet<>()).add((UUID) row[1]));
        return tags;
    }

    /**
     * Replaces all tags of an entry; must run inside the caller's transaction.
     *
     * @param area the entry's catalog area
     * @param entry the entry UUID
     * @param tags the complete new assignment
     */
    void replace(CatalogArea area, UUID entry, Set<UUID> tags) {
        entities.createQuery("SELECT t FROM EntryTag t WHERE t.entryArea = :area AND t.entryId = :entry",
                        EntryTag.class).setParameter("area", area.name()).setParameter("entry", entry).getResultList()
                .forEach(entities::remove);
        entities.flush();
        tags.forEach(tag -> entities.persist(new EntryTag(entry, tag, area.name())));
    }
}
