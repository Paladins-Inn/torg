/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

/**
 * Sends cluster events to the exchange {@code torg-codex.events} through Spring Cloud Stream (ADR-003).
 * Every replica, this one included, receives the event from the stream queue and republishes it as a
 * local Spring event. The payload is never logged: it may carry customer ids.
 *
 * <p>A broker failure must not break the caller (a sync worker); it is logged as a data anomaly and the event is
 * lost. State events are repeated by the heartbeat.</p>
 *
 * <p><b>Not wired any more</b> since the move of the cluster events to {@code torg-events} (ADR-003). The class is
 * removed with the transition code of the former format in the next release; its test goes with it after approval.</p>
 */
@Slf4j
@Deprecated(forRemoval = true)
public class StreamClusterEventPublisher implements ClusterEventPort {

    private final StreamBridge streamBridge;
    private final JsonMapper mapper;
    private final String routingKeyPrefix;

    /**
     * Creates the publisher.
     *
     * @param streamBridge Spring Cloud Stream bridge
     * @param mapper       the application's JSON mapper
     * @param properties   broker names, provide the routing key prefix
     */
    // Explicit constructor: the routing key prefix is derived from the properties, and the tests pin the null checks.
    public StreamClusterEventPublisher(final StreamBridge streamBridge, final JsonMapper mapper,
                                       final ClusterEventMessagingProperties properties) {
        this.streamBridge = Objects.requireNonNull(streamBridge, "streamBridge");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.routingKeyPrefix = Objects.requireNonNull(properties, "properties").routingKeyPrefix();
    }

    @Override
    public void publish(final ClusterEvent event) {
        Objects.requireNonNull(event, "event");
        Class<?> type = event.getClass();
        try {
            Message<byte[]> message = MessageBuilder.withPayload(mapper.writeValueAsBytes(event))
                    .setHeader(ClusterEventMessaging.TYPE_HEADER, type.getName())
                    .setHeader(ClusterEventMessaging.ROUTING_KEY_HEADER,
                            routingKeyPrefix + type.getSimpleName())
                    .setHeader("contentType", MimeTypeUtils.APPLICATION_JSON_VALUE)
                    .build();
            if (streamBridge.send(ClusterEventMessaging.OUTPUT_BINDING, message)) {
                log.atDebug().addKeyValue("eventType", type.getSimpleName()).log("Cluster event sent.");
            } else {
                log.atWarn().addKeyValue("eventType", type.getSimpleName()).log("Cluster event was not sent.");
            }
        } catch (RuntimeException exception) {
            log.atWarn().addKeyValue("eventType", type.getSimpleName())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Cluster event could not be sent.");
        }
    }
}
