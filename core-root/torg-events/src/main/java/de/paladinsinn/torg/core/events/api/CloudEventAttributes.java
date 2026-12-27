/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * The context attributes of a received CloudEvent and the AMQP routing key it arrived with (ADR-003). Filters
 * ({@link EventFilter}) decide on these attributes before the data is read.
 *
 * @param id         the unique id of the event ({@code ce-id}); consumers use it to detect repeated deliveries
 * @param source     the sending system, for example {@code /dcis} ({@code ce-source})
 * @param type       the CloudEvent type ({@code ce-type})
 * @param subject    the id of the object of the event ({@code ce-subject}), or {@code null}
 * @param time       the time the event was sent ({@code ce-time}), or {@code null}
 * @param routingKey the AMQP routing key, or {@code null} if the transport gave none
 */
public record CloudEventAttributes(String id, String source, String type, String subject, OffsetDateTime time,
                                   String routingKey) {

    /**
     * Checks the mandatory attributes.
     *
     * @param id         the unique id of the event
     * @param source     the sending system
     * @param type       the CloudEvent type
     * @param subject    the id of the object of the event, or {@code null}
     * @param time       the time the event was sent, or {@code null}
     * @param routingKey the AMQP routing key, or {@code null}
     */
    public CloudEventAttributes {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(type, "type");
    }
}
