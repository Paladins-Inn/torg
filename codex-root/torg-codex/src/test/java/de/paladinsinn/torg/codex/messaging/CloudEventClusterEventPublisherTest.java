/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.core.events.api.EventSender;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** The port sends the wrapped cluster events through torg-events, and the listener unwraps received ones. */
class CloudEventClusterEventPublisherTest {

    @Test
    void sendsTheEnvelopeThroughTheEventSender() {
        EventSender sender = mock(EventSender.class);
        LibrarySyncState state = ClusterEventSamples.state();

        new CloudEventClusterEventPublisher(sender).publish(state);

        verify(sender).send(new LibrarySyncStateV1(state));
    }

    @Test
    void rejectsNull() {
        EventSender sender = mock(EventSender.class);

        assertThatNullPointerException().isThrownBy(() -> new CloudEventClusterEventPublisher(sender).publish(null))
                .withMessage("event");
        assertThatNullPointerException().isThrownBy(() -> new CloudEventClusterEventPublisher(null));
        verifyNoInteractions(sender);
    }

    @Test
    void theListenerRepublishesTheWrappedEvent() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        LibrarySyncState state = ClusterEventSamples.state();

        new ClusterEventEnvelopeListener(publisher).on(new LibrarySyncStateV1(state));

        verify(publisher).publishEvent((Object) state);
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventEnvelopeListener(null));
    }

    @Test
    void theConfigurationWiresThePortAndTheListener() {
        ClusterEventConfiguration configuration = new ClusterEventConfiguration();

        assertThat(configuration.clusterEventPublisher(mock(EventSender.class)))
                .isInstanceOf(CloudEventClusterEventPublisher.class).isInstanceOf(ClusterEventPort.class);
        assertThat(configuration.clusterEventEnvelopeListener(mock(ApplicationEventPublisher.class)))
                .isInstanceOf(ClusterEventEnvelopeListener.class);
    }
}
