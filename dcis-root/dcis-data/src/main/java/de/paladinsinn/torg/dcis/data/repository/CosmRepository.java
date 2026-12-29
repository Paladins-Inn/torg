/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Cosm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Repository of the cosms (ADR-043). */
public interface CosmRepository extends JpaRepository<Cosm, UUID> {
    /**
     * @param slug the slug.
     * @return the cosm, also a deleted one.
     */
    Optional<Cosm> findBySlug(String slug);
}
