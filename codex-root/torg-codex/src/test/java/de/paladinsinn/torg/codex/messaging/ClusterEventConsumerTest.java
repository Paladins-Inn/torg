/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncCancelRequested;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ClusterEventConsumerTest {

    @Mock
    private ApplicationEventPublisher publisher;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private ClusterEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ClusterEventConsumer(mapper, publisher);
    }

    @Test
    void roundTripsTheLibrarySyncEvents() {
        LibrarySyncState state = ClusterEventSamples.state();
        LibrarySyncCancelRequested cancel = ClusterEventSamples.cancelRequested();
        LibrarySyncInterrupted interrupted = ClusterEventSamples.interrupted();

        for (ClusterEvent event : new ClusterEvent[] {state, cancel, interrupted}) {
            consumer.accept(message(event.getClass().getName(), mapper.writeValueAsBytes(event)));
            verify(publisher).publishEvent((Object) event);
        }
    }

    @Test
    void acceptsAnyCharSequenceAsTypeHeader() {
        LibrarySyncInterrupted event = ClusterEventSamples.interrupted();

        consumer.accept(message(new StringBuilder(LibrarySyncInterrupted.class.getName()),
                mapper.writeValueAsBytes(event)));

        verify(publisher).publishEvent((Object) event);
    }

    @Test
    void ignoresAClassThatIsNotAClusterEvent() {
        consumer.accept(message("de.paladinsinn.security.SyncStatus", "\"RUNNING\"".getBytes(StandardCharsets.UTF_8)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void ignoresAClassOutsideOfThePaladinsInnPackages() {
        consumer.accept(message("java.lang.String", "\"x\"".getBytes(StandardCharsets.UTF_8)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void ignoresAnUnknownClass() {
        consumer.accept(message("de.paladinsinn.does.not.Exist", "{}".getBytes(StandardCharsets.UTF_8)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void ignoresMissingOrMalformedTypeHeaders() {
        consumer.accept(MessageBuilder.withPayload("{}".getBytes(StandardCharsets.UTF_8)).build());
        consumer.accept(message(42, "{}".getBytes(StandardCharsets.UTF_8)));
        consumer.accept(message("", "{}".getBytes(StandardCharsets.UTF_8)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void ignoresBrokenAndIncompleteJson() {
        consumer.accept(message(LibrarySyncState.class.getName(), "{not json".getBytes(StandardCharsets.UTF_8)));
        consumer.accept(message(LibrarySyncState.class.getName(), "{}".getBytes(StandardCharsets.UTF_8)));

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void aFailingListenerDoesNotPoisonTheStream() {
        LibrarySyncCancelRequested event = ClusterEventSamples.cancelRequested();
        doThrow(new IllegalStateException("listener")).when(publisher).publishEvent((Object) event);

        consumer.accept(message(LibrarySyncCancelRequested.class.getName(), mapper.writeValueAsBytes(event)));

        verify(publisher).publishEvent((Object) event);
    }

    @Test
    void skipsCloudEventsWhichTorgEventsDelivers() {
        LibrarySyncState event = ClusterEventSamples.state();
        Message<byte[]> cloudEvent = MessageBuilder.withPayload(mapper.writeValueAsBytes(event))
                .setHeader(ClusterEventMessaging.TYPE_HEADER, LibrarySyncState.class.getName())
                .setHeader("ce-type", "de.paladinsinn.torg.codex.cluster.library-sync-state.v1")
                .build();

        consumer.accept(cloudEvent);

        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void requiresItsCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventConsumer(null, publisher));
        assertThatNullPointerException().isThrownBy(() -> new ClusterEventConsumer(mapper, null));
        assertThat(consumer).isNotNull();
    }

    private static Message<byte[]> message(final Object type, final byte[] payload) {
        return MessageBuilder.withPayload(payload).setHeader(ClusterEventMessaging.TYPE_HEADER, type).build();
    }
}
