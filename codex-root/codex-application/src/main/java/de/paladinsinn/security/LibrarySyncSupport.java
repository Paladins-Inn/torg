/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.springframework.scheduling.TaskScheduler;

import java.time.Clock;
import java.util.Objects;

/**
 * Collaborators of the distributed library sync (ADR-023, amendment 2026-12-15), bundled for the synchronizer.
 *
 * @param clusterEvents port publishing states, cancel requests and interruptions to every replica
 * @param registry      this replica's copy of all runs
 * @param properties    heartbeat, stale timeout and replica id
 * @param scheduler     scheduler for the heartbeats
 * @param metrics       sync meters
 * @param clock         clock for epochs and timestamps
 */
public record LibrarySyncSupport(
        ClusterEventPort clusterEvents,
        LibrarySyncRegistry registry,
        LibrarySyncProperties properties,
        TaskScheduler scheduler,
        LibrarySyncMetrics metrics,
        Clock clock) {

    public LibrarySyncSupport {
        Objects.requireNonNull(clusterEvents, "clusterEvents");
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(scheduler, "scheduler");
        metrics = metrics == null ? LibrarySyncMetrics.NONE : metrics;
        clock = clock == null ? Clock.systemUTC() : clock;
    }
}
