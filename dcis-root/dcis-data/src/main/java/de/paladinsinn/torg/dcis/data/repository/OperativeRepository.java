/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Operative;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the operatives.
 */
public interface OperativeRepository extends JpaRepository<Operative, UUID>, JpaSpecificationExecutor<Operative> {
    /**
     * @param nameSpace the namespace (owning player).
     * @return all operatives of the namespace.
     */
    List<Operative> findByNameSpace(String nameSpace);

    /**
     * @param nameSpace the namespace (owning player).
     * @param pageable  the requested page.
     * @return a page of operatives of the namespace.
     */
    Page<Operative> findByNameSpace(String nameSpace, Pageable pageable);

    /**
     * @param factionSlug the slug of the faction.
     * @return the number of operatives of the faction that are not retired.
     */
    long countByFactionSlugAndDeletedIsNull(String factionSlug);
}
