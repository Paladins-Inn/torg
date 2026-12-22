/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Session source for the Spring Session Redis store ({@code RedisSessionRepository}, key layout
 * {@code spring:session:sessions:<id>}, attributes as hash fields {@code sessionAttr:<name>}). Counts the
 * cluster-wide sessions with {@code SCAN} (never {@code KEYS}) and reads the two context attributes with
 * {@code HGET}; no other commands are used, so the restricted Redis ACL of the deployment suffices. The snapshot
 * is cached and refreshed at most once per refresh interval, so scraping does not load Redis.
 */
@Slf4j
public class RedisSessionSource implements ActiveSessionSource {

    static final String SESSION_KEY_PATTERN = "spring:session:sessions:*";
    private static final String EXPIRES_PREFIX = "spring:session:sessions:expires:";
    private static final String ATTRIBUTE_PREFIX = "sessionAttr:";
    private static final int SCAN_BATCH = 500;

    private final RedisConnectionFactory connectionFactory;
    private final Clock clock;
    private final Duration refreshInterval;
    private final JdkSerializationRedisSerializer serializer;
    private final byte[] readerField = field(SessionKind.READER_CONTEXT_KEY);
    private final byte[] editorialField = field(SessionKind.EDITORIAL_CONTEXT_KEY);

    private SessionCounts snapshot = SessionCounts.EMPTY;
    private Instant refreshedAt;

    // Explicit constructor: the serializer is created from the class loader parameter, which is no field.
    public RedisSessionSource(final RedisConnectionFactory connectionFactory, final Clock clock,
                              final Duration refreshInterval, final ClassLoader classLoader) {
        this.connectionFactory = connectionFactory;
        this.clock = clock;
        this.refreshInterval = refreshInterval;
        this.serializer = new JdkSerializationRedisSerializer(classLoader);
    }

    @Override
    public synchronized SessionCounts counts() {
        final Instant now = clock.instant();
        if (refreshedAt == null || !now.isBefore(refreshedAt.plus(refreshInterval))) {
            refreshedAt = now;
            try {
                snapshot = scan();
            } catch (final RuntimeException e) {
                log.atWarn().addKeyValue("event.action", "session-metrics-refresh")
                        .addKeyValue("event.outcome", "failure")
                        .addKeyValue("exceptionClass", e.getClass().getName())
                        .log("Session gauges keep the last snapshot: the session store is not readable");
            }
        }
        return snapshot;
    }

    private SessionCounts scan() {
        SessionCounts counts = SessionCounts.EMPTY;
        try (RedisConnection connection = connectionFactory.getConnection();
             Cursor<byte[]> keys = connection.keyCommands().scan(
                     ScanOptions.scanOptions().match(SESSION_KEY_PATTERN).count(SCAN_BATCH).build())) {
            while (keys.hasNext()) {
                final byte[] key = keys.next();
                if (new String(key, StandardCharsets.UTF_8).startsWith(EXPIRES_PREFIX)) {
                    continue;
                }
                counts = counts.plus(SessionKind.of(
                        read(connection, key, readerField), read(connection, key, editorialField)));
            }
        }
        return counts;
    }

    private Object read(final RedisConnection connection, final byte[] key, final byte[] field) {
        final byte[] value = connection.hashCommands().hGet(key, field);
        try {
            return serializer.deserialize(value);
        } catch (final RuntimeException foreign) {
            // not deserializable with this application's classes: not a context we know
            return null;
        }
    }

    private static byte[] field(final String attribute) {
        return (ATTRIBUTE_PREFIX + attribute).getBytes(StandardCharsets.UTF_8);
    }
}
