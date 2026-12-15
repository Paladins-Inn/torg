/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Notification store shared by all replicas through cluster events (ADR-024, amendment 2026-12-15).
 */
class ReplicatingUserNotificationStoreTest {

    private static final Duration TTL = Duration.ofHours(1);
    private static final String CHANNEL = "channel-1";
    private static final Duration ANNOUNCE = Duration.ofSeconds(40);

    private UserNotificationStorePort local;
    private ClusterEventPort clusterEvents;
    private ReplicatingUserNotificationStore store;

    @BeforeEach
    void setUp() {
        local = mock(UserNotificationStorePort.class);
        clusterEvents = mock(ClusterEventPort.class);
        store = new ReplicatingUserNotificationStore(local, clusterEvents);
    }

    @Test
    void constructorRejectsMissingCollaborators() {
        assertThatThrownBy(() -> new ReplicatingUserNotificationStore(null, clusterEvents))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReplicatingUserNotificationStore(local, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void constructorRejectsMissingAnnounceSettings() {
        assertThatThrownBy(() -> new ReplicatingUserNotificationStore(local, clusterEvents, null, Clock.systemUTC()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ReplicatingUserNotificationStore(local, clusterEvents, ANNOUNCE, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void everyRegistrationIsAnnouncedWithoutAnnounceInterval() {
        store = new ReplicatingUserNotificationStore(local, clusterEvents, Duration.ZERO, Clock.systemUTC());

        store.registerAuthenticatedChannel(CHANNEL);
        store.registerAuthenticatedChannel(CHANNEL);

        verify(local, times(2)).registerAuthenticatedChannel(CHANNEL);
        verify(clusterEvents, times(2)).publish(new NotificationChannelRegistered(CHANNEL));
    }

    @Test
    void registrationsAreAnnouncedOncePerAnnounceIntervalAndChannel() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-15T12:00:00Z"));
        store = new ReplicatingUserNotificationStore(local, clusterEvents, ANNOUNCE, clock);

        store.registerAuthenticatedChannel(CHANNEL);
        store.registerAuthenticatedChannel(CHANNEL);
        store.registerAuthenticatedChannel("channel-2");
        clock.advance(ANNOUNCE.minusSeconds(1));
        store.registerAuthenticatedChannel(CHANNEL);

        verify(local, times(3)).registerAuthenticatedChannel(CHANNEL);
        verify(clusterEvents, times(1)).publish(new NotificationChannelRegistered(CHANNEL));
        verify(clusterEvents, times(1)).publish(new NotificationChannelRegistered("channel-2"));

        clock.advance(Duration.ofSeconds(1));
        store.registerAuthenticatedChannel(CHANNEL);

        verify(clusterEvents, times(2)).publish(new NotificationChannelRegistered(CHANNEL));
    }

    @Test
    void signOutForgetsTheAnnouncementSoTheNextSignInIsAnnouncedAtOnce() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-15T12:00:00Z"));
        store = new ReplicatingUserNotificationStore(local, clusterEvents, ANNOUNCE, clock);

        store.registerAuthenticatedChannel(CHANNEL);
        store.clear(CHANNEL);
        store.registerAuthenticatedChannel(CHANNEL);

        InOrder order = inOrder(clusterEvents);
        order.verify(clusterEvents).publish(new NotificationChannelRegistered(CHANNEL));
        order.verify(clusterEvents).publish(new NotificationChannelCleared(CHANNEL));
        order.verify(clusterEvents).publish(new NotificationChannelRegistered(CHANNEL));
    }

    @Test
    void enqueueAppliesLocallyFirstAndPublishes() {
        UserNotification notification = notification();

        store.enqueue(" " + CHANNEL + " ", notification);

        InOrder order = inOrder(local, clusterEvents);
        order.verify(local).enqueue(CHANNEL, notification);
        order.verify(clusterEvents).publish(new NotificationEnqueued(CHANNEL, notification));
    }

    @Test
    void acknowledgeAppliesLocallyFirstAndPublishesTheValidIds() {
        UUID id = UUID.randomUUID();

        store.acknowledge(CHANNEL, new HashSet<>(Arrays.asList(null, id)));

        InOrder order = inOrder(local, clusterEvents);
        order.verify(local).acknowledge(CHANNEL, Set.of(id));
        order.verify(clusterEvents).publish(new NotificationsAcknowledged(CHANNEL, Set.of(id)));
    }

    @Test
    void registrationAppliesLocallyFirstAndPublishes() {
        store.registerAuthenticatedChannel(CHANNEL);

        InOrder order = inOrder(local, clusterEvents);
        order.verify(local).registerAuthenticatedChannel(CHANNEL);
        order.verify(clusterEvents).publish(new NotificationChannelRegistered(CHANNEL));
    }

    @Test
    void clearAppliesLocallyFirstAndPublishes() {
        store.clear(CHANNEL);

        InOrder order = inOrder(local, clusterEvents);
        order.verify(local).clear(CHANNEL);
        order.verify(clusterEvents).publish(new NotificationChannelCleared(CHANNEL));
    }

    @Test
    void readsStayLocal() {
        UserNotification notification = notification();
        when(local.pending(CHANNEL, 20)).thenReturn(List.of(notification));
        when(local.authenticatedChannels()).thenReturn(Set.of(CHANNEL));

        assertThat(store.pending(CHANNEL, 20)).containsExactly(notification);
        assertThat(store.authenticatedChannels()).containsExactly(CHANNEL);
        verifyNoInteractions(clusterEvents);
    }

    @Test
    void invalidMutationsNeitherApplyNorPublish() {
        store.enqueue(null, notification());
        store.enqueue(" ", notification());
        store.enqueue(CHANNEL, null);
        store.enqueue(CHANNEL, new UserNotification(null, NotificationSeverity.INFO, "t", "m", Instant.now(), null));
        store.acknowledge(null, Set.of(UUID.randomUUID()));
        store.acknowledge(CHANNEL, null);
        store.acknowledge(CHANNEL, Set.of());
        store.acknowledge(CHANNEL, new HashSet<>(Arrays.asList((UUID) null)));
        store.registerAuthenticatedChannel(null);
        store.registerAuthenticatedChannel(" ");
        store.clear(null);
        store.clear(" ");

        verifyNoInteractions(local, clusterEvents);
    }

    @Test
    void receivedEventsAreAppliedToTheLocalCopyWithoutPublishingAgain() {
        UserNotification notification = notification();

        store.onEnqueued(new NotificationEnqueued(CHANNEL, notification));
        store.onAcknowledged(new NotificationsAcknowledged(CHANNEL, Set.of(notification.id())));
        store.onRegistered(new NotificationChannelRegistered(CHANNEL));
        store.onCleared(new NotificationChannelCleared(CHANNEL));

        verify(local).enqueue(CHANNEL, notification);
        verify(local).acknowledge(CHANNEL, Set.of(notification.id()));
        verify(local).registerAuthenticatedChannel(CHANNEL);
        verify(local).clear(CHANNEL);
        verify(clusterEvents, never()).publish(any());
    }

    @Test
    void echoOfOwnEventsDeliveredAtOnceChangesNothing() {
        Replica replica = new Replica();
        ClusterEventPort inProcess = replica::receive;
        replica.connect(inProcess);
        UserNotification notification = notification();

        replica.store.enqueue(CHANNEL, notification);
        replica.store.registerAuthenticatedChannel(CHANNEL);

        assertThat(replica.store.pending(CHANNEL, 20)).containsExactly(notification);
        assertThat(replica.pushed).containsExactly(new UserNotificationPublished(CHANNEL, notification));
        assertThat(replica.store.authenticatedChannels()).containsExactly(CHANNEL);

        replica.store.acknowledge(CHANNEL, Set.of(notification.id()));
        assertThat(replica.store.pending(CHANNEL, 20)).isEmpty();
    }

    @Test
    void lateEchoOfAnAcknowledgedNotificationDoesNotShowItAgain() {
        Bus bus = new Bus();
        Replica replica = new Replica();
        replica.connect(bus);
        bus.subscribe(replica);
        UserNotification notification = notification();

        replica.store.enqueue(CHANNEL, notification);
        replica.store.acknowledge(CHANNEL, Set.of(notification.id()));
        bus.deliverAll();

        assertThat(replica.store.pending(CHANNEL, 20)).isEmpty();
        assertThat(replica.pushed).containsExactly(new UserNotificationPublished(CHANNEL, notification));
    }

    @Test
    void changesReachEveryReplicaAndEachPushesOnce() {
        Bus bus = new Bus();
        Replica first = new Replica();
        Replica second = new Replica();
        first.connect(bus);
        second.connect(bus);
        bus.subscribe(first);
        bus.subscribe(second);
        UserNotification notification = notification();

        first.store.enqueue(CHANNEL, notification);
        first.store.registerAuthenticatedChannel(CHANNEL);
        assertThat(second.store.pending(CHANNEL, 20)).isEmpty();
        bus.deliverAll();
        bus.deliverAll();

        assertThat(second.store.pending(CHANNEL, 20)).containsExactly(notification);
        assertThat(second.store.authenticatedChannels()).containsExactly(CHANNEL);
        assertThat(first.pushed).containsExactly(new UserNotificationPublished(CHANNEL, notification));
        assertThat(second.pushed).containsExactly(new UserNotificationPublished(CHANNEL, notification));

        second.store.acknowledge(CHANNEL, Set.of(notification.id()));
        bus.deliverAll();
        assertThat(first.store.pending(CHANNEL, 20)).isEmpty();
    }

    @Test
    void signOutOnOneReplicaClearsTheChannelEverywhereAndBlocksLateNotifications() {
        Bus bus = new Bus();
        Replica first = new Replica();
        Replica second = new Replica();
        first.connect(bus);
        second.connect(bus);
        bus.subscribe(first);
        bus.subscribe(second);
        UserNotification early = notification();
        UserNotification late = notification();
        first.store.enqueue(CHANNEL, early);
        first.store.registerAuthenticatedChannel(CHANNEL);
        bus.deliverAll();

        second.store.clear(CHANNEL);
        bus.deliverAll();
        second.receive(new NotificationEnqueued(CHANNEL, late));
        first.receive(new NotificationEnqueued(CHANNEL, late));

        assertThat(first.store.pending(CHANNEL, 20)).isEmpty();
        assertThat(second.store.pending(CHANNEL, 20)).isEmpty();
        assertThat(first.store.authenticatedChannels()).isEmpty();
        assertThat(second.store.authenticatedChannels()).isEmpty();
        assertThat(first.pushed).containsExactly(new UserNotificationPublished(CHANNEL, early));
    }

    private static UserNotification notification() {
        return new UserNotification(UUID.randomUUID(), NotificationSeverity.INFO, "Title", "Message",
                Instant.parse("2026-12-15T10:00:00Z"), null);
    }

    /** One replica: its in-memory copy, the replicating store and the SSE pushes it would make. */
    private static final class Replica {

        private final List<Object> pushed = new ArrayList<>();
        private final InMemoryUserNotificationStoreAdapter copy = new InMemoryUserNotificationStoreAdapter(
                pushed::add, TTL, new MutableClock(Instant.parse("2026-12-15T10:00:00Z")));
        private ReplicatingUserNotificationStore store;

        void connect(final ClusterEventPort port) {
            store = new ReplicatingUserNotificationStore(copy, port);
        }

        /** What the Spring event listeners do with a cluster event received from the broker. */
        void receive(final ClusterEvent event) {
            switch (event) {
                case NotificationEnqueued enqueued -> store.onEnqueued(enqueued);
                case NotificationsAcknowledged acknowledged -> store.onAcknowledged(acknowledged);
                case NotificationChannelRegistered registered -> store.onRegistered(registered);
                case NotificationChannelCleared cleared -> store.onCleared(cleared);
                default -> throw new IllegalArgumentException("unexpected event " + event);
            }
        }
    }

    /** Broker stand-in delivering every event to all replicas, the publisher included, when the test says so. */
    private static final class Bus implements ClusterEventPort {

        private final List<Replica> replicas = new ArrayList<>();
        private final List<ClusterEvent> queued = new ArrayList<>();

        void subscribe(final Replica replica) {
            replicas.add(replica);
        }

        @Override
        public void publish(final ClusterEvent event) {
            queued.add(event);
        }

        void deliverAll() {
            List<ClusterEvent> batch = List.copyOf(queued);
            queued.clear();
            batch.forEach(event -> replicas.forEach(replica -> replica.receive(event)));
        }
    }
}
