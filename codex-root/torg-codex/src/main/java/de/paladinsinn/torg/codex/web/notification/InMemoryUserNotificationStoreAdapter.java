/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import de.paladinsinn.torg.codex.application.port.in.UserNotification;
import de.paladinsinn.torg.codex.application.port.out.UserNotificationStorePort;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * This replica's concurrency-safe in-memory copy of the pending notifications per session channel (ADR-024).
 *
 * <p>Every operation is idempotent, because the replicated store applies each change twice on the replica that made
 * it (at once, and again when its own cluster event comes back) and the broker may deliver events late:</p>
 * <ul>
 *   <li>Enqueuing a notification that is already queued, was acknowledged or is older than the time to live changes
 *       nothing; only a notification that is new here raises {@link UserNotificationPublished} (the SSE push).</li>
 *   <li>Acknowledged ids are remembered for the time to live, so a late enqueue does not show them again.</li>
 *   <li>Clearing a channel (sign-out) leaves a tombstone that blocks late notifications for it.</li>
 * </ul>
 * <p>Instead of reacting to destroyed sessions, which Spring Session does not report, state expires: notifications
 * {@code ttl} after their creation, channels and authenticated-channel registrations {@code ttl} after their last
 * activity (an enqueue, read or acknowledgement of the channel, or a registration of the authenticated channel).</p>
 */
public class InMemoryUserNotificationStoreAdapter implements UserNotificationStorePort {

    private static final int DESTROYED_TOMBSTONE_CAPACITY = 10_000;

    private final ApplicationEventPublisher eventPublisher;
    private final Duration ttl;
    private final Clock clock;

    private final Cache<String, ChannelQueue> queues;
    private final Cache<String, Boolean> authenticatedChannels;
    private final Cache<String, Boolean> destroyedChannels = Caffeine.newBuilder()
            .maximumSize(DESTROYED_TOMBSTONE_CAPACITY)
            .build();

