/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

/**
 * Driven port publishing an event to every replica of the application, including the publishing one (ADR-003,
 * ADR-023, amendments 2026-12-15).
 *
 * <p>Each replica delivers a received event as a local application event, so consumers are ordinary event listeners
 * whether the event stayed in-process or travelled over the broker. Delivery may be asynchronous; consumers must be
 * idempotent.</p>
 */
public interface ClusterEventPort {

    /**
     * Publishes the event to all replicas.
     *
     * @param event event to publish, never {@code null}
     */
    void publish(ClusterEvent event);
}
