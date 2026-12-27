/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

/**
 * How the replicas of an application share the events of a subscription (ADR-003).
 */
public enum DeliveryMode {
    /**
     * One quorum queue per consuming application; its replicas compete, so each event reaches one replica. For events
     * between systems. A failed event is rejected without requeue, so the broker dead-letters it.
     */
    GROUP,
    /**
     * One stream queue; every replica reads every event from its own offset. For state that every replica must see,
     * such as the cluster events of the Torg Codex. A stream queue cannot dead-letter: a failed event is logged and
     * acknowledged.
     */
    BROADCAST
}
