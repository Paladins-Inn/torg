/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Finds library sync runs without heartbeat (ADR-023, amendment 2026-12-15). Every replica runs it every heartbeat
 * interval; a run that stays silent for the stale timeout is announced as {@link LibrarySyncInterrupted}, and the
 * next request (or the browser, signalled over SSE) of its session restarts it. A cancel request the worker never
 * confirms ends as cancelled the same way.
 */
@Slf4j
public class LibrarySyncWatchdog {

    private final LibrarySyncRegistry registry;
    private final ClusterEventPort clusterEvents;
    private final LibrarySyncProperties properties;
    private final Clock clock;

    /**
     * Creates the watchdog.
     *
     * @param registry      this replica's copy of the runs
     * @param clusterEvents port announcing the interruptions to every replica
     * @param properties    stale timeout and replica id
     * @param clock         clock for the detection time
     */
    public LibrarySyncWatchdog(final LibrarySyncRegistry registry, final ClusterEventPort clusterEvents,
                               final LibrarySyncProperties properties, final Clock clock) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.clusterEvents = Objects.requireNonNull(clusterEvents, "clusterEvents");
        this.properties = Objects.requireNonNull(properties, "properties");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Announces every silent run. Never throws, so the schedule keeps running.
     */
    public void check() {
        try {
            Instant now = clock.instant();
            registry.stale(properties.staleTimeout()).forEach(run -> {
                log.atInfo()
                        .addKeyValue("event.action", "drivethru-sync-stale")
                        .addKeyValue("status", run.status().name())
                        .log("DriveThruRPG library sync sent no heartbeat within the stale timeout.");
                clusterEvents.publish(new LibrarySyncInterrupted(run.runId(), run.epoch(),
                        properties.replicaId(), now));
            });
        } catch (RuntimeException failure) {
            log.atWarn()
                    .addKeyValue("event.action", "drivethru-sync-watchdog-failed")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("DriveThruRPG library sync watchdog check failed.");
        }
    }
}
