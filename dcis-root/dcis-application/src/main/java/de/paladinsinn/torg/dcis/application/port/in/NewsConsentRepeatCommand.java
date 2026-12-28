/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Driving port: sends the event of a changed consent again (ADR-041). An event may get lost, because the DCIS sends its
 * events without an outbox (ADR-003). Several replicas may run it at the same time: only one of them sends a
 * repetition.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentRepeatCommand {
    /**
     * @return the ids of the operatives with a due repetition.
     */
    List<UUID> findDue();

    /**
     * Sends the present state of the operative again and plans the next repetition. The event carries the version of
     * the operative, so a receiver recognises an outdated one.
     *
     * @param operative the id of the operative.
     * @return {@code false} if no repetition is due, for example because another replica was faster.
     */
    boolean repeat(UUID operative);

    /**
     * Plans the repetitions for every operative with a consent, for example after the first start of Core Earth News,
     * which never received the former events. A second call starts the plans again. It writes no history, because no
     * consent changes.
     *
     * @param caller the caller; must be an admin.
     * @return the number of operatives with a consent.
     * @throws OperativeAccessDeniedException if the caller is no admin.
     */
    int repeatAll(OperativeCaller caller);
}
