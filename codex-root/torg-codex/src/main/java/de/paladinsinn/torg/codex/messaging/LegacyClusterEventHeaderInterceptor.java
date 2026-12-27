/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import de.paladinsinn.torg.core.events.registry.EventTypeDescriptor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;

import java.util.Optional;

/**
 * Transition of one release (ADR-003, rolling update): adds the header {@code clusterEventType} of the former adapter
 * to every cluster event that {@code torg-events} sends, so replicas of the previous release still read the events of
 * the new ones. The header carries the class name of the wrapped cluster event; the data is already the JSON of that
 * class. Messages of other types pass unchanged.
 */
@RequiredArgsConstructor
public class LegacyClusterEventHeaderInterceptor implements ChannelInterceptor {

    @NonNull
    private final CloudEventTypeRegistry registry;

    @Override
    public Message<?> preSend(final Message<?> message, final MessageChannel channel) {
        Object type = message.getHeaders().get(CloudEventHeaders.TYPE);
        Optional<Class<?>> eventClass = type instanceof String name
                ? registry.byType(name).map(EventTypeDescriptor::javaType).flatMap(
                        LegacyClusterEventHeaderInterceptor::wrapped)
                : Optional.empty();
        if (eventClass.isEmpty()) {
            return message;
        }
        return MessageBuilder.fromMessage(message)
                .setHeader(ClusterEventMessaging.TYPE_HEADER, eventClass.get().getName())
                .build();
    }

    private static Optional<Class<?>> wrapped(final Class<?> envelope) {
        if (!ClusterEventEnvelope.class.isAssignableFrom(envelope)) {
            return Optional.empty();
        }
        return Optional.of(envelope.getRecordComponents()[0].getType());
    }
}
