/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: the retention of the evidences of the consents (ADR-041, data protection concept). An evidence stays as
 * long as the user profile and then for three years to the end of the calendar year, unless an admin holds it longer.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentEvidenceCommand {
    /**
     * Holds the deletion of an evidence, for example during a legal dispute, or lifts the hold. If nothing changes, the
     * state stays as it is.
     *
     * @param id     the id of the evidence.
     * @param held   whether the deletion is held from now on.
     * @param caller the caller; must be an admin.
     * @throws OperativeAccessDeniedException       if the caller is no admin.
     * @throws NewsConsentEvidenceNotFoundException if there is no such evidence.
     */
    void setHold(UUID id, boolean held, OperativeCaller caller);

    /**
     * Starts the retention of the evidences of a user profile that the purge deletes; joins the transaction of the
     * purge.
     *
     * @param profile the id of the user profile.
     * @return the number of evidences.
     */
    int startRetention(UUID profile);

    /**
     * @return the ids of the evidences whose retention is over and that no admin holds.
     */
    List<UUID> findDue();

    /**
     * Deletes an evidence whose retention is over. A hold that an admin set in the meantime wins.
     *
     * @param id the id of the evidence.
     * @return {@code true} if it was deleted.
     */
    boolean deleteDue(UUID id);
}
