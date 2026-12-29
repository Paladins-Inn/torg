/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.FactionXp;

/**
 * Driving port: setting the XP balance of a faction directly (ADR-062). {@code JUDGE}, {@code ORGA}, and {@code ADMIN}
 * use it; the change writes a {@code public} history entry of the faction in its transaction (ADR-053).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface FactionXpCommand {
    /**
     * @param faction         the faction slug.
     * @param balance         the new balance, from {@code 0} to {@link FactionXp#MAX_BALANCE}.
     * @param expectedBalance the balance that the caller saw. Another stored balance, or none, refuses the change, so a
     *                        second submit of the same form books nothing.
     * @param historyEntry    the text of the history entry; {@code null} or blank for {@code Changed XP from <old> to
     *                        <new>}.
     * @param caller          the caller.
     * @return the changed account.
     * @throws OperativeAccessDeniedException if the caller is neither {@code JUDGE}, {@code ORGA}, nor {@code ADMIN}.
     * @throws FactionNotFoundException       if the faction does not exist or is deleted.
     * @throws ConcurrentChangeException      if the balance is not the expected one, or if somebody else books at
     *                                        the same moment.
     * @throws InvalidDecisionPointException  if the balance is out of range or the history entry is too long.
     */
    FactionXp change(String faction, int balance, Integer expectedBalance, String historyEntry,
                     OperativeCaller caller);
}
