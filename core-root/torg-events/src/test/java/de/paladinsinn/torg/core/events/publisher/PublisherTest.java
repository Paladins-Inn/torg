/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.cloudevents.CloudEventMapper;
import de.paladinsinn.torg.core.events.fixtures.OtherUpdatedV1;
import de.paladinsinn.torg.core.events.fixtures.SampleCreatedV1;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.messaging.Message;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PublisherTest {
    private static final SampleCreatedV1 EVENT = new SampleCreatedV1(UUID.randomUUID(), "Thing");

    private final CloudEventTypeRegistry registry =
            new CloudEventTypeRegistry(List.of(SampleCreatedV1.class, OtherUpdatedV1.class));
    private final CloudEventMapper mapper = new CloudEventMapper(JsonMapper.builder().build(), registry, "/sample",
            Clock.systemUTC(), UUID::randomUUID);
    private final StreamBridge bridge = mock(StreamBridge.class);
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final BrokerEventSender broker = new BrokerEventSender(bridge, mapper, meters);
    private final EventSender sender = mock(EventSender.class);
    private final SpringEventForwarder forwarder = new SpringEventForwarder(registry, sender, "sample");

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void brokerSenderSendsTheCloudEventToTheOutputBinding() {
        when(bridge.send(eq(BrokerEventSender.OUTPUT_BINDING), any(Message.class))).thenReturn(true);

        broker.send(EVENT);

        verify(bridge).send(eq("torgEvents-out"), any(Message.class));
        assertThat(count("de.paladinsinn.torg.sample.thing.created.v1", "sent")).isEqualTo(1.0);
    }

    @Test
    void brokerSenderCountsAMessageThatWasNotSent() {
        when(bridge.send(any(String.class), any(Message.class))).thenReturn(false);

        broker.send(EVENT);

        assertThat(count("de.paladinsinn.torg.sample.thing.created.v1", "not-sent")).isEqualTo(1.0);
    }

    @Test
    void brokerSenderNeverThrowsOnABrokerFailure() {
        when(bridge.send(any(String.class), any(Message.class))).thenThrow(new IllegalStateException("broker down"));

        broker.send(EVENT);

        assertThat(count("de.paladinsinn.torg.sample.thing.created.v1", "failed")).isEqualTo(1.0);
    }

    @Test
    void brokerSenderNeverThrowsOnAnUnregisteredEvent() {
        broker.send("text");

        verifyNoInteractions(bridge);
        assertThat(count("unknown", "failed")).isEqualTo(1.0);
        assertThat(meters.find(BrokerEventSender.METRIC).tag("type", "java.lang.String").counter()).isNull();
    }

    @Test
    void brokerSenderRejectsNull() {
        assertThatThrownBy(() -> broker.send(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrokerEventSender(null, mapper, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrokerEventSender(bridge, null, meters)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrokerEventSender(bridge, mapper, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void localSenderPublishesASpringEvent() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        new LocalEventSender(publisher).send(EVENT);

        verify(publisher).publishEvent(EVENT);
        assertThatThrownBy(() -> new LocalEventSender(publisher).send(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LocalEventSender(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void forwarderSendsOwnEventsAtOnceWithoutTransaction() {
        forwarder.onApplicationEvent(payload(EVENT));

        verify(sender).send(EVENT);
    }

    @Test
    void forwarderSendsAfterTheCommit() {
        TransactionSynchronizationManager.initSynchronization();

        forwarder.onApplicationEvent(payload(EVENT));

        verify(sender, never()).send(any());
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }
        verify(sender).send(EVENT);
    }

    @Test
    void forwarderDropsTheEventOnARollback() {
        TransactionSynchronizationManager.initSynchronization();

        forwarder.onApplicationEvent(payload(EVENT));
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        }

        verify(sender, never()).send(any());
    }

    @Test
    void forwarderSkipsForeignUnregisteredAndReceivedEventsAndOtherApplicationEvents() {
        forwarder.onApplicationEvent(payload(new OtherUpdatedV1("foreign system")));
        forwarder.onApplicationEvent(payload("not registered"));
        forwarder.onApplicationEvent(new ContextClosedEvent(new GenericApplicationContext()));
        RemoteEventScope.run(() -> forwarder.onApplicationEvent(payload(EVENT)));

        verifyNoInteractions(sender);
    }

    @Test
    void forwarderRejectsNull() {
        assertThatThrownBy(() -> new SpringEventForwarder(null, sender, "s")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SpringEventForwarder(registry, null, "s"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SpringEventForwarder(registry, sender, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void remoteScopeEndsAfterTheActionAlsoOnFailureAndNests() {
        AtomicBoolean inner = new AtomicBoolean();
        assertThat(RemoteEventScope.isActive()).isFalse();

        RemoteEventScope.run(() -> {
            RemoteEventScope.run(() -> inner.set(RemoteEventScope.isActive()));
            assertThat(RemoteEventScope.isActive()).isTrue();
        });
        assertThatThrownBy(() -> RemoteEventScope.run(() -> {
            throw new IllegalStateException("listener");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(inner).isTrue();
        assertThat(RemoteEventScope.isActive()).isFalse();
    }

    private static PayloadApplicationEvent<Object> payload(final Object event) {
        return new PayloadApplicationEvent<>(PublisherTest.class, event);
    }

    private double count(final String type, final String outcome) {
        return meters.counter(BrokerEventSender.METRIC, "type", type, "outcome", outcome).count();
    }
}
