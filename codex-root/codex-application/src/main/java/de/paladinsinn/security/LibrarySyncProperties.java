/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.UUID;

/**
 * Timing of the distributed library sync (ADR-023, amendment 2026-12-15), bound from {@code drivethru.library.sync}.
 *
 * @param heartbeatInterval how often a running worker reports its state (default 10 s)
 * @param staleTimeout      silence after which a run counts as interrupted (default 3 × heartbeat interval); must be
 *                          longer than the heartbeat interval
 * @param replayWindow      how far back a starting replica reads the cluster events (default 4 × heartbeat
 *                          interval); older state is already in the sessions
 * @param registryTtl       how long a replica remembers a run after its last event (default 2 h)
 * @param replicaId         id of this replica (the pod name on Kubernetes); random when blank
 */
@ConfigurationProperties(prefix = "drivethru.library.sync")
public record LibrarySyncProperties(
        Duration heartbeatInterval,
        Duration staleTimeout,
        Duration replayWindow,
        Duration registryTtl,
        String replicaId) {

    /** Default heartbeat interval. */
    public static final Duration DEFAULT_HEARTBEAT_INTERVAL = Duration.ofSeconds(10);
    /** Default registry time to live. */
    public static final Duration DEFAULT_REGISTRY_TTL = Duration.ofHours(2);
    /** Default stale timeout in heartbeat intervals. */
    public static final int STALE_HEARTBEATS = 3;
    /** Default replay window in heartbeat intervals. */
    public static final int REPLAY_HEARTBEATS = 4;

    public LibrarySyncProperties {
        heartbeatInterval = heartbeatInterval == null ? DEFAULT_HEARTBEAT_INTERVAL : heartbeatInterval;
        if (heartbeatInterval.isNegative() || heartbeatInterval.isZero()) {
            throw new IllegalArgumentException("drivethru.library.sync.heartbeat-interval must be positive.");
        }
        staleTimeout = staleTimeout == null ? heartbeatInterval.multipliedBy(STALE_HEARTBEATS) : staleTimeout;
        if (staleTimeout.compareTo(heartbeatInterval) <= 0) {
            throw new IllegalArgumentException(
                    "drivethru.library.sync.stale-timeout must be longer than the heartbeat interval.");
        }
        replayWindow = replayWindow == null ? heartbeatInterval.multipliedBy(REPLAY_HEARTBEATS) : replayWindow;
        if (replayWindow.isNegative() || replayWindow.isZero()) {
            throw new IllegalArgumentException("drivethru.library.sync.replay-window must be positive.");
        }
        registryTtl = registryTtl == null ? DEFAULT_REGISTRY_TTL : registryTtl;
        if (registryTtl.compareTo(staleTimeout) <= 0) {
            throw new IllegalArgumentException(
                    "drivethru.library.sync.registry-ttl must be longer than the stale timeout.");
        }
        replicaId = replicaId == null || replicaId.isBlank() ? UUID.randomUUID().toString() : replicaId.strip();
    }

    /**
     * Returns the defaults.
     *
     * @return properties with every value defaulted
     */
    public static LibrarySyncProperties defaults() {
        return new LibrarySyncProperties(null, null, null, null, null);
    }
}
