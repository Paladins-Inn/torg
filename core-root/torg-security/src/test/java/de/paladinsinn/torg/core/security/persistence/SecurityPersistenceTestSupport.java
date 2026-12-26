/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.service.FieldEncryption;
import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.AttributeAccess;
import de.paladinsinn.torg.core.security.domain.AttributeType;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.securitytest.SecurityPersistenceTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Base class of the persistence integration tests of torg-security. All subclasses share one cached Spring context and
 * one PostgreSQL container (ADR-050): Liquibase applies the changelog of torg-security once, as an application includes
 * it, and Hibernate validates the mapping against it ({@code ddl-auto=validate}). The stand-in application has an entity
 * scan of its own, which the persistence of torg-security adds to. Only the persistence configuration and the beans it
 * needs are loaded ({@link Persistence}).
 *
 * <p>Every test starts with empty tables; all data is synthetic and generated in the tests (ADR-047). The encryption
 * key is a fixed, synthetic test key.</p>
 */
@SpringBootTest(classes = {SecurityPersistenceTestApplication.class, SecurityPersistenceTestSupport.Containers.class,
        SecurityPersistenceTestSupport.Persistence.class},
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/security-persistence-test/master.yaml",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "torg.security.enabled=false"
        })
public abstract class SecurityPersistenceTestSupport {
    /** The synthetic issuer of the test profiles. */
    protected static final String ISSUER = "https://sso.example.invalid/realms/syn";
    /** A clock in microseconds, the resolution of PostgreSQL, so stored and loaded times are equal. */
    protected static final Clock CLOCK = Clock.tick(Clock.systemUTC(), java.time.Duration.of(1, ChronoUnit.MICROS));

    /** Direct access to the database for checks and the cleanup. */
    @Autowired
    protected JdbcTemplate jdbc;

    /** Empties the tables; the dependent rows go with their profiles ({@code ON DELETE CASCADE}). */
    @BeforeEach
    void cleanUpDatabase() {
        jdbc.update("DELETE FROM torg_user_profile");
    }

    /**
     * @param userName the user name; also part of the subject.
     * @param roles    the roles.
     * @return a new, not yet stored profile.
     */
    protected static UserProfile newProfile(final String userName, final String... roles) {
        return UserProfile.newFor(UUID.randomUUID(), new UserProfile.Identity(ISSUER, "sub-" + userName), userName,
                "SYN " + userName, null, Set.of(roles), "UTC", CLOCK);
    }

    /**
     * @param profileId the profile.
     * @param type      the type.
     * @return an event of the profile by itself at the current time.
     */
    protected static ProfileHistoryEvent event(final UUID profileId, final ProfileHistoryType type) {
        return ProfileHistoryEvent.of(UUID.randomUUID(), profileId, profileId, type, "SYN " + type, CLOCK);
    }

    /**
     * @return the current time in microseconds.
     */
    protected static Instant now() {
        return CLOCK.instant();
    }

    /**
     * The persistence of torg-security with the beans it needs, without the rest of the auto-configuration: the
     * tests check the persistence, not the wiring of the services and of Spring Security. The extensions mark
     * {@code secret-note} as encrypted and {@code faction} as plain.
     */
    @TestConfiguration(proxyBeanMethods = false)
    @Import(TorgSecurityPersistenceConfiguration.class)
    static class Persistence {
        private static final Map<String, String> KEYS = Map.of("test", "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=");

        @Bean
        FieldEncryption torgFieldEncryption() {
            return new FieldEncryption(KEYS, "test", new SecureRandom());
        }

        @Bean
        UserProfilePolicy torgUserProfilePolicy() {
            return new UserProfilePolicy(new ProfileExtensions(List.of(
                    attribute("secret-note", true), attribute("faction", false))));
        }

        @Bean
        ApiKeyFormat torgApiKeyFormat() {
            return new ApiKeyFormat("torg_");
        }

        @Bean
        SecretDigest torgApiKeyDigest() {
            return new HmacSecretDigest(KEYS, "test", HmacSecretDigest.API_KEY_CONTEXT);
        }

        private static ProfileAttributeDefinition attribute(final String name, final boolean encrypted) {
            return new ProfileAttributeDefinition(name, AttributeType.STRING, List.of(), null, false, encrypted,
                    ProfileAttributeDefinition.MAX_ENCRYPTED_LENGTH, AttributeAccess.OWNER, AttributeAccess.OWNER);
        }
    }

    /** PostgreSQL; one container for every context of the test JVM, the full auto-configuration test included. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Containers {
        private static final PostgreSQLContainer POSTGRES =
                new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine"));

        @Bean(destroyMethod = "")
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return POSTGRES;
        }
    }
}
