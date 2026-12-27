/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.MessageHeaders;

import java.io.IOException;

/**
 * The acknowledgement of one delivery with the channel and the delivery tag that the binder puts into the headers
 * when the consumer has the acknowledge mode {@code MANUAL}. The dead letter consumer needs it to return a message to
 * the dead letter queue, which the binder cannot do for a failed message.
 */
final class ChannelAcknowledgement {
    private final Channel channel;
    private final long deliveryTag;

    private ChannelAcknowledgement(final Channel channel, final long deliveryTag) {
        this.channel = channel;
        this.deliveryTag = deliveryTag;
    }

    /**
     * Reads the acknowledgement from the headers.
     *
     * @param headers the headers of the delivery
     * @return the acknowledgement
     * @throws IllegalStateException if the headers hold no channel or delivery tag, that is, if the consumer does not
     *                               have the acknowledge mode {@code MANUAL}
     */
    static ChannelAcknowledgement from(final MessageHeaders headers) {
        Object channel = headers.get(AmqpHeaders.CHANNEL);
        Object tag = headers.get(AmqpHeaders.DELIVERY_TAG);
        if (!(channel instanceof Channel rabbitChannel) || !(tag instanceof Long deliveryTag)) {
            throw new IllegalStateException("The dead letter consumer needs the acknowledge mode MANUAL: the headers "
                    + AmqpHeaders.CHANNEL + " and " + AmqpHeaders.DELIVERY_TAG + " are missing.");
        }
        return new ChannelAcknowledgement(rabbitChannel, deliveryTag);
    }

    /** Acknowledges the delivery: the message leaves the dead letter queue. */
    void accept() {
        try {
            channel.basicAck(deliveryTag, false);
        } catch (IOException exception) {
            throw new IllegalStateException("The acknowledgement failed: " + exception.getClass().getName() + ".");
        }
    }

    /** Returns the delivery to the dead letter queue. */
    void requeue() {
        try {
            channel.basicNack(deliveryTag, false, true);
        } catch (IOException exception) {
            throw new IllegalStateException("The return to the queue failed: " + exception.getClass().getName() + ".");
        }
    }
}
