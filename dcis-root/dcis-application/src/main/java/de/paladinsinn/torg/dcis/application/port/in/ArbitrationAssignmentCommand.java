/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Optional;
import java.util.UUID;

/**
 * Driving port of the system: the automatic assignment of the preceding judge (ADR-060). The adapter of the module
 * {@code dcis} calls it from the listeners of the domain events {@code ArbitrationJudgeNeeded} and
 * {@code JudgeRoleLost}, synchronously in the transaction of the use case that published the event. The history
 * entries of these changes have no creator: they belong to the organisation (ADR-053).
 *
 * @author klenkes74
 * @since 2.2.0
 */
public interface ArbitrationAssignmentCommand {
    /**
     * Assigns the judge who has gone longest without an assignment and has no conflict with the parties. An
     * arbitration that is missing, deleted, concluded, or presided by another judge than the excluded one stays
     * unchanged. Without a free judge, the arbitration has no judge, and its history records an error message.
     *
     * @param arbitration   the id of the arbitration.
     * @param excludedJudge the id of the user profile of a judge who must not get the case; {@code null} for none.
     * @return the assigned judge; empty if the arbitration needs no judge or no judge is free.
     */
    Optional<UUID> assignAutomatically(UUID arbitration, UUID excludedJudge);

    /**
     * Removes a former judge from every active arbitration that the judge presides over, and asks for a new judge for
     * each of them, with the former judge excluded.
     *
     * @param judge the id of the user profile of the former judge.
     * @return the number of arbitrations that lost the judge.
     */
    int releaseJudge(UUID judge);
}
