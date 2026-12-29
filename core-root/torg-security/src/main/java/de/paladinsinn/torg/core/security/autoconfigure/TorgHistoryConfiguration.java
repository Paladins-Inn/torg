/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.service.ProfileHistoryRecorder;
import de.paladinsinn.torg.core.persistence.history.ActingProfile;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import de.paladinsinn.torg.core.security.history.ProfileHistoryListener;
import de.paladinsinn.torg.core.security.security.CurrentProfile;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.UUID;

/**
 * Wires the history of the user profiles and the writer that every application uses for its histories (ADR-053,
 * ADR-064), and the actor of the change log (ADR-066), imported by {@link TorgSecurityAutoConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
public class TorgHistoryConfiguration {
    /** The longest time in seconds of one attempt to write the entries of an event, for example behind a lock. */
    static final int TIMEOUT = 2;

    /** Names the user profile of the current user in the revisions of the change log (ADR-066). */
    @Bean
    @ConditionalOnMissingBean
    ActingProfile torgActingProfile() {
        return CurrentProfile::id;
    }

    @Bean
    HistoryWriter torgHistoryWriter(final ObjectProvider<PlatformTransactionManager> transactionManager,
                                    final ObjectProvider<MeterRegistry> meters,
                                    final ApplicationEventPublisher publisher,
                                    final ObjectProvider<Revisions> revisions) {
        return HistoryWriter.builder()
                .transactions(newTransactions(transactionManager))
                .meters(meters.getIfAvailable(SimpleMeterRegistry::new))
                .toasts(publisher::publishEvent)
                .currentUser(CurrentProfile::is)
                .executor(task -> Thread.ofVirtual().name("torg-history").start(task))
                .pause(TorgHistoryConfiguration::pause)
                .nanoTime(System::nanoTime)
                .revisions(() -> revisions.getObject().current())
                .build();
    }

    @Bean
    ProfileHistoryListener torgProfileHistoryListener(final ProfileHistoryPersistencePort history,
                                                      final HistoryWriter writer) {
        return new ProfileHistoryListener(new ProfileHistoryRecorder(history, UUID::randomUUID), writer);
    }

    /** Looks up the transaction manager when the first entry is written, like the use cases do. */
    private static TransactionOperations newTransactions(final ObjectProvider<PlatformTransactionManager> manager) {
        return new TransactionOperations() {
            @Override
            public <T> T execute(final TransactionCallback<T> action) {
                TransactionTemplate template = new TransactionTemplate(manager.getObject());
                template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                template.setTimeout(TIMEOUT);
                return template.execute(action);
            }
        };
    }

    /**
     * @param duration how long to wait.
     * @return {@code false} if the thread was interrupted, for example at the stop of the application.
     */
    static boolean pause(final Duration duration) {
        try {
            Thread.sleep(duration);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
