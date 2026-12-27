/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class StreamOffsetCustomizerTest {
    private final StreamOffsetCustomizer customizer = new StreamOffsetCustomizer(
            Map.of("app.next", "next", "app.replay", "10m", "app.offset", "42"));

    @Test
    void setsTextualOffsetsAndKeepsOtherArguments() {
        SimpleMessageListenerContainer container = new SimpleMessageListenerContainer();
        container.setConsumerArguments(Map.of("x-priority", 5));

        customizer.configure(container, "sample.events", "app.replay");

        assertThat(container.getConsumerArguments())
                .containsEntry("x-priority", 5)
                .containsEntry(StreamOffsetCustomizer.STREAM_OFFSET, "10m");
    }

    @Test
    void sendsDigitsAsANumber() {
        SimpleMessageListenerContainer next = new SimpleMessageListenerContainer();
        SimpleMessageListenerContainer offset = new SimpleMessageListenerContainer();

        customizer.configure(next, "sample.events", "app.next");
        customizer.configure(offset, "sample.events", "app.offset");

        assertThat(next.getConsumerArguments()).containsEntry(StreamOffsetCustomizer.STREAM_OFFSET, "next");
        assertThat(offset.getConsumerArguments()).containsEntry(StreamOffsetCustomizer.STREAM_OFFSET, 42L);
    }

    @Test
    void leavesOtherQueuesAndContainerTypesAlone() {
        SimpleMessageListenerContainer group = new SimpleMessageListenerContainer();
        SimpleMessageListenerContainer anonymous = new SimpleMessageListenerContainer();
        MessageListenerContainer other = mock(MessageListenerContainer.class);

        customizer.configure(group, "sample.events", "app.group");
        customizer.configure(anonymous, "sample.events", null);
        customizer.configure(other, "sample.events", "app.replay");

        assertThat(group.getConsumerArguments()).isEmpty();
        assertThat(anonymous.getConsumerArguments()).isEmpty();
        verifyNoInteractions(other);
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> new StreamOffsetCustomizer(null)).isInstanceOf(NullPointerException.class);
    }
}
