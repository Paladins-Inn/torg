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
 * use it ({@link DecisionPointVisibility}). Every change writes its history entry after the commit of the change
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
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created world history}.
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
     * @param changes      the changed decision point; the last save wins.
     * @param shown        what the form showed; {@code null} if the caller sends the complete new state.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Modified world history}.
     * @param caller       the caller.
     * @return the changed decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws DecisionPointNotFoundException if the decision point does not exist or is deleted.
     * @throws ConcurrentChangeException      if the decision point was rated since the user opened the form, or
     *                                        if somebody else saves it at the same moment.
     * @throws InvalidDecisionPointException  if the decision point violates the rules or names an unknown faction.
     */
    DecisionPoint update(UUID id, DecisionPoint changes, DecisionPointShown shown, String historyEntry, OperativeCaller caller);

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
     * @param expectedXp      the XP per faction of the present rating that the caller saw; empty or {@code null} for a
     *                        decision point without a rating. A second submit of the same form is refused.
     * @param expectedLongText the long text that the caller read; the rating publishes it. Another stored text, or
     *                        {@code null}, refuses the rating.
     * @param historyEntry    the text of the history entry of the decision point; {@code null} or blank for
     *                        {@code Rated world history} or {@code Changed the rating of world history}.
     * @param caller          the caller.
     * @return the rated decision point.
     * @throws OperativeAccessDeniedException if the caller is neither {@code ORGA} nor {@code ADMIN}.
     * @throws DecisionPointNotFoundException if the decision point does not exist or is deleted.
     * @throws LongTextChangedException       if the stored long text is not the one that the caller read.
     * @throws ConcurrentChangeException      if the present rating is not the one that the caller saw, or if
     *                                        somebody else changes the decision point or an XP account at the same
     *                                        moment.
     * @throws InvalidDecisionPointException  if the rating violates the rules, for example before the target time.
     */
    DecisionPoint rate(UUID id, Map<String, Integer> xp, Map<String, Integer> expectedXp, String expectedLongText, String historyEntry,
                       OperativeCaller caller);
}
