/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import de.paladinsinn.torg.codex.SharedRedisContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.session.data.redis.RedisSessionRepository;
import org.testcontainers.containers.GenericContainer;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Reads sessions written through the real Spring Session {@link RedisSessionRepository} key layout. */
class RedisSessionSourceIT {

    /** A database of its own in the shared container: Spring contexts keep their sessions in database 0. */
    private static final int DATABASE = 1;
    private static LettuceConnectionFactory factory;
    private static RedisTemplate<String, Object> template;
    private static RedisSessionRepository repository;

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-15T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };

    @BeforeAll
    static void start() {
        GenericContainer<?> redis = SharedRedisContainer.started();
        RedisStandaloneConfiguration server = new RedisStandaloneConfiguration(redis.getHost(),
                redis.getMappedPort(SharedRedisContainer.PORT));
        server.setDatabase(DATABASE);
        factory = new LettuceConnectionFactory(server);
        factory.afterPropertiesSet();
        template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(StringRedisSerializer.UTF_8);
        template.setHashKeySerializer(StringRedisSerializer.UTF_8);
        template.setValueSerializer(new JdkSerializationRedisSerializer());
        template.setHashValueSerializer(new JdkSerializationRedisSerializer());
        template.afterPropertiesSet();
        repository = new RedisSessionRepository(template);
    }

    @AfterAll
    static void stop() {
        factory.destroy();
    }

    @BeforeEach
    void clean() {
        template.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    private RedisSessionSource source() {
        return new RedisSessionSource(factory, clock, Duration.ofSeconds(30), getClass().getClassLoader());
    }

    private void session(final Object reader, final Object editorial) {
        var created = repository.createSession();
        org.springframework.session.Session session = created;
        if (reader != null) {
            session.setAttribute(SessionKind.READER_CONTEXT_KEY, reader);
        }
        if (editorial != null) {
            session.setAttribute(SessionKind.EDITORIAL_CONTEXT_KEY, editorial);
        }
        repository.save(created);
    }

    @Test
    void emptyStoreHasNoSessions() {
        assertThat(source().counts()).isEqualTo(SessionCounts.EMPTY);
    }

    @Test
    void countsSessionsPerKindFromTheRealKeyLayout() {
        session(null, null);
        session(SessionKindTest.reader(), null);
        session(null, SessionKindTest.editorial());
        session(SessionKindTest.reader(), SessionKindTest.editorial());

        assertThat(source().counts()).isEqualTo(new SessionCounts(4, 1, 2, 2));
    }

    @Test
    void foreignOrUnreadableAttributesAndForeignKeysAreHandled() {
        session("foreign type", 42);
        var created = repository.createSession();
        org.springframework.session.Session other = created;
        repository.save(created);
        // undeserializable bytes in the reader field of a session
        template.execute((RedisCallback<Object>) connection -> connection.hashCommands().hSet(
                ("spring:session:sessions:" + other.getId()).getBytes(StandardCharsets.UTF_8),
                ("sessionAttr:" + SessionKind.READER_CONTEXT_KEY).getBytes(StandardCharsets.UTF_8),
                new byte[]{1, 2, 3}));
        // an expiry bookkeeping key below the session prefix is not a session
        template.opsForValue().set("spring:session:sessions:expires:abc", "x");

        assertThat(source().counts()).isEqualTo(new SessionCounts(2, 2, 0, 0));
    }

    @Test
    void snapshotIsCachedForThirtySecondsThenRefreshed() {
        var source = source();
        session(null, null);
        assertThat(source.counts().total()).isEqualTo(1);

        session(null, null);
        now.set(now.get().plusSeconds(29));
        assertThat(source.counts().total()).isEqualTo(1);

        now.set(now.get().plusSeconds(1));
        assertThat(source.counts().total()).isEqualTo(2);
    }

    @Test
    void failureKeepsTheLastSnapshotAndRetriesAfterTheInterval() {
        var broken = mock(RedisConnectionFactory.class);
        when(broken.getConnection()).thenThrow(new IllegalStateException("down"));
        var source = new RedisSessionSource(broken, clock, Duration.ofSeconds(30), getClass().getClassLoader());

        assertThat(source.counts()).isEqualTo(SessionCounts.EMPTY);
        assertThat(source.counts()).isEqualTo(SessionCounts.EMPTY);
    }
}
