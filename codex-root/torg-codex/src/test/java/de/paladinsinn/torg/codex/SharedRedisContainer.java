/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One Redis container per test JVM for all tests that need Redis. Nobody stops it: Testcontainers removes it when the
 * JVM ends. Spring contexts use database {@code 0}; a test without a Spring context uses a database index of its own,
 * so that its cleanup never touches the sessions of a context.
 */
public final class SharedRedisContainer {

    /** The port Redis listens on inside the container. */
    public static final int PORT = 6379;

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(PORT);

    private SharedRedisContainer() {
    }

    /** The shared container, started on first use. */
    public static synchronized GenericContainer<?> started() {
        if (!REDIS.isRunning()) {
            REDIS.start();
        }
        return REDIS;
    }
}
