/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncProperties;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ClusterEventStreamOffsetCustomizerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");
    private static final String GROUP = "torg-codex.cluster-events";

    private final LibrarySyncProperties properties = new LibrarySyncProperties(
            Duration.ofSeconds(10), null, Duration.ofSeconds(40), null, "replica");
    private final ClusterEventStreamOffsetCustomizer customizer =
            new ClusterEventStreamOffsetCustomizer(properties, Clock.fixed(NOW, ZoneOffset.UTC),
                    new ClusterEventMessagingProperties(null));

    private SimpleMessageListenerContainer container() {
        return new SimpleMessageListenerContainer(mock(ConnectionFactory.class));
    }

    @Test
    void startsTheClusterEventStreamAtNowMinusTheReplayWindow() {
        SimpleMessageListenerContainer container = container();

        customizer.configure(container, GROUP, GROUP);

        assertThat(container.getConsumerArguments())
                .containsEntry("x-stream-offset", Date.from(NOW.minusSeconds(40)));
    }

    @Test
    void followsTheConfiguredPrefix() {
        ClusterEventStreamOffsetCustomizer custom = new ClusterEventStreamOffsetCustomizer(properties,
                Clock.fixed(NOW, ZoneOffset.UTC), new ClusterEventMessagingProperties("torg-codex-ng-dev"));
        SimpleMessageListenerContainer dev = container();
        SimpleMessageListenerContainer production = container();

        custom.configure(dev, "torg-codex-ng-dev.cluster-events", "torg-codex-ng-dev.cluster-events");
        custom.configure(production, GROUP, GROUP);

        assertThat(dev.getConsumerArguments()).containsKey("x-stream-offset");
        assertThat(production.getConsumerArguments()).isEmpty();
    }

    @Test
    void keepsConsumerArgumentsAlreadySet() {
        SimpleMessageListenerContainer container = container();
        container.setConsumerArguments(Map.of("x-priority", 5));

        customizer.configure(container, GROUP, GROUP);

        assertThat(container.getConsumerArguments()).containsEntry("x-priority", 5)
                .containsKey("x-stream-offset");
    }

    @Test
    void startsFromScratchWhenTheContainerHasNoConsumerArguments() {
        SimpleMessageListenerContainer container = mock(SimpleMessageListenerContainer.class);
        when(container.getConsumerArguments()).thenReturn(null);

        customizer.configure(container, GROUP, GROUP);

        verify(container).setConsumerArguments(Map.of("x-stream-offset", Date.from(NOW.minusSeconds(40))));
    }

    @Test
    void leavesOtherDestinationsAndGroupsUntouched() {
        SimpleMessageListenerContainer other = container();
        SimpleMessageListenerContainer otherGroup = container();

        customizer.configure(other, GROUP, "torg-codex-ng-dev.cluster-events");
        customizer.configure(otherGroup, "other-group", "other-group");

        assertThat(other.getConsumerArguments()).isEmpty();
        assertThat(otherGroup.getConsumerArguments()).isEmpty();
    }

    @Test
    void ignoresContainersWithoutConsumerArguments() {
        MessageListenerContainer foreign = mock(MessageListenerContainer.class);

        customizer.configure(foreign, GROUP, GROUP);

        verifyNoInteractions(foreign);
    }

    @Test
    void requiresItsCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventStreamOffsetCustomizer(null, Clock.systemUTC(), new ClusterEventMessagingProperties(null)));
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventStreamOffsetCustomizer(properties, Clock.systemUTC(), null));
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventStreamOffsetCustomizer(properties, null, new ClusterEventMessagingProperties(null)));
    }
}