    /**
     * Creates an empty store.
     *
     * @param eventPublisher publishes {@link UserNotificationPublished} for notifications new to this replica
     * @param ttl            time to live of notifications (after creation), idle channels and registrations; positive
     * @param clock          clock for expiry
     */
    // Explicit constructor: the time to live is validated and the caches are built from the parameters, which Lombok cannot express.
    public InMemoryUserNotificationStoreAdapter(
            final ApplicationEventPublisher eventPublisher,
            final Duration ttl,
            final Clock clock) {
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
        this.ttl = Objects.requireNonNull(ttl, "ttl");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("torg.codex.notifications.ttl must be positive.");
        }
        this.clock = Objects.requireNonNull(clock, "clock");
        Ticker ticker = () -> TimeUnit.MILLISECONDS.toNanos(clock.millis());
        this.queues = Caffeine.newBuilder()
                .expireAfterAccess(ttl)
                .ticker(ticker)
                .executor(Runnable::run)
                .build();
        this.authenticatedChannels = Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .ticker(ticker)
                .executor(Runnable::run)
                .build();
    }

    @Override
    public void enqueue(final String channelId, final UserNotification notification) {
        String key = normalize(channelId);
        if (key == null || notification == null || notification.id() == null) {
            return;
        }
        ChannelQueue queue = queues.get(key, ignored -> new ChannelQueue());
        Offer offer = queue.offer(notification, cutoff(), () -> isDestroyed(key));
        if (offer == Offer.CLOSED) {
            queues.asMap().remove(key, queue);
        } else if (offer == Offer.STORED) {
            eventPublisher.publishEvent(new UserNotificationPublished(key, notification));
        }
    }

    @Override
    public List<UserNotification> pending(final String channelId, final int limit) {
        String key = normalize(channelId);
        if (key == null || limit <= 0) {
            return List.of();
        }
        ChannelQueue queue = queues.getIfPresent(key);
        return queue == null ? List.of() : queue.snapshot(limit, cutoff());
    }

    @Override
    public void acknowledge(final String channelId, final Set<UUID> notificationIds) {
        String key = normalize(channelId);
        if (key == null || notificationIds == null || notificationIds.isEmpty()) {
            return;
        }
        ChannelQueue queue = queues.get(key, ignored -> new ChannelQueue());
        if (!queue.acknowledge(notificationIds, clock.instant(), cutoff(), () -> isDestroyed(key))) {
            queues.asMap().remove(key, queue);
        }
    }

    @Override
    public void registerAuthenticatedChannel(final String channelId) {
        String key = normalize(channelId);
        if (key != null && !isDestroyed(key)) {
            authenticatedChannels.put(key, Boolean.TRUE);
        }
    }

    @Override
    public Set<String> authenticatedChannels() {
        authenticatedChannels.cleanUp();
        return Set.copyOf(authenticatedChannels.asMap().keySet());
    }

    @Override
    public void clear(final String channelId) {
        String key = normalize(channelId);
        if (key == null) {
            return;
        }
        destroyedChannels.put(key, Boolean.TRUE);
        authenticatedChannels.invalidate(key);
        ChannelQueue removed = queues.asMap().remove(key);
        if (removed != null) {
            removed.clear();
        }
    }

    private boolean isDestroyed(final String key) {
        return Boolean.TRUE.equals(destroyedChannels.getIfPresent(key));
    }

    /** Notifications created and acknowledgements made before this instant have expired. */
    private Instant cutoff() {
        return clock.instant().minus(ttl);
    }

    private static String normalize(final String channelId) {
        return channelId == null || channelId.isBlank() ? null : channelId.strip();
    }

    /** Result of offering a notification to a channel. */
    private enum Offer {
        /** The notification is new here and was queued. */
        STORED,
        /** The notification is already queued, was acknowledged or has expired. */
        IGNORED,
        /** The channel was cleared. */
        CLOSED
    }

    /**
     * Pending notifications and acknowledged ids of one channel. Every change checks the channel's tombstone under the
     * queue's lock, so a thread still holding a queue that {@link #clear(String)} just removed cannot fill it again.
     */
    private static final class ChannelQueue {

        private final Map<UUID, UserNotification> entries = new LinkedHashMap<>();
        private final Map<UUID, Instant> acknowledged = new HashMap<>();

        synchronized Offer offer(
                final UserNotification notification,
                final Instant cutoff,
                final BooleanSupplier destroyedCheck) {
            if (destroyedCheck.getAsBoolean()) {
                return Offer.CLOSED;
            }
            prune(cutoff);
            UUID id = notification.id();
            if (entries.containsKey(id) || acknowledged.containsKey(id) || isExpired(notification, cutoff)) {
                return Offer.IGNORED;
            }
            entries.put(id, notification);
            return Offer.STORED;
        }

        synchronized List<UserNotification> snapshot(final int limit, final Instant cutoff) {
            prune(cutoff);
            return entries.values().stream().limit(limit).toList();
        }

        synchronized boolean acknowledge(
                final Set<UUID> ids,
                final Instant now,
                final Instant cutoff,
                final BooleanSupplier destroyedCheck) {
            if (destroyedCheck.getAsBoolean()) {
                return false;
            }
            prune(cutoff);
            for (UUID id : ids) {
                if (id != null) {
                    entries.remove(id);
                    acknowledged.put(id, now);
                }
            }
            return true;
        }

        synchronized void clear() {
            entries.clear();
            acknowledged.clear();
        }

        private void prune(final Instant cutoff) {
            entries.values().removeIf(notification -> isExpired(notification, cutoff));
            acknowledged.values().removeIf(acknowledgedAt -> acknowledgedAt.isBefore(cutoff));
        }

        private static boolean isExpired(final UserNotification notification, final Instant cutoff) {
            return notification.createdAt() != null && notification.createdAt().isBefore(cutoff);
        }
    }
}
