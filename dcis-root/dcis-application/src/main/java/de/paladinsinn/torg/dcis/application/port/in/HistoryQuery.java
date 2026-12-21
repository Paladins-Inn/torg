/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;

import java.util.Set;

/**
 * Driving port: reading the history of a data object (ADR-053).
 */
public interface HistoryQuery {
    /**
     * Pages the entries the caller may read, newest first.
     *
     * <ul>
     *     <li>{@code public}: everyone who may see the data object.</li>
     *     <li>{@code private}: {@code ADMIN}, {@code JUDGE}, {@code ORGA}, the creator of the entry, and the user who
     *     controls the data object.</li>
     *     <li>{@code secret}: {@code ADMIN}, {@code JUDGE}, and {@code ORGA}.</li>
     * </ul>
     *
     * <p>Deleted entries are hidden unless the request asks for them; only {@code ADMIN}, {@code JUDGE}, and
     * {@code ORGA} may ask (ADR-007, {@link DeletedEntries}).</p>
     *
     * @param owner          the data object; the caller must be allowed to see it.
     * @param type           only entries of this type; {@code null} for all types.
     * @param includeDeleted whether deleted entries are listed too.
     * @param request        the requested page.
     * @param caller         the reader.
     * @return a page of the entries the caller may read.
     * @throws OperativeAccessDeniedException if the request asks for deleted entries and the caller may not see them.
     */
    Page<HistoryEntry> history(HistoryOwner owner, HistoryType type, boolean includeDeleted, PageRequest request,
                               OperativeCaller caller);

    /**
     * @param caller the user.
     * @return the types of manual entries the caller may add, in the order of {@link HistoryType}; empty if the
     *         caller may add none.
     */
    Set<HistoryType> allowedTypes(OperativeCaller caller);

    /**
     * @param ownerType the kind of the data object.
     * @param action    the use case.
     * @return the default text of the entry in the language of the request, for example {@code Modified operative}.
     */
    String defaultText(HistoryOwnerType ownerType, HistoryAction action);
}
