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
     * @param owner the id of the user profile that owns the operatives.
     * @return all operatives of the owner.
     */
    List<Operative> findByOwner(UUID owner);

    /**
     * @param owner   the id of the user profile that owns the operatives.
     * @param request the requested page.
     * @return a page of operatives of the owner.
     */
    Page<Operative> findByOwner(UUID owner, PageRequest request);

    /**
     * @param faction the faction (tenant) slug.
     * @param owner   the id of the user profile that owns the operatives.
     * @param request the requested page.
     * @return a page of the operatives of the owner in the faction, sorted by name; retired operatives are not listed.
     */
    Page<Operative> findByOwner(String faction, UUID owner, PageRequest request);

    /**
     * @param request the requested page.
     * @return a page of all operatives.
     */
    Page<Operative> findAll(PageRequest request);

    /**
     * Prepares a new, not yet persisted operative (e.g. for an input form).
     *
     * @param owner the id of the user profile that owns the new operative.
     * @return the new operative.
     */
    Operative newOperative(UUID owner);

    /**
     * @param faction the faction (tenant) slug.
     * @param id      the id of the operative.
     * @return the operative; empty if it does not exist or belongs to another faction.
     */
    Optional<Operative> findById(String faction, UUID id);

    /**
     * Loads one operative by its id; the stored operative determines the faction (tenant, ADR-043). A request may
     * name a faction: then an operative of another faction looks exactly like a missing one.
     *
     * @param id               the id of the operative.
     * @param requestedFaction the faction (tenant) slug named by the request; {@code null} if the request names none.
     * @return the operative; empty if it does not exist, its faction is not a known faction, or the request
     *         names another faction.
     */
    Optional<Operative> findByIdForRequest(UUID id, String requestedFaction);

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
     * @param owner   the id of the user profile that owns the new operative.
     * @return the new operative.
     */
    Operative newOperative(String faction, UUID owner);
}
