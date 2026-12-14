/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: persistence of operatives.
 */
public interface OperativePersistencePort {
    /**
     * @param id the id of the operative.
     * @return the operative, if it exists.
     */
    Optional<Operative> findById(UUID id);

    /**
     * @param nameSpace the namespace of the operatives.
     * @return all operatives of the namespace.
     */
    List<Operative> findByNameSpace(String nameSpace);

    /**
     * @param nameSpace the namespace of the operatives.
     * @param request   the requested page.
     * @return a page of operatives of the namespace.
     */
    Page<Operative> findByNameSpace(String nameSpace, PageRequest request);

    /**
     * @param request the requested page.
     * @return a page of all operatives.
     */
    Page<Operative> findAll(PageRequest request);

    /**
     * @param operative the operative to create or update.
     * @return the persisted operative.
     */
    Operative save(Operative operative);

    /**
     * Deletes the operative; does nothing if it does not exist.
     *
     * @param id the id of the operative.
     */
    void deleteById(UUID id);

    /**
     * @param faction the faction (tenant) slug; always applied.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @return a page of the operatives of the faction matching the filter.
     */
    Page<Operative> search(String faction, OperativeFilter filter, PageRequest request);
}
