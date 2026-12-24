/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;

import java.util.Map;
import java.util.UUID;

/**
 * Driving port: changing and rating decision points of the campaign (ADR-062). Only {@code ORGA} and {@code ADMIN}
 * use it ({@link DecisionPointVisibility}). Every change writes its history entry in the transaction of the change
 * (ADR-053); a rating also books the XP of the factions in the same transaction.
 *
 * @author klenkes74
 * @since 2.1.1
 */
public interface DecisionPointCommand {
    /**
     * Creates a decision point from a draft; id, version, and timestamps are new, the rating is empty.
     *
     * @param point        the draft of the decision point.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created decision point}.
     * @param caller       the caller.
     * @return the created decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws InvalidDecisionPointException  if the decision point violates the rules or names an unknown faction.
     */
    DecisionPoint create(DecisionPoint point, String historyEntry, OperativeCaller caller);

    /**
     * Changes the details of a decision point: name, short description, long text, image, time window, and factions.
     * The factions of a rated decision point stay.
     *
     * @param id           the id of the decision point.
     * @param changes      the changed decision point; its version is the version the user opened ({@code null} skips
     *                     the check).
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Modified decision point}.
     * @param caller       the caller.
     * @return the changed decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws DecisionPointNotFoundException if the decision point does not exist or is deleted.
     * @throws ConcurrentChangeException      if the decision point has changed since the user opened it.
     * @throws InvalidDecisionPointException  if the decision point violates the rules or names an unknown faction.
     */
    DecisionPoint update(UUID id, DecisionPoint changes, String historyEntry, OperativeCaller caller);

    /**
     * Deletes a decision point (soft delete); its rating and the XP of the factions stay, and it can be restored. Does
     * nothing if the decision point does not exist or is deleted already.
     *
     * @param id     the id of the decision point.
     * @param caller the caller.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * Restores a deleted decision point; an active decision point stays unchanged.
     *
     * @param id     the id of the decision point.
     * @param caller the caller.
     * @return the restored decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws DecisionPointNotFoundException if the decision point does not exist.
     */
    DecisionPoint restore(UUID id, OperativeCaller caller);

    /**
     * Rates a decision point or changes its rating. The first rating needs the state {@code due} and adds the XP to the
     * XP accounts of the factions; a new rating books the difference to the previous rating. Each booking writes a
     * {@code public} history entry of the faction. The decision point stores the XP and the balance after the booking
     * per faction.
     *
     * @param id              the id of the decision point.
     * @param xp              the XP per faction slug, for every faction of the decision point.
     * @param expectedVersion the version of the decision point the user opened; {@code null} skips the check.
     * @param historyEntry    the text of the history entry of the decision point; {@code null} or blank for
     *                        {@code Rated decision point} or {@code Changed the rating of decision point}.
     * @param caller          the caller.
     * @return the rated decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws DecisionPointNotFoundException if the decision point does not exist or is deleted.
     * @throws ConcurrentChangeException      if the decision point or an XP account has changed meanwhile.
     * @throws InvalidDecisionPointException  if the rating violates the rules, for example before the target time.
     */
    DecisionPoint rate(UUID id, Map<String, Integer> xp, Integer expectedVersion, String historyEntry,
                       OperativeCaller caller);
}
