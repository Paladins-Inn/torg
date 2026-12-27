/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

/**
 * Sends one event at once, without waiting for a transaction (ADR-003). Most applications never call it: the module
 * forwards the local Spring events of the registered types after the commit by itself. A port that must reach all
 * replicas, such as the cluster events of the Torg Codex, calls it directly.
 *
 * <ul>
 *     <li>With the broker, the event goes only to the broker. A {@code broadcast} subscription brings it back to every
 *     replica, the sending one included, as a local Spring event.</li>
 *     <li>Without the broker, the event is published as a local Spring event at once.</li>
 * </ul>
 *
 * <p>Sending is best effort: it never throws because of the broker. A failure is logged and counted, and the event is
 * lost.</p>
 */
@FunctionalInterface
public interface EventSender {

    /**
     * Sends the event.
     *
     * @param event an instance of a class with {@link CloudEventType}, never {@code null}
     */
    void send(Object event);
}
