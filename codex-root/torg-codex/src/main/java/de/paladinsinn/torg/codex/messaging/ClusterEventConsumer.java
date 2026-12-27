/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.Message;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.Consumer;

/**
 * Transition of one release (ADR-003, rolling update): receives the cluster events that replicas of the previous
 * release send in the former format from the stream queue and republishes each as a local Spring event. Messages with
 * the CloudEvent attribute {@code ce-type} are skipped without a log entry: the {@code torg-events} subscription
 * {@code cluster-events} delivers them. Receiving only updates in-memory state through the Spring event listeners; it is
 * separated from HTTP handling.
 *
 * <p>Only classes below {@code de.paladinsinn.} that implement {@link ClusterEvent} are accepted. Unknown, foreign
 * or broken messages are logged at WARN without payload and acknowledged, so they never block the stream.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class ClusterEventConsumer implements Consumer<Message<byte[]>> {

    @NonNull
    private final JsonMapper mapper;
    @NonNull
    private final ApplicationEventPublisher publisher;

    @Override
    public void accept(final Message<byte[]> message) {
        if (message.getHeaders().containsKey(CloudEventHeaders.TYPE)) {
            return;
        }
        Class<?> type = resolve(message.getHeaders().get(ClusterEventMessaging.TYPE_HEADER));
        if (type == null) {
            return;
        }
        ClusterEvent event;
        try {
            event = (ClusterEvent) mapper.readValue(message.getPayload(), type);
        } catch (RuntimeException exception) {
            log.atWarn().addKeyValue("eventType", type.getSimpleName())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Cluster event ignored: payload cannot be read.");
            return;
        }
        try {
            publisher.publishEvent(event);
        } catch (RuntimeException exception) {
            log.atWarn().addKeyValue("eventType", type.getSimpleName())
                    .addKeyValue("error", exception.getClass().getName())
                    .log("Cluster event listener failed.");
        }
    }

    private Class<?> resolve(final Object header) {
        if (!(header instanceof CharSequence name) || name.isEmpty()) {
            log.atWarn().log("Cluster event ignored: no event type header.");
            return null;
        }
        String className = name.toString();
        if (!className.startsWith(ClusterEventMessaging.ACCEPTED_PACKAGE)) {
            log.atWarn().log("Cluster event ignored: event type outside of the accepted package.");
            return null;
        }
        Class<?> type;
        try {
            type = Class.forName(className, false, ClusterEventConsumer.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError exception) {
            log.atWarn().log("Cluster event ignored: unknown event type.");
            return null;
        }
        if (!ClusterEvent.class.isAssignableFrom(type)) {
            log.atWarn().log("Cluster event ignored: type is not a cluster event.");
            return null;
        }
        return type;
    }
}
