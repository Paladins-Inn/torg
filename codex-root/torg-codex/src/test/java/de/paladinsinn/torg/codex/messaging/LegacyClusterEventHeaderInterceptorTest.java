/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.codex.eventfixtures.ForeignEventV1;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventHeaders;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;

/** During the transition the sent cluster events also carry the type header of the former format. */
class LegacyClusterEventHeaderInterceptorTest {

    private final LegacyClusterEventHeaderInterceptor interceptor = new LegacyClusterEventHeaderInterceptor(
            new CloudEventTypeRegistry(List.of(LibrarySyncStateV1.class, ForeignEventV1.class)));
    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void addsTheClassOfTheWrappedClusterEvent() {
        Message<?> sent = interceptor.preSend(message("de.paladinsinn.torg.codex.cluster.library-sync-state.v1"),
                channel);

        assertThat(sent.getHeaders().get(ClusterEventMessaging.TYPE_HEADER))
                .isEqualTo(LibrarySyncState.class.getName());
        assertThat(sent.getHeaders().get(CloudEventHeaders.TYPE))
                .isEqualTo("de.paladinsinn.torg.codex.cluster.library-sync-state.v1");
        assertThat(sent.getPayload()).isEqualTo(new byte[] {1});
    }

    @Test
    void leavesOtherMessagesUnchanged() {
        Message<byte[]> withoutType = MessageBuilder.withPayload(new byte[] {1}).build();
        Message<byte[]> textlessType = MessageBuilder.withPayload(new byte[] {1})
                .setHeader(CloudEventHeaders.TYPE, 42).build();
        Message<byte[]> unknown = message("de.paladinsinn.torg.codex.cluster.unknown.v1");
        Message<byte[]> foreign = message("de.paladinsinn.torg.codex.test.foreign.v1");

        for (Message<byte[]> message : List.of(withoutType, textlessType, unknown, foreign)) {
            assertThat(interceptor.preSend(message, channel)).isSameAs(message);
        }
        assertThatNullPointerException().isThrownBy(() -> new LegacyClusterEventHeaderInterceptor(null));
    }

    private static Message<byte[]> message(final String type) {
        return MessageBuilder.withPayload(new byte[] {1}).setHeader(CloudEventHeaders.TYPE, type).build();
    }
}
