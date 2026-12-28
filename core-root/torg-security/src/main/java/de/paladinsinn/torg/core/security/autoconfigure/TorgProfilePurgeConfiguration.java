/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.out.ProfilePurgeCleanup;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeSchedule;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the scheduled purge of closed user profiles (ADR-064), imported by {@link TorgSecurityAutoConfiguration}. The
 * schedule runs in every replica of a web application; a command-line job of an application has the job but no schedule.
 */
@Configuration(proxyBeanMethods = false)
public class TorgProfilePurgeConfiguration {
    /**
     * @param accounts the account lifecycle.
     * @param cleanups the steps of the application at the end of a run.
     * @param clock    the clock of the application, otherwise UTC.
     * @return one run of the purge.
     */
    @Bean
    ProfilePurgeJob torgProfilePurgeJob(final AccountLifecycle accounts,
                                        final ObjectProvider<ProfilePurgeCleanup> cleanups,
                                        final ObjectProvider<Clock> clock) {
        return new ProfilePurgeJob(accounts, cleanups.orderedStream().toList(),
                clock.getIfAvailable(Clock::systemUTC));
    }

    /**
     * On by default, because the data protection concept requires the deletion after the retention.
     *
     * @param job        the purge.
     * @param properties the schedule.
     * @return the running schedule, off with {@code torg.security.profile-purge.enabled=false}; the context closes it
     *         at shutdown.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnWebApplication
    @ConditionalOnProperty(prefix = TorgSecurityProperties.PREFIX + ".profile-purge", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    ProfilePurgeSchedule torgProfilePurgeSchedule(final ProfilePurgeJob job, final TorgSecurityProperties properties) {
        return new ProfilePurgeSchedule(job, properties.getProfilePurge().getCron());
    }
}
