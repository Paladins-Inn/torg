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
import java.util.UUID;

/**
 * Spring Data repository of the history entries of all DCIS data objects (ADR-053).
 */
public interface HistoryEntryRepository extends JpaRepository<HistoryEntry, UUID>,
        JpaSpecificationExecutor<HistoryEntry> {
    /**
     * The only change of stored entries (ADR-053): the pseudonymization of a data object replaces creator and text of
     * the entries of the former owner. A bulk update, because the entity maps these columns as not updatable.
     *
     * @param ownerType     the kind of the data object.
     * @param ownerId       the id of the data object.
     * @param formerCreator the former namespace.
     * @param creator       the pseudonym.
     * @param data          the new text.
     * @param modified      the time of the pseudonymization.
     * @return the number of rewritten entries.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE HistoryEntry h SET h.creator = :creator, h.data = :data, h.modified = :modified"
            + " WHERE h.ownerType = :ownerType AND h.ownerId = :ownerId AND h.creator = :formerCreator")
    int pseudonymize(
            @Param("ownerType") HistoryOwnerType ownerType,
            @Param("ownerId") UUID ownerId,
            @Param("formerCreator") String formerCreator,
            @Param("creator") String creator,
            @Param("data") String data,
            @Param("modified") OffsetDateTime modified);
}
