/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Operative;

/**
 * Driving port: changing operatives.
 */
public interface OperativeCommand {
    /**
     * Saves an operative.
     *
     * <p>Only the owner (checked against the submitted and the stored operative) or a privileged caller (ORGA,
     * ADMIN) may save an operative. Players may only change the
     * name of an existing operative; new operatives of players start without XP, money, history and notes.</p>
     *
     * @param operative the operative to save.
     * @param caller    the caller saving the operative.
     * @return the saved operative.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     * @throws InvalidOperativeException      if the operative violates the naming rules.
     */
    Operative save(Operative operative, OperativeCaller caller);

    /**
     * Retires the stored state of an operative and persists the retirement.
     *
     * @param operative the operative to retire.
     * @param caller    the caller retiring the operative; must own it or be privileged.
     * @return the retired operative.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    Operative retire(Operative operative, OperativeCaller caller);

    /**
     * Deletes an operative; does nothing if it does not exist.
     *
     * @param operative the operative to delete.
     * @param caller    the caller deleting the operative; must own it or be privileged.
     * @throws OperativeAccessDeniedException if the caller may not change the operative.
     */
    void delete(Operative operative, OperativeCaller caller);
}
