/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.NotificationSeverity;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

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

/**
 * This replica's idempotent, expiring copy of the pending notifications (ADR-024, amendment 2026-12-15).
 */
class InMemoryUserNotificationStoreAdapterTest {

    private static final Duration TTL = Duration.ofHours(1);
    private static final String CHANNEL = "channel-1";

    private final List<Object> published = new ArrayList<>();
    private MutableClock clock;
    private InMemoryUserNotificationStoreAdapter store;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-15T10:00:00Z"));
        store = new InMemoryUserNotificationStoreAdapter(published::add, TTL, clock);
    }

    @Test
    void constructorRejectsMissingCollaboratorsAndNonPositiveTtl() {
        ApplicationEventPublisher publisher = published::add;
        assertThatThrownBy(() -> new InMemoryUserNotificationStoreAdapter(null, TTL, clock))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InMemoryUserNotificationStoreAdapter(publisher, null, clock))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InMemoryUserNotificationStoreAdapter(publisher, TTL, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new InMemoryUserNotificationStoreAdapter(publisher, Duration.ZERO, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InMemoryUserNotificationStoreAdapter(publisher, Duration.ofMinutes(-1), clock))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void newNotificationIsQueuedAndPushedOnceEvenWhenEnqueuedAgain() {
        UserNotification notification = notification(clock.instant());

        store.enqueue(" " + CHANNEL + " ", notification);
        store.enqueue(CHANNEL, notification);

        assertThat(store.pending(CHANNEL, 20)).containsExactly(notification);
        assertThat(published).containsExactly(new UserNotificationPublished(CHANNEL, notification));
    }

    @Test
    void pendingKeepsOrderAndHonoursTheLimit() {
        UserNotification first = notification(clock.instant());
        UserNotification second = notification(clock.instant());
        store.enqueue(CHANNEL, first);
        store.enqueue(CHANNEL, second);

        assertThat(store.pending(CHANNEL, 1)).containsExactly(first);
        assertThat(store.pending(CHANNEL, 20)).containsExactly(first, second);
        assertThat(store.pending(CHANNEL, 0)).isEmpty();
        assertThat(store.pending(null, 20)).isEmpty();
        assertThat(store.pending(" ", 20)).isEmpty();
        assertThat(store.pending("unknown", 20)).isEmpty();
    }

    @Test
    void invalidEnqueuesAreIgnored() {
        UserNotification notification = notification(clock.instant());

        store.enqueue(null, notification);
        store.enqueue(" ", notification);
        store.enqueue(CHANNEL, null);
        store.enqueue(CHANNEL, new UserNotification(null, NotificationSeverity.INFO, "t", "m", clock.instant(), null));

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void acknowledgedNotificationIsNeverQueuedOrPushedAgain() {
        UserNotification notification = notification(clock.instant());
        store.enqueue(CHANNEL, notification);
        published.clear();

        store.acknowledge(CHANNEL, Set.of(notification.id()));
        store.acknowledge(CHANNEL, Set.of(notification.id()));
        store.enqueue(CHANNEL, notification);

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void acknowledgementArrivingBeforeTheNotificationSuppressesIt() {
        UserNotification notification = notification(clock.instant());

        store.acknowledge(CHANNEL, Set.of(notification.id()));
        store.enqueue(CHANNEL, notification);

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void acknowledgementIgnoresInvalidInputAndNullIds() {
        UserNotification kept = notification(clock.instant());
        UserNotification acknowledged = notification(clock.instant());
        store.enqueue(CHANNEL, kept);
        store.enqueue(CHANNEL, acknowledged);

        store.acknowledge(null, Set.of(kept.id()));
        store.acknowledge(" ", Set.of(kept.id()));
        store.acknowledge(CHANNEL, null);
        store.acknowledge(CHANNEL, Set.of());
        store.acknowledge(CHANNEL, new HashSet<>(Arrays.asList(null, acknowledged.id())));

        assertThat(store.pending(CHANNEL, 20)).containsExactly(kept);
    }

    @Test
    void notificationsExpireTtlAfterTheirCreation() {
        UserNotification old = notification(clock.instant());
        store.enqueue(CHANNEL, old);
        clock.advance(Duration.ofMinutes(40));
        UserNotification recent = notification(clock.instant());
        store.enqueue(CHANNEL, recent);

        clock.advance(Duration.ofMinutes(21));

        assertThat(store.pending(CHANNEL, 20)).containsExactly(recent);
    }

    @Test
    void notificationOlderThanTheTtlIsNeitherQueuedNorPushed() {
        UserNotification stale = notification(clock.instant().minus(TTL).minusSeconds(1));
        UserNotification borderline = notification(clock.instant().minus(TTL));

        store.enqueue(CHANNEL, stale);
        store.enqueue(CHANNEL, borderline);

        assertThat(store.pending(CHANNEL, 20)).containsExactly(borderline);
        assertThat(published).containsExactly(new UserNotificationPublished(CHANNEL, borderline));
    }

    @Test
    void notificationWithoutCreationTimeOnlyExpiresWithItsChannel() {
        UserNotification undated = notification(null);
        store.enqueue(CHANNEL, undated);

        clock.advance(Duration.ofMinutes(50));
        assertThat(store.pending(CHANNEL, 20)).containsExactly(undated);
        clock.advance(Duration.ofMinutes(50));
        assertThat(store.pending(CHANNEL, 20)).containsExactly(undated);
        clock.advance(TTL.plusSeconds(1));

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
    }

    @Test
    void idleChannelIsEvictedAfterTheTtl() {
        store.enqueue(CHANNEL, notification(null));

        clock.advance(TTL.plusSeconds(1));

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
    }

    @Test
    void acknowledgementsAreForgottenAfterTheTtl() {
        UUID id = UUID.randomUUID();
        store.acknowledge(CHANNEL, Set.of(id));
        clock.advance(Duration.ofMinutes(40));
        store.acknowledge(CHANNEL, Set.of(UUID.randomUUID()));
        clock.advance(Duration.ofMinutes(21));

        UserNotification reissued = new UserNotification(id, NotificationSeverity.INFO, "t", "m", clock.instant(), null);
        store.enqueue(CHANNEL, reissued);

        assertThat(store.pending(CHANNEL, 20)).containsExactly(reissued);
    }

    @Test
    void authenticatedChannelExpiresWithoutReRegistration() {
        store.registerAuthenticatedChannel(" " + CHANNEL + " ");
        store.registerAuthenticatedChannel("other");
        clock.advance(Duration.ofMinutes(30));
        store.registerAuthenticatedChannel("other");
        clock.advance(Duration.ofMinutes(29));
        assertThat(store.authenticatedChannels()).containsExactlyInAnyOrder(CHANNEL, "other");

        clock.advance(Duration.ofMinutes(2));

        assertThat(store.authenticatedChannels()).containsExactly("other");
        clock.advance(Duration.ofMinutes(30));
        assertThat(store.authenticatedChannels()).isEmpty();
    }

    @Test
    void invalidRegistrationsAreIgnored() {
        store.registerAuthenticatedChannel(null);
        store.registerAuthenticatedChannel(" ");

        assertThat(store.authenticatedChannels()).isEmpty();
    }

    @Test
    void clearDropsTheChannelAndBlocksLateEvents() {
        UserNotification before = notification(clock.instant());
        store.enqueue(CHANNEL, before);
        store.registerAuthenticatedChannel(CHANNEL);
        published.clear();

        store.clear(" " + CHANNEL + " ");
        store.clear(CHANNEL);
        store.enqueue(CHANNEL, notification(clock.instant()));
        store.acknowledge(CHANNEL, Set.of(before.id()));
        store.registerAuthenticatedChannel(CHANNEL);

        assertThat(store.pending(CHANNEL, 20)).isEmpty();
        assertThat(store.authenticatedChannels()).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void clearOfUnknownOrInvalidChannelsIsHarmless() {
        store.enqueue(CHANNEL, notification(clock.instant()));

        store.clear(null);
        store.clear(" ");
        store.clear("unknown");

        assertThat(store.pending(CHANNEL, 20)).hasSize(1);
    }

    private static UserNotification notification(final Instant createdAt) {
        return new UserNotification(UUID.randomUUID(), NotificationSeverity.INFO, "Title", "Message", createdAt, null);
    }
}
