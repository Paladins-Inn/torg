/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading operatives.
 */
public interface OperativeQuery {
    /**
     * @param id the id of the operative.
     * @return the operative, if it exists.
     */
    Optional<Operative> findById(UUID id);

    /**
     * @param id the id of the operative.
     * @return the operative, if it exists and has not been retired.
     */
    Optional<Operative> findActiveById(UUID id);

    /**
     * @param owner the namespace (player) owning the operatives.
     * @return all operatives of the owner.
     */
    List<Operative> findByOwner(String owner);

    /**
     * @param owner   the namespace (player) owning the operatives.
     * @param request the requested page.
     * @return a page of operatives of the owner.
     */
    Page<Operative> findByOwner(String owner, PageRequest request);

    /**
     * @param request the requested page.
     * @return a page of all operatives.
     */
    Page<Operative> findAll(PageRequest request);

    /**
     * Prepares a new, not yet persisted operative (e.g. for an input form).
     *
     * @param owner the namespace (player) owning the new operative.
     * @return the new operative.
     */
    Operative newOperative(String owner);

    /**
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @return the operative; empty if it does not exist or belongs to another faction.
     */
    Optional<Operative> findById(String faction, UUID id);

    /**
     * @param faction the faction (tenant) slug.
     * @param filter  the search criteria.
     * @param request the requested page.
     * @return a page of the operatives of the faction matching the filter.
     */
    Page<Operative> search(String faction, OperativeFilter filter, PageRequest request);

    /**
     * Prepares a new, not yet persisted operative of a faction.
     *
     * @param faction the faction (tenant) slug.
     * @param owner   the namespace (player) owning the new operative.
     * @return the new operative.
     */
    Operative newOperative(String faction, String owner);
}
