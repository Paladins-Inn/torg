/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

/**
 * SPI that restricts the received events of a subscription further than its routing keys (ADR-003). Every bean of
 * this type is asked for every received event whose routing key matches the subscription; the event is delivered only
 * if all filters accept it. A rejected event is acknowledged and skipped, never sent to the dead letter queue.
 *
 * <p>A filter only reads the attributes. It MUST NOT throw: a filter that throws counts as a rejection.</p>
 */
@FunctionalInterface
public interface EventFilter {

    /**
     * Decides whether the event is delivered as a local Spring event.
     *
     * @param subscription the name of the subscription ({@code torg.events.subscriptions.<name>})
     * @param attributes   the attributes of the received event
     * @return {@code true} to deliver the event, {@code false} to skip it
     */
    boolean accepts(String subscription, CloudEventAttributes attributes);
}
