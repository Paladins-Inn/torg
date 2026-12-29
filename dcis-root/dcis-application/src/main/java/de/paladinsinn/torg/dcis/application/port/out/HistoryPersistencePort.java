/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Driven port: persistence of the history entries of all data objects (ADR-053).
 */
public interface HistoryPersistencePort {
    /**
     * Stores a new entry; joins the transaction of the caller if there is one. Storing the same entry again changes
     * nothing.
     *
     * @param entry the new entry.
     * @return the stored entry.
     */
    HistoryEntry append(HistoryEntry entry);

    /**
     * @param id the id of an entry.
     * @return the entry, deleted or not.
     */
    Optional<HistoryEntry> findById(UUID id);

    /**
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the id of a user profile.
     * @return every entry of the data object that the user profile created, of every type and deleted ones included.
     */
    List<HistoryEntry> findByCreator(HistoryOwnerType ownerType, UUID ownerId, UUID creator);

    /**
     * Locks user profiles against their purge until the end of the transaction, so that a purge finds the entries that
     * the transaction stores (ADR-053). A purge that already runs is waited for.
     *
     * @param profiles the ids of user profiles; not empty.
     * @return the ids of them that no longer exist.
     */
    Set<UUID> lockProfiles(Set<UUID> profiles);

    /**
     * Locks an operative against its deletion until the end of the transaction, so that the erasure finds the entries that
     * the transaction stores (ADR-041, ADR-053). A deletion that already runs is waited for.
     *
     * @param operative the id of the operative.
     * @param version   the version of the operative after the change that the entries record.
     * @return {@code true} if the operative was pseudonymized after this version.
     */
    boolean lockErasedOperative(UUID operative, Integer version);

    /**
     * Whether the history shows that a user profile is the first one that controls a data object: the profile created the
     * oldest entry, and no entry shows a former owner, such as a rewritten entry or an assignment (ADR-041).
     *
     * @param ownerType  the kind of the data object.
     * @param ownerId    the id of the data object.
     * @param controller the id of the user profile that controls the data object now.
     * @return {@code true} if nobody controlled the data object before; {@code false} if somebody did or may have.
     */
    boolean isFirstController(HistoryOwnerType ownerType, UUID ownerId, UUID controller);

    /**
     * Replaces the texts of entries (ADR-053): their creator, type, and creation time stay; joins the transaction of the
     * caller. Only an erasure of personal data calls it.
     *
     * @param entries  the ids of the entries.
     * @param data     the new text.
     * @param modified the time of the erasure.
     * @return the number of changed entries.
     */
    int replaceTexts(Collection<UUID> entries, String data, OffsetDateTime modified);

    /**
     * Pages the entries of a data object, newest first, with the names of the user profiles of their creators.
     *
     * @param ownerType      the kind of the data object.
     * @param ownerId        the id of the data object.
     * @param types          the types whose entries are all returned; may be empty.
     * @param privateCreator additionally the {@code private} entries of this creator (the id of a user profile);
     *                       {@code null} for none.
     * @param includeDeleted whether deleted entries are returned too.
     * @param request        the requested page.
     * @return a page of the matching entries.
     */
    Page<HistoryEntry> find(HistoryOwnerType ownerType, UUID ownerId, Set<HistoryType> types, UUID privateCreator,
                            boolean includeDeleted, PageRequest request);

    /**
     * Pages the entries of a data object for its controlling user who took it over from somebody else (ADR-041), newest
     * first, with the names of the user profiles of their creators. The {@code private} legal entries are returned
     * whatever their time and their creator.
     *
     * @param ownerType      the kind of the data object.
     * @param ownerId        the id of the data object.
     * @param types          the types whose entries are all returned; may be empty.
     * @param controller     the controlling user, whose own {@code private} entries are returned whatever their time.
     * @param privateSince   the {@code private} entries of everybody are returned from this time on.
     * @param includeDeleted whether deleted entries are returned too.
     * @param request        the requested page.
     * @return a page of the matching entries.
     */
    Page<HistoryEntry> findForController(HistoryOwnerType ownerType, UUID ownerId, Set<HistoryType> types,
                                         UUID controller, OffsetDateTime privateSince, boolean includeDeleted,
                                         PageRequest request);
}
