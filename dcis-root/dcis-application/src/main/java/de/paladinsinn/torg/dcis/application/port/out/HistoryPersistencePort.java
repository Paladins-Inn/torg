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

import java.util.Set;
import java.util.UUID;

/**
 * Driven port: persistence of the history entries of all data objects (ADR-053).
 */
public interface HistoryPersistencePort {
    /**
     * Stores a new entry; joins the transaction of the caller if there is one.
     *
     * @param entry the new entry.
     * @return the stored entry.
     */
    HistoryEntry append(HistoryEntry entry);

    /**
     * Rewrites the entries of the former owner of a pseudonymized data object (ADR-053): they lose their creator and
     * get a neutral text; joins the transaction of the pseudonymization.
     *
     * @param pseudonymization the object, the former owner, and the new text and time.
     * @return the number of rewritten entries.
     */
    int pseudonymize(HistoryPseudonymization pseudonymization);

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
}
