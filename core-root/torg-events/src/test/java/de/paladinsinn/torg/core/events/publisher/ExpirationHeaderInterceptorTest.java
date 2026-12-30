/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ExpirationHeaderInterceptorTest {
    private final ExpirationHeaderInterceptor interceptor = new ExpirationHeaderInterceptor();
    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void movesTheTimeToLiveIntoTheHeaderOfTheAmqpProperty() {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[] {1}).setHeader("torg-expiration", "86400000")
                .setHeader("ce-id", "id-1").build();

        Message<?> sent = interceptor.preSend(message, channel);

        assertThat(sent.getHeaders()).containsEntry("amqp_expiration", "86400000").containsEntry("ce-id", "id-1")
                .doesNotContainKey("torg-expiration");
        assertThat(sent.getPayload()).isEqualTo(new byte[] {1});
    }

    @Test
    void leavesAMessageWithoutTimeToLiveUnchanged() {
        Message<byte[]> message = MessageBuilder.withPayload(new byte[0]).setHeader("ce-id", "id-1").build();

        assertThat(interceptor.preSend(message, channel)).isSameAs(message);
    }
}
