/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.Collection;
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
     * @param ids the ids of the operatives.
     * @return the operatives with these ids, retired ones included, in no particular order.
     */
    List<Operative> findByIds(Collection<UUID> ids);

    /**
     * @param owner the id of the user profile that owns the operatives.
     * @return all operatives of the owner.
     */
    List<Operative> findByOwner(UUID owner);

    /**
     * @param owner   the id of the user profile that owns the operatives.
     * @param request   the requested page.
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
     * Tells whether the owner has an operative with exactly this name. The comparison is the one of the unique
     * constraint of the database: case sensitive and without trimming. Retired operatives count.
     *
     * @param owner the id of the user profile that owns the operatives.
     * @param name  the name.
     * @param self  the id of the operative that is checked and does not conflict with itself; may be {@code null}.
     * @return {@code true} if another operative of the owner has this name.
     */
    boolean existsByOwnerAndName(UUID owner, String name, UUID self);

    /**
     * @param operative the operative to create or update.
     * @return the persisted operative.
     * @throws de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException if the owner has another
     *         operative with this name (race with a concurrent change; the use case checks before).
     */
    Operative save(Operative operative);

    /**
     * Stores the operative and its history entry in one transaction: both are stored, or neither (ADR-053).
     *
     * @param operative the operative to create or update.
     * @param entry     the history entry of the change.
     * @return the persisted operative.
     */
    Operative save(Operative operative, HistoryEntry entry);

    /**
     * Stores a pseudonymized operative in one transaction with the rewrite of the history entries of its former owner
     * and the entry of the pseudonymization: all of it is stored, or nothing (ADR-041, ADR-053).
     *
     * @param operative        the pseudonymized operative.
     * @param entry            the history entry of the pseudonymization.
     * @param pseudonymization the rewrite of the entries of the former owner.
     * @return the persisted operative.
     */
    Operative pseudonymize(Operative operative, HistoryEntry entry, HistoryPseudonymization pseudonymization);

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
