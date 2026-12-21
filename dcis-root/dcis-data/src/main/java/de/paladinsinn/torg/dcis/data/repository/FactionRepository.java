/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Faction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the factions (ADR-043).
 */
public interface FactionRepository extends JpaRepository<Faction, UUID> {
    /**
     * @param slug the slug.
     * @return the faction with the slug, deleted ones included.
     */
    Optional<Faction> findBySlug(String slug);

    /**
     * @param slug the slug.
     * @return {@code true} if a faction, deleted ones included, has the slug.
     */
    boolean existsBySlug(String slug);

    /**
     * @param sort the order.
     * @return all factions that are not deleted.
     */
    List<Faction> findByDeletedIsNull(Sort sort);

    /**
     * @param pageable the requested page and its order.
     * @return a page of the factions that are not deleted.
     */
    Page<Faction> findByDeletedIsNull(Pageable pageable);
}
