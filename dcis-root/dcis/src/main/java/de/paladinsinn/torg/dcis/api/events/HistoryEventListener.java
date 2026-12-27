/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.dcis.application.service.HistoryRecorder;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;

/**
 * Hands every domain event with history to the central {@link HistoryRecorder} (ADR-053). The listener is synchronous:
 * no {@code @Async} and no {@code @TransactionalEventListener}, so it runs in the thread and the transaction of the use
 * case. A failure to write an entry rolls the change back, and the history has no gaps.
 *
 * @author klenkes74
 * @since 4.1.0
 */
@RequiredArgsConstructor
public class HistoryEventListener {
    @NonNull
    private final HistoryRecorder recorder;

    /**
     * @param event the domain event of a use case.
     */
    @EventListener
    public void on(final HistoryEvent event) {
        recorder.record(event);
    }
}
