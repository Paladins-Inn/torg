/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port: reading arbitrations ({@link ArbitrationVisibility}, ADR-060). An arbitration that the caller may not
 * see looks exactly like a missing one. Deleted arbitrations follow ADR-007 ({@link DeletedEntries}). Arbitrations are
 * global: no request names a faction (ADR-043).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public interface ArbitrationQuery {
    /**
     * Loads one arbitration with its parties, judge, and arbitration-blocklist.
     *
     * @param id             the id of the arbitration.
     * @param includeDeleted whether a deleted arbitration is returned too.
     * @param caller         the reader.
     * @return the arbitration; empty if it does not exist, is deleted without the request, or the caller may not see
     *         it.
     * @throws OperativeAccessDeniedException if the request asks for deleted arbitrations and the caller may not see
     *                                        them.
     */
    Optional<Arbitration> findById(UUID id, boolean includeDeleted, OperativeCaller caller);

    /**
     * Pages the arbitrations that the caller may see, the newest first: {@code JUDGE} and {@code ADMIN} get every
     * arbitration, every other caller the arbitrations of which the caller is a party or which the caller started.
     *
     * @param filter  the search criteria.
     * @param request the requested page.
     * @param caller  the reader; must be signed in.
     * @return a page of the arbitrations.
     * @throws OperativeAccessDeniedException if the caller is anonymous, or asks for deleted arbitrations and may not
     *                                        see them.
     */
    Page<Arbitration> search(ArbitrationFilter filter, PageRequest request, OperativeCaller caller);

    /**
     * Tells whether {@link ArbitrationCommand#create} would accept the subject from the caller, for the buttons that
     * start an arbitration on the pages of debriefs, reports, judges, and blocklist entries.
     *
     * @param subject the subject of the new arbitration.
     * @param caller  the caller.
     * @return {@code true} if the subject exists and the caller is involved in it or holds the role {@code ORGA}.
     */
    boolean mayStart(ArbitrationSubject subject, OperativeCaller caller);
}
