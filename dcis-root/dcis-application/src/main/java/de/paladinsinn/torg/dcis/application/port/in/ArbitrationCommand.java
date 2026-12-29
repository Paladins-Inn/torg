/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Arbitration;

import java.util.UUID;

/**
 * Driving port: changing arbitrations ({@link ArbitrationVisibility}, ADR-060). Every change writes its history entry
 * in the transaction of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public interface ArbitrationCommand {
    /**
     * Starts an arbitration from a draft: name, subject, and claim. The use case derives the parties from the subject:
     * an involved caller is the claimant, and the challenged commander, judge, or other user of a blocklist entry is a
     * respondent; an orga who is not involved starts the arbitration for the affected users, who become parties with
     * the role {@code OTHER}. Id, version, timestamps, judge, judgment, and blocklist are new. The automatic assignment
     * gives the arbitration a preceding judge in the same transaction.
     *
     * @param draft        the draft of the arbitration; its parties are ignored.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Created arbitration}.
     * @param caller       the caller: a user involved in the subject, or an orga.
     * @return the created arbitration, with the assigned judge if one was free.
     * @throws OperativeAccessDeniedException       if the caller is anonymous, has no user profile, or is neither
     *                                              involved in the subject nor an orga.
     * @throws ArbitrationSubjectNotFoundException if the subject does not exist or is deleted.
     * @throws InvalidArbitrationException          if the arbitration violates the rules, or the challenged
     *                                              arbitration has no judge.
     */
    Arbitration create(Arbitration draft, String historyEntry, OperativeCaller caller);

    /**
     * Changes name, claim, and parties of an arbitration; subject, judge, judgment, and blocklist stay.
     *
     * @param id           the id of the arbitration.
     * @param changes      the changed arbitration; the last save wins.
     * @param shown        the parties and the judgment that the form showed; {@code null} if the caller sends the
     *                     complete new state.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Modified arbitration}.
     * @param caller       the caller: the preceding judge or an admin.
     * @return the changed arbitration.
     * @throws ArbitrationNotFoundException  if the arbitration does not exist, is deleted, or the caller may not see
     *                                       it.
     * @throws OperativeAccessDeniedException if the caller may not change the arbitration.
     * @throws ConcurrentChangeException      if the arbitration was concluded, or got another judgment, since the
     *                                        user opened the form.
     * @throws InvalidArbitrationException    if the arbitration violates the rules or a party is no known user
     *                                        profile.
     */
    Arbitration update(UUID id, Arbitration changes, ArbitrationShown shown, String historyEntry, OperativeCaller caller);

    /**
     * Records the judgment; the arbitration is concluded afterwards. A judgment is text only: it changes no other data
     * object. Recording it again replaces the judgment.
     *
     * @param id           the id of the arbitration.
     * @param judgment     the judgment; mandatory.
     * @param shown        the claim, the parties, and the judgment that the caller decides about. A second submit of the
     *                     same form is refused.
     * @param historyEntry the text of the history entry; {@code null} or blank for {@code Concluded arbitration}, or
     *                     {@code Modified arbitration} for a replaced judgment.
     * @param caller       the caller: the preceding judge or an admin.
     * @return the concluded arbitration.
     * @throws ArbitrationNotFoundException  if the arbitration does not exist, is deleted, or the caller may not see
     *                                       it.
     * @throws OperativeAccessDeniedException if the caller may not change the arbitration.
     * @throws ConcurrentChangeException      if the arbitration has not the claim, the parties, or the judgment that
     *                                        the caller saw.
     * @throws InvalidArbitrationException    if the judgment is missing or too long.
     */
    Arbitration conclude(UUID id, String judgment, ArbitrationShown shown, String historyEntry, OperativeCaller caller);

    /**
     * Deletes an arbitration (soft delete). Does nothing if the arbitration does not exist, is deleted already, or the
     * caller may not see it.
     *
     * @param id     the id of the arbitration.
     * @param caller the caller: an admin.
     * @throws OperativeAccessDeniedException if the caller sees the arbitration but is no admin.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * Restores a deleted arbitration; an arbitration that is not deleted stays unchanged. A restored active
     * arbitration without a judge who holds the role {@code JUDGE} gets one by the automatic assignment.
     *
     * @param id     the id of the arbitration.
     * @param caller the caller: the preceding judge or an admin.
     * @return the restored arbitration.
     * @throws ArbitrationNotFoundException  if the arbitration does not exist or the caller may not see it.
     * @throws OperativeAccessDeniedException if the caller may not restore the arbitration.
     */
    Arbitration restore(UUID id, OperativeCaller caller);

    /**
     * Makes a judge the preceding judge of an active arbitration by hand; the judge replaces a judge assigned before.
     *
     * @param id      the id of the arbitration.
     * @param judge   the id of the user profile of the judge.
     * @param expected the preceding judge that the caller saw; {@code null} for an arbitration without a judge.
     * @param caller  the caller: an admin.
     * @return the changed arbitration.
     * @throws ArbitrationNotFoundException       if the arbitration does not exist, is deleted, or the caller may not
     *                                            see it.
     * @throws OperativeAccessDeniedException      if the caller is no admin.
     * @throws ConcurrentChangeException           if another judge than the expected one presides.
     * @throws InvalidArbitrationException         if the arbitration is concluded, or the profile is no active judge.
     * @throws ArbitrationJudgeConflictException  if the judge is barred from the arbitration.
     */
    Arbitration assignJudge(UUID id, UUID judge, UUID expected, OperativeCaller caller);

    /**
     * Adds a pair of parties to the arbitration-blocklist of the arbitration; a pair that is listed already stays.
     *
     * @param id     the id of the arbitration; mandatory, because every entry belongs to an arbitration.
     * @param first  one user profile of the pair.
     * @param second the other user profile of the pair.
     * @param caller the caller: a judge or an admin.
     * @return the changed arbitration.
     * @throws ArbitrationNotFoundException  if the arbitration does not exist or is deleted.
     * @throws OperativeAccessDeniedException if the caller is neither judge nor admin.
     * @throws InvalidArbitrationException    if the arbitration is missing, or the pair does not name two different
     *                                        parties of the arbitration.
     */
    Arbitration addBlock(UUID id, UUID first, UUID second, OperativeCaller caller);

    /**
     * Removes a pair from the arbitration-blocklist of the arbitration; a pair that is not listed changes nothing.
     * Blacklists of user profiles and entries of other arbitrations stay.
     *
     * @param id     the id of the arbitration; mandatory.
     * @param first  one user profile of the pair.
     * @param second the other user profile of the pair.
     * @param caller the caller: a judge or an admin.
     * @return the changed arbitration.
     * @throws ArbitrationNotFoundException  if the arbitration does not exist or is deleted.
     * @throws OperativeAccessDeniedException if the caller is neither judge nor admin.
     * @throws InvalidArbitrationException    if the arbitration is missing.
     */
    Arbitration removeBlock(UUID id, UUID first, UUID second, OperativeCaller caller);
}
