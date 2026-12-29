/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.security.persistence.SecurityPersistenceTestSupport;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.securitytest.SecurityPersistenceTestApplication;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

/**
 * The history of the profiles apart from the actions (ADR-053, ADR-064), with the real transactions of the use cases on
 * PostgreSQL and a pool with ONE connection: a writer that asked for a second connection while the action still holds the
 * first one would wait for the timeout of the pool and lose its entry.
 */
@SpringBootTest(classes = {SecurityPersistenceTestApplication.class, SecurityPersistenceTestSupport.Containers.class,
        HistoryDecouplingIT.Observers.class},
        properties = {
            "spring.liquibase.change-log=classpath:db/changelog/security-persistence-test/master.yaml",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.open-in-view=false",
            "spring.datasource.hikari.maximum-pool-size=1",
            "spring.datasource.hikari.connection-timeout=3000",
            "torg.security.enabled=true",
            "torg.security.roles.fixed=admin",
            "torg.encryption.current-key=test",
            "torg.encryption.keys.test=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
            "kp.sso.role-group-parent=torg-test"
        })
@ExtendWith(OutputCaptureExtension.class)
class HistoryDecouplingIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn-history";

    @Autowired
    private UserProfileCommand profiles;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private UserProfilePersistencePort persistence;
    @MockitoSpyBean
    private ProfileHistoryPersistencePort history;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private MeterRegistry meters;
    @Autowired
    private Observers observers;

    private SecurityCaller owner;
    private double missingBefore;

    @TestConfiguration(proxyBeanMethods = false)
    static class Observers {
        private final List<UserToastRequested> toasts = new ArrayList<>();
        private boolean actionFails;

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }

        @EventListener
        void on(final UserToastRequested toast) {
            toasts.add(toast);
        }

        @EventListener
        void on(final UserProfileChanged event) {
            if (actionFails) {
                throw new IllegalStateException("The action of the test fails.");
            }
        }
    }

    @BeforeEach
    void signIn() {
        String subject = "sub-" + UUID.randomUUID();
        UUID id = login.signIn(new LoginIdentity(ISSUER, subject, subject, "Syn", null, Set.of("admin"), null))
                .profileId();
        owner = new SecurityCaller(id, ISSUER, subject, Set.of("admin"));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("syn",
                null, List.of(new UserProfileAuthority(id))));
        observers.toasts.clear();
        missingBefore = missing();
    }

    @AfterEach
    void cleanUp() {
        observers.actionFails = false;
        SecurityContextHolder.clearContext();
        reset(history);
    }

    private double missing() {
        return meters.get(HistoryWriter.MISSING).tag(HistoryWriter.KIND, "user-profile").counter().count();
    }

    private void rename(final String name) {
        profiles.update(owner.profileId(), new UserProfileChanges(null, name, false, null, null), owner);
    }

    private String storedName() {
        return persistence.findById(owner.profileId()).orElseThrow().getName();
    }

    private List<ProfileHistoryEvent> entries() {
        return history.findByProfile(owner.profileId(), new PageRequest(0, 20)).content();
    }

    @Test
    void theEntryIsThereWhenTheUseCaseReturnsAndHasTheTimeOfTheEvent() {
        Instant before = Instant.now().minusMillis(1);
        rename("Syn One");
        Instant after = Instant.now().plusMillis(1);
        rename("Syn Two");

        assertThat(entries()).extracting(ProfileHistoryEvent::type).containsExactly(ProfileHistoryType.MODIFIED,
                ProfileHistoryType.MODIFIED, ProfileHistoryType.CREATED);
        assertThat(entries().get(1).created()).isBetween(before, after);
        assertThat(missing()).isEqualTo(missingBefore);
    }

    @Test
    void theActionStaysWhenTheHistoryFails(final CapturedOutput output) {
        doThrow(new IllegalStateException("SYN secret")).when(history).append(any());

        rename("Syn Kept");

        assertThat(storedName()).isEqualTo("Syn Kept");
        assertThat(entries()).extracting(ProfileHistoryEvent::type).containsExactly(ProfileHistoryType.CREATED);
        assertThat(missing()).isEqualTo(missingBefore + 1);
        assertThat(observers.toasts).contains(UserToastRequested.of(UserToastRequested.Severity.WARNING,
                HistoryWriter.TOAST));
        assertThat(output).contains("History entry not written. object=" + owner.profileId()
                + ", kind=user-profile, entry=MODIFIED, attempts=3, error=java.lang.IllegalStateException")
                .doesNotContain("SYN secret");
    }

    @Test
    void aRepetitionSucceeds() {
        doThrow(new IllegalStateException("once")).doCallRealMethod().when(history).append(any());

        rename("Syn Repeated");

        assertThat(entries()).extracting(ProfileHistoryEvent::type).containsExactly(ProfileHistoryType.MODIFIED,
                ProfileHistoryType.CREATED);
        assertThat(missing()).isEqualTo(missingBefore);
        assertThat(observers.toasts).isEmpty();
    }

    @Test
    void aRepeatedEntryIsNeverDoubled() {
        ProfileHistoryEvent entry = new ProfileHistoryEvent(UUID.randomUUID(), owner.profileId(), null,
                ProfileHistoryType.LOCKED, null, Instant.now());
        doCallRealMethod().when(history).append(any());
        history.append(entry);
        history.append(entry);
        assertThat(entries()).hasSize(2);
    }

    @Test
    void anActionThatIsRolledBackWritesNoEntry() {
        observers.actionFails = true;

        assertThatThrownBy(() -> rename("Syn Lost")).hasMessageContaining("action of the test");

        assertThat(storedName()).isEqualTo("Syn");
        assertThat(entries()).extracting(ProfileHistoryEvent::type).containsExactly(ProfileHistoryType.CREATED);
        assertThat(missing()).isEqualTo(missingBefore);
    }

    @Test
    void aTransactionAroundTheUseCaseWritesItsEntryInAnotherThreadAndBlocksNoPool() {
        transactions.executeWithoutResult(status -> rename("Syn Outer"));

        assertThat(storedName()).isEqualTo("Syn Outer");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(entries())
                .extracting(ProfileHistoryEvent::type).startsWith(ProfileHistoryType.MODIFIED));
        assertThat(missing()).isEqualTo(missingBefore);
    }

    @Test
    void anInterruptedPauseEndsTheRepetitions() {
        assertThat(TorgHistoryConfiguration.pause(Duration.ZERO)).isTrue();
        Thread.currentThread().interrupt();
        assertThat(TorgHistoryConfiguration.pause(Duration.ofSeconds(5))).isFalse();
        assertThat(Thread.interrupted()).as("the flag stays for the caller").isTrue();
    }
}
