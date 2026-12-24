/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationAssignmentCommand;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;

/**
 * Listens to the domain events of the judge assignment (ADR-060) and calls the automatic assignment synchronously, in
 * the transaction of the use case that published the event: the creation or restoration of an arbitration asks for a
 * judge, and a judge who resigns or loses the role {@code JUDGE} is released from the active arbitrations (ADR-056).
 *
 * <p>The listener finds the use case through an {@link ObjectProvider}, so the events of the user profiles work also
 * while no arbitration use case is wired; such an event changes no arbitration and is logged.</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationEventListener {
    @NonNull
    private final ObjectProvider<ArbitrationAssignmentCommand> assignment;

    /**
     * @param event the arbitration that needs a judge, and the judge who must not get it.
     */
    @EventListener
    public void onJudgeNeeded(final ArbitrationJudgeNeeded event) {
        ArbitrationAssignmentCommand command = assignment.getIfAvailable();
        if (command == null) {
            log.warn("No judge assigned: the arbitration use cases are not wired. arbitration={}", event.arbitration());
            return;
        }
        command.assignAutomatically(event.arbitration(), event.excludedJudge());
    }

    /**
     * @param event the user profile that lost the role {@code JUDGE}.
     */
    @EventListener
    public void onJudgeRoleLost(final JudgeRoleLost event) {
        ArbitrationAssignmentCommand command = assignment.getIfAvailable();
        if (command == null) {
            log.warn("Former judge not released: the arbitration use cases are not wired. profile={}", event.judge());
            return;
        }
        command.releaseJudge(event.judge());
    }
}
