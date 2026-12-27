/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.persistence.SecurityPersistenceTestSupport;
import de.paladinsinn.torg.core.security.security.BearerTokenProfileResolver;
import de.paladinsinn.torg.core.securitytest.SecurityPersistenceTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Revoked roles authorize no change of a profile any more, with real transactions and row locks on PostgreSQL (ADR-064):
 * an administrator whose role is gone is refused at once, and of two administrators who revoke each other at the same
 * time exactly one succeeds. The identity provider is an in-memory stand-in; all profiles are synthetic.
 */
@SpringBootTest(classes = {SecurityPersistenceTestApplication.class, SecurityPersistenceTestSupport.Containers.class},
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/security-persistence-test/master.yaml",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "torg.security.enabled=true",
            "torg.security.roles.fixed=admin,chief-editor",
            "torg.security.roles.scoped.editors=ROLE_EDITOR_",
            "torg.security.role-policy.grants.admin=admin,chief-editor,editors/*",
            "torg.encryption.current-key=test",
            "torg.encryption.keys.test=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
            "kp.sso.role-group-parent=torg-test"
        })
class RevokedRolesIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn-revoked";
    private static final String ADMIN = "admin";
    private static final int TIMEOUT_SECONDS = 60;

    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private BearerTokenProfileResolver tokens;
    @Autowired
    private UserProfilePersistencePort persistence;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private IdentityProviderRolePort identityProvider;

    /** The roles at the identity provider by subject. */
    private final Map<String, Set<String>> realm = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        when(identityProvider.roles(anyString())).thenAnswer(call -> realm.get(call.<String>getArgument(0)));
        when(identityProvider.replaceRoles(anyString(), any())).thenAnswer(call ->
                realm.put(call.getArgument(0), Set.copyOf(call.<Set<String>>getArgument(1))));
    }

    private SecurityCaller admin(final String name) {
        String subject = "sub-" + name + "-" + UUID.randomUUID();
        realm.put(subject, Set.of(ADMIN));
        UUID id = login.signIn(new LoginIdentity(ISSUER, subject, subject, null, null, Set.of(ADMIN), null))
                .profileId();
        return new SecurityCaller(id, ISSUER, subject, Set.of(ADMIN));
    }

    private Set<String> storedRoles(final SecurityCaller caller) {
        return persistence.findById(caller.profileId()).orElseThrow().getRoles();
    }

    @Test
    void aRevokedAdministratorNeverGrantsTheRoleBack() {
        SecurityCaller first = admin("first");
        SecurityCaller second = admin("second");
        profiles.revokeRole(second.profileId(), ADMIN, first);

        assertThatThrownBy(() -> profiles.grantRole(second.profileId(), ADMIN, second))
                .isInstanceOf(ProfileAccessDeniedException.class);
        assertThatThrownBy(() -> profiles.revokeRole(first.profileId(), ADMIN, second))
                .isInstanceOf(ProfileNotFoundException.class);
        assertThat(storedRoles(second)).isEmpty();
        assertThat(storedRoles(first)).containsExactly(ADMIN);
        assertThat(realm.get(second.subject())).isEmpty();
    }

    @Test
    void anOlderBearerTokenNeverBringsARevokedRoleBack() {
        SecurityCaller first = admin("first");
        SecurityCaller second = admin("second");
        profiles.revokeRole(second.profileId(), ADMIN, first);

        assertThat(login.signInWithBearerToken(new LoginIdentity(ISSUER, second.subject(), second.subject(), null, null,
                Set.of(ADMIN), null, Instant.now().minusSeconds(120))).roles()).isEmpty();
        assertThat(storedRoles(second)).isEmpty();
    }

    @Test
    void aLockAndARevokedRoleCountForBearerTokensAtOnceInTheSameReplica() {
        SecurityCaller first = admin("first");
        SecurityCaller second = admin("second");
        LoginIdentity token = new LoginIdentity(ISSUER, second.subject(), second.subject(), null, null, Set.of(ADMIN),
                null, Instant.now().minusSeconds(120));
        assertThat(tokens.resolve(token).roles()).containsExactly(ADMIN);

        profiles.revokeRole(second.profileId(), ADMIN, first);
        assertThat(tokens.resolve(token).roles()).isEmpty();
        profiles.lock(second.profileId(), first);
        assertThat(tokens.resolve(token).active()).isFalse();
    }

    @Test
    void ofTwoAdministratorsWhoRevokeEachOtherExactlyOneSucceeds() throws Exception {
        SecurityCaller first = admin("first");
        SecurityCaller second = admin("second");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> one = pool.submit(revocation(start, first, second));
            Future<Boolean> two = pool.submit(revocation(start, second, first));
            start.countDown();

            assertThat(List.of(one.get(TIMEOUT_SECONDS, TimeUnit.SECONDS), two.get(TIMEOUT_SECONDS,
                    TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(List.of(storedRoles(first), storedRoles(second)))
                .containsExactlyInAnyOrder(Set.of(ADMIN), Set.of());
        assertThat(realm.get(first.subject())).as("Keycloak and the profile agree").isEqualTo(storedRoles(first));
        assertThat(realm.get(second.subject())).isEqualTo(storedRoles(second));
    }

    private Callable<Boolean> revocation(final CountDownLatch start, final SecurityCaller caller,
                                         final SecurityCaller target) {
        return () -> {
            start.await();
            try {
                profiles.revokeRole(target.profileId(), ADMIN, caller);
                return true;
            } catch (ProfileNotFoundException refused) {
                return false;
            }
        };
    }

    @Test
    void theSecondRevocationWaitsForTheFirstOneAndIsRefused() throws Exception {
        SecurityCaller first = admin("first");
        SecurityCaller second = admin("second");
        CountDownLatch start = new CountDownLatch(0);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> waiting = transactions.execute(status -> {
                profiles.revokeRole(second.profileId(), ADMIN, first);
                // The change is not committed yet: the other revocation starts and waits for the lock.
                Future<Boolean> other = pool.submit(revocation(start, second, first));
                awaitBlockedTransaction();
                return other;
            });
            assertThat(waiting.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isFalse();
        } finally {
            pool.shutdownNow();
        }
        assertThat(storedRoles(first)).containsExactly(ADMIN);
        assertThat(realm.get(first.subject())).as("the refused change never reached Keycloak").containsExactly(ADMIN);
    }

    /** Waits until PostgreSQL reports a statement that waits for a row lock of this test. */
    private void awaitBlockedTransaction() {
        await().atMost(Duration.ofSeconds(TIMEOUT_SECONDS)).until(() ->
                jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                        + " AND query LIKE '%FOR NO KEY UPDATE%'", Integer.class) > 0);
    }

    @Test
    void theRolesOfTheCallerComeFromTheDatabaseAlsoIfTheTransactionReadTheProfileBefore() {
        SecurityCaller caller = admin("caller");
        UUID unknown = UUID.randomUUID();
        transactions.executeWithoutResult(status -> {
            assertThat(persistence.findById(caller.profileId()).orElseThrow().getRoles()).containsExactly(ADMIN);
            jdbc.update("DELETE FROM torg_user_profile_role WHERE user_profile_id = ?", caller.profileId());
            assertThat(persistence.lockAndReadRoles(caller.profileId(), unknown)).isEmpty();
        });
    }

    @Test
    void onlyAnActiveProfileHasRoles() {
        SecurityCaller caller = admin("caller");
        UUID id = caller.profileId();
        assertThat(persistence.lockAndReadRoles(id, id)).containsExactly(ADMIN);
        jdbc.update("UPDATE torg_user_profile SET locked = now() WHERE id = ?", id);
        assertThat(persistence.lockAndReadRoles(id, id)).isEmpty();
        jdbc.update("UPDATE torg_user_profile SET locked = NULL, closed_at = now() WHERE id = ?", id);
        assertThat(persistence.lockAndReadRoles(id, id)).isEmpty();
        assertThat(persistence.lockAndReadRoles(UUID.randomUUID(), id)).as("a missing profile").isEmpty();
    }
}
