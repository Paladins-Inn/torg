/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.Message;

import java.util.Objects;

/**
 * Sends events as CloudEvents to the exchange of the application through Spring Cloud Stream (ADR-003). Sending is
 * best effort: a failure never reaches the caller. It is logged at {@code WARN} without the data, counted in the
 * metric {@value #METRIC} with the outcome {@code failed} or {@code not-sent}, and the event is lost.
 *
 * <p>The sender runs in the thread of the caller and starts no worker, so no security context is handed over. The
 * data carries no context either: only the event object.</p>
 */
@Slf4j
public class BrokerEventSender implements EventSender {
    /**
     * Counter of sent events, tags {@code type} (the registered CloudEvent type or {@value #UNKNOWN}) and
     * {@code outcome} ({@code sent}, {@code not-sent}, {@code failed}).
     */
    public static final String METRIC = "torg.events.published";
    /** The type tag of an event whose class is not registered. */
    public static final String UNKNOWN = "unknown";
    /** The output binding that {@code StreamBridge} sends to. */
    public static final String OUTPUT_BINDING = "torgEvents-out";

    private final StreamBridge streamBridge;
    private final CloudEventMapper mapper;
    private final MeterRegistry meters;

    /**
     * Creates the sender.
     *
     * @param streamBridge the Spring Cloud Stream bridge
     * @param mapper       the CloudEvent mapper
     * @param meters       the meter registry
     */
    public BrokerEventSender(final StreamBridge streamBridge, final CloudEventMapper mapper,
                             final MeterRegistry meters) {
        this.streamBridge = Objects.requireNonNull(streamBridge, "streamBridge");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.meters = Objects.requireNonNull(meters, "meters");
    }

    @Override
    public void send(final Object event) {
        Objects.requireNonNull(event, "event");
        String type = UNKNOWN;
        try {
            Message<byte[]> message = mapper.toMessage(event);
            type = String.valueOf(message.getHeaders().get(CloudEventHeaders.TYPE));
            String id = String.valueOf(message.getHeaders().get(CloudEventHeaders.ID));
            if (streamBridge.send(OUTPUT_BINDING, message)) {
                count(type, "sent");
                log.atDebug().addKeyValue("eventType", type).addKeyValue("eventId", id).log("Event sent.");
            } else {
                count(type, "not-sent");
                log.atWarn().addKeyValue("eventType", type).addKeyValue("eventId", id).log("Event was not sent.");
            }
        } catch (RuntimeException exception) {
            count(type, "failed");
            log.atWarn().addKeyValue("eventType", type).addKeyValue("eventClass", event.getClass().getName())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Event could not be sent.");
        }
    }

    private void count(final String type, final String outcome) {
        meters.counter(METRIC, "type", type, "outcome", outcome).increment();
    }
}
