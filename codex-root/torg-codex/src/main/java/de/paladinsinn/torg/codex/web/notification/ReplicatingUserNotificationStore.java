/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import org.springframework.context.event.EventListener;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Notification store shared by all replicas (ADR-024).
 *
 * <p>Every change is applied at once to this replica's in-memory copy, so the next request on this replica reads its
 * own writes, and is published as a cluster event ({@link NotificationEnqueued}, {@link NotificationsAcknowledged},
 * {@link NotificationChannelRegistered}, {@link NotificationChannelCleared}). Every replica, this one included,
 * applies the received events to its copy; the copy is idempotent, so the echo of an own event changes nothing.
 * Reads stay local.</p>
 *
 * <p>A signed-in reader registers the channel on every page. A registration is announced to the other replicas at
 * most once per announce interval and channel (the replay window of the cluster event stream, default 40 s), so page
 * views do not become broker traffic; a starting replica learns an active channel within that interval. Signing out
 * forgets the announcement, so the next sign-in on the channel is announced at once.</p>
 *
 * <p>Not final: Spring Modulith observability wraps event listeners in CGLIB proxies.</p>
 */
public class ReplicatingUserNotificationStore implements UserNotificationStorePort {

    private final UserNotificationStorePort local;
    private final ClusterEventPort clusterEvents;
    private final Cache<String, Boolean> announced;

    /**
     * Creates the replicating store that announces every channel registration.
     *
     * @param local         this replica's idempotent in-memory copy
     * @param clusterEvents publishes the changes to all replicas
     */
    // Explicit constructor: the announce cache is derived from the parameters and the first constructor delegates with defaults.
    public ReplicatingUserNotificationStore(
            final UserNotificationStorePort local,
            final ClusterEventPort clusterEvents) {
        this(local, clusterEvents, Duration.ZERO, Clock.systemUTC());
    }

    /**
     * Creates the replicating store.
     *
     * @param local            this replica's idempotent in-memory copy
     * @param clusterEvents    publishes the changes to all replicas
     * @param announceInterval minimum time between two announcements of the same channel registration; zero or
     *                         negative announces every registration
     * @param clock            time source of the announce interval
     */
    // Explicit constructor: the announce cache is derived from the parameters and the first constructor delegates with defaults.
    public ReplicatingUserNotificationStore(
            final UserNotificationStorePort local,
            final ClusterEventPort clusterEvents,
            final Duration announceInterval,
            final Clock clock) {
        this.local = Objects.requireNonNull(local, "local");
        this.clusterEvents = Objects.requireNonNull(clusterEvents, "clusterEvents");
        Objects.requireNonNull(announceInterval, "announceInterval");
        Objects.requireNonNull(clock, "clock");
        this.announced = announceInterval.isPositive()
                ? Caffeine.newBuilder()
                        .expireAfterWrite(announceInterval)
                        .ticker(() -> TimeUnit.MILLISECONDS.toNanos(clock.millis()))
                        .<String, Boolean>build()
                : null;
    }

    @Override
    public void enqueue(final String channelId, final UserNotification notification) {
        String key = normalize(channelId);
        if (key == null || notification == null || notification.id() == null) {
            return;
        }
        local.enqueue(key, notification);
        clusterEvents.publish(new NotificationEnqueued(key, notification));
    }

    @Override
    public List<UserNotification> pending(final String channelId, final int limit) {
        return local.pending(channelId, limit);
    }

    @Override
    public void acknowledge(final String channelId, final Set<UUID> notificationIds) {
        String key = normalize(channelId);
        if (key == null || notificationIds == null) {
            return;
        }
        Set<UUID> ids = notificationIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        if (ids.isEmpty()) {
            return;
        }
        local.acknowledge(key, ids);
        clusterEvents.publish(new NotificationsAcknowledged(key, ids));
    }

    @Override
    public void registerAuthenticatedChannel(final String channelId) {
        String key = normalize(channelId);
        if (key == null) {
            return;
        }
        local.registerAuthenticatedChannel(key);
        if (announced == null || announced.asMap().putIfAbsent(key, Boolean.TRUE) == null) {
            clusterEvents.publish(new NotificationChannelRegistered(key));
        }
    }

    @Override
    public Set<String> authenticatedChannels() {
        return local.authenticatedChannels();
    }

    @Override
    public void clear(final String channelId) {
        String key = normalize(channelId);
        if (key == null) {
            return;
        }
        local.clear(key);
        if (announced != null) {
            announced.invalidate(key);
        }
        clusterEvents.publish(new NotificationChannelCleared(key));
    }

    /**
     * Applies a notification queued on any replica to this replica's copy.
     *
     * @param event cluster event
     */
    @EventListener
    public void onEnqueued(final NotificationEnqueued event) {
        local.enqueue(event.channelId(), event.notification());
    }

    /**
     * Applies an acknowledgement made on any replica to this replica's copy.
     *
     * @param event cluster event
     */
    @EventListener
    public void onAcknowledged(final NotificationsAcknowledged event) {
        local.acknowledge(event.channelId(), event.notificationIds());
    }

    /**
     * Applies an authenticated-channel registration made on any replica to this replica's copy.
     *
     * @param event cluster event
     */
    @EventListener
    public void onRegistered(final NotificationChannelRegistered event) {
        local.registerAuthenticatedChannel(event.channelId());
    }

    /**
     * Applies a sign-out on any replica to this replica's copy.
     *
     * @param event cluster event
     */
    @EventListener
    public void onCleared(final NotificationChannelCleared event) {
        local.clear(event.channelId());
    }

    private static String normalize(final String channelId) {
        return channelId == null || channelId.isBlank() ? null : channelId.strip();
    }
}
