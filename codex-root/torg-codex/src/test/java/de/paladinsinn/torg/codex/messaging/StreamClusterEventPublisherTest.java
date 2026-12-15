/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.messaging.Message;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StreamClusterEventPublisherTest {

    @Mock
    private StreamBridge streamBridge;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private StreamClusterEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new StreamClusterEventPublisher(streamBridge, mapper, new ClusterEventMessagingProperties(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsJsonPayloadWithTypeAndRoutingKeyHeaders() {
        LibrarySyncState event = ClusterEventSamples.state();
        when(streamBridge.send(eq("cluster-events-out"), any(Message.class))).thenReturn(true);

        publisher.publish(event);

        ArgumentCaptor<Message<byte[]>> captor = ArgumentCaptor.forClass(Message.class);
        verify(streamBridge).send(eq("cluster-events-out"), captor.capture());
        Message<byte[]> message = captor.getValue();
        assertThat(message.getHeaders().get("clusterEventType")).isEqualTo(LibrarySyncState.class.getName());
        assertThat(message.getHeaders().get("clusterEventRoutingKey"))
                .isEqualTo("torg-codex.cluster.LibrarySyncState");
        assertThat(message.getHeaders().get("contentType")).isEqualTo("application/json");
        assertThat(mapper.readValue(message.getPayload(), LibrarySyncState.class)).isEqualTo(event);
    }

    @Test
    @SuppressWarnings("unchecked")
    void usesTheConfiguredPrefixInTheRoutingKey() {
        when(streamBridge.send(eq("cluster-events-out"), any(Message.class))).thenReturn(true);

        new StreamClusterEventPublisher(streamBridge, mapper, new ClusterEventMessagingProperties("torg-codex-ng-dev"))
                .publish(ClusterEventSamples.cancelRequested());

        ArgumentCaptor<Message<byte[]>> captor = ArgumentCaptor.forClass(Message.class);
        verify(streamBridge).send(eq("cluster-events-out"), captor.capture());
        assertThat(captor.getValue().getHeaders().get("clusterEventRoutingKey"))
                .isEqualTo("torg-codex-ng-dev.cluster.LibrarySyncCancelRequested");
    }

    @Test
    void doesNotFailWhenTheBridgeRefusesTheMessage() {
        when(streamBridge.send(eq("cluster-events-out"), any(Message.class))).thenReturn(false);

        publisher.publish(ClusterEventSamples.cancelRequested());

        verify(streamBridge).send(eq("cluster-events-out"), any(Message.class));
    }

    @Test
    void doesNotFailWhenTheBrokerIsNotReachable() {
        when(streamBridge.send(eq("cluster-events-out"), any(Message.class)))
                .thenThrow(new IllegalStateException("broker down"));

        publisher.publish(ClusterEventSamples.interrupted());

        verify(streamBridge).send(eq("cluster-events-out"), any(Message.class));
    }

    @Test
    void requiresItsCollaboratorsAndTheEvent() {
        assertThatNullPointerException().isThrownBy(() -> new StreamClusterEventPublisher(null, mapper, new ClusterEventMessagingProperties(null)));
        assertThatNullPointerException().isThrownBy(() -> new StreamClusterEventPublisher(streamBridge, null, new ClusterEventMessagingProperties(null)));
        assertThatNullPointerException().isThrownBy(() -> new StreamClusterEventPublisher(streamBridge, mapper, null));
        assertThatNullPointerException().isThrownBy(() -> publisher.publish(null));
    }
}
