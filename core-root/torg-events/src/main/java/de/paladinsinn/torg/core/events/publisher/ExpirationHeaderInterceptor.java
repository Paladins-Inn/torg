/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;

/**
 * Moves the time to live of an event from {@value CloudEventHeaders#EXPIRATION} into
 * {@value CloudEventHeaders#AMQP_EXPIRATION} on the output binding {@value BrokerEventSender#OUTPUT_BINDING}
 * (ADR-003). The header mapper of the RabbitMQ binder writes {@code amqp_expiration} into the AMQP property
 * {@code expiration}.
 *
 * <p>The move happens on the channel, after {@code StreamBridge} has handled the CloudEvent attributes. A header with
 * the prefix {@code amqp} in the message given to {@code StreamBridge} would make Spring Cloud Function rename the
 * {@code ce-*} headers to {@code cloudEvents:*}.</p>
 */
public class ExpirationHeaderInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(final Message<?> message, final MessageChannel channel) {
        Object expiration = message.getHeaders().get(CloudEventHeaders.EXPIRATION);
        if (expiration == null) {
            return message;
        }
        return MessageBuilder.fromMessage(message).removeHeader(CloudEventHeaders.EXPIRATION)
                .setHeader(CloudEventHeaders.AMQP_EXPIRATION, expiration.toString()).build();
    }
}
