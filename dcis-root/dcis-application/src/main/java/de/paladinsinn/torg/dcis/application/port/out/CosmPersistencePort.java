/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.Cosm;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Driven port: the cosms that the DCIS took over from the Torg Codex (ADR-043). */
public interface CosmPersistencePort {
    /**
     * @param id the ID of the cosm.
     * @return the cosm, also a deleted one.
     */
    Optional<Cosm> findById(UUID id);

    /**
     * @param slug the slug of the cosm.
     * @return the cosm, also a deleted one.
     */
    Optional<Cosm> findBySlug(String slug);

    /**
     * @return all cosms ordered by name, also the deleted ones.
     */
    List<Cosm> findAll();

    /**
     * @param cosm the cosm to create or to change; the slug of a stored cosm never changes.
     * @return the stored cosm.
     */
    Cosm save(Cosm cosm);
}
