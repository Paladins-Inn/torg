/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the history entries of all DCIS data objects (ADR-053).
 */
public interface HistoryEntryRepository extends JpaRepository<HistoryEntry, UUID>,
        JpaSpecificationExecutor<HistoryEntry> {
    /**
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @param creator   the id of a user profile.
     * @return the entries of the data object that the user profile created, deleted ones included.
     */
    List<HistoryEntry> findByOwnerTypeAndOwnerIdAndCreator(HistoryOwnerType ownerType, UUID ownerId, UUID creator);

    /**
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @return the oldest entry of the data object.
     */
    Optional<HistoryEntry> findFirstByOwnerTypeAndOwnerIdOrderByCreatedAscIdAsc(HistoryOwnerType ownerType,
                                                                               UUID ownerId);

    /**
     * Counts the entries that show a former owner of an operative (ADR-041): entries rewritten when an owner left it, and
     * entries of an assignment. Users cannot write them, because such an entry has no creator. The migration
     * {@code 2026-12-27-202-migrate} uses the same rule.
     *
     * @param ownerType the kind of the data object.
     * @param ownerId   the id of the data object.
     * @return the number of these entries.
     */
    @Query("SELECT COUNT(h) FROM HistoryEntry h WHERE h.ownerType = :ownerType AND h.ownerId = :ownerId"
            + " AND h.creator IS NULL AND (h.data = 'Removed by pseudonymization'"
            + " OR h.data LIKE 'Changed owner: from %')")
    long countSignsOfAFormerOwner(@Param("ownerType") HistoryOwnerType ownerType, @Param("ownerId") UUID ownerId);

    /**
     * Replaces the texts of entries at the deletion of an operative (ADR-041, ADR-053). A bulk update, because the entity
     * maps these columns as not updatable.
     *
     * @param ids      the ids of the entries.
     * @param data     the new text.
     * @param modified the time of the erasure.
     * @return the number of changed entries.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE HistoryEntry h SET h.data = :data, h.modified = :modified WHERE h.id IN :ids")
    int replaceTexts(@Param("ids") Collection<UUID> ids, @Param("data") String data,
                     @Param("modified") OffsetDateTime modified);

    /**
     * Locks user profiles against their deletion until the end of the transaction, in the order of their ids.
     *
     * @param ids the ids of user profiles; not empty.
     * @return the ids of the profiles that exist.
     */
    @Query(value = "SELECT p.id FROM torg_user_profile p WHERE p.id IN (:ids) ORDER BY p.id FOR KEY SHARE",
            nativeQuery = true)
    List<UUID> lockProfiles(@Param("ids") Collection<UUID> ids);

    /**
     * Locks an operative against every change until the end of the transaction and tells whether it was erased. The condition
     * is {@code Operative#isPseudonymized} of the domain. It stands in the result and not behind {@code WHERE}: PostgreSQL
     * then locks the row in every case and evaluates the condition on the row as it is after a running change.
     *
     * @param id      the id of the operative.
     * @param version the version of the operative that is known.
     * @return {@code true} if the operative has another version and is pseudonymized; empty for an unknown operative.
     */
    @Query(value = "SELECT version <> :version AND description IS NULL AND portrait_url IS NULL"
            + " AND name = 'pseudonym-' || replace(CAST(id AS text), '-', '')"
            + " FROM dcis_operative WHERE id = :id FOR SHARE", nativeQuery = true)
    Optional<Boolean> lockErasedOperative(@Param("id") UUID id, @Param("version") int version);
}
