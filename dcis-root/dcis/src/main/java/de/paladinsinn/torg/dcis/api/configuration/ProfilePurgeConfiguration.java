/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.dcis.api.profiles.DcisProfilePurgeHook;
import de.paladinsinn.torg.dcis.api.profiles.FormerProfilePurgeHook;
import de.paladinsinn.torg.dcis.api.profiles.ProfilePurgeJob;
import de.paladinsinn.torg.dcis.api.profiles.ProfilePurgeProperties;
import de.paladinsinn.torg.dcis.api.profiles.ProfilePurgeSchedule;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.application.service.ProfilePurgeService;
import de.paladinsinn.torg.dcis.application.service.TitleImages;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaFormerProfileAdapter;
import de.paladinsinn.torg.dcis.data.adapter.out.persistence.JpaProfileReferenceAdapter;
import jakarta.persistence.EntityManager;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the purge of closed user profiles (ADR-064): the purge hook of the DCIS, which pseudonymizes the DCIS data of
 * a profile before {@code torg-security} deletes it (ADR-041, ADR-053), the purge hook that deletes the copy of the
 * profile in the former tables, and the scheduled job that purges the due
 * profiles one by one ({@code dcis.profile-purge.*}).
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProfilePurgeProperties.class)
public class ProfilePurgeConfiguration {
    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param entityManager the entity manager of the DCIS schema.
     * @return the adapter that releases the references to a profile before its purge.
     */
    @Bean
    public JpaProfileReferenceAdapter profileReferenceAdapter(final EntityManager entityManager) {
        return new JpaProfileReferenceAdapter(entityManager);
    }

    /**
     * @param operatives  the persistence of the operatives.
     * @param titleImages the rules of the portraits (ADR-042).
     * @param events      the publisher of the domain events; its listeners write the history.
     * @param references  the other references to a profile.
     * @param dcisClock   the clock.
     * @return the use case that prepares the DCIS for the purge of a profile ({@code ProfilePurgeCommand}).
     */
    @Bean
    public ProfilePurgeService profilePurgeService(
            final OperativePersistencePort operatives, final TitleImages titleImages, final DcisEventPort events,
            final ProfileReferencePort references, final Clock dcisClock) {
        return new ProfilePurgeService(operatives, titleImages, events, references, dcisClock);
    }

    /**
     * @param command the use case that prepares the DCIS for the purge.
     * @return the purge hook that {@code torg-security} runs before it deletes a profile.
     */
    @Bean
    public DcisProfilePurgeHook dcisProfilePurgeHook(final ProfilePurgeCommand command) {
        return new DcisProfilePurgeHook(command);
    }

    /**
     * Registered as bean so its {@code @Transactional} methods are proxied.
     *
     * @param entityManager the entity manager of the DCIS schema.
     * @return the adapter that deletes the copies of user profiles in the former tables of the DCIS.
     */
    @Bean
    public JpaFormerProfileAdapter formerProfileAdapter(final EntityManager entityManager) {
        return new JpaFormerProfileAdapter(entityManager);
    }

    /**
     * @param formerProfiles the former tables of the DCIS.
     * @return the purge hook that deletes the former copy of a profile together with the profile.
     */
    @Bean
    public FormerProfilePurgeHook formerProfilePurgeHook(final FormerProfilePort formerProfiles) {
        return new FormerProfilePurgeHook(formerProfiles);
    }

    /**
     * @param accounts       the account lifecycle of {@code torg-security}.
     * @param formerProfiles the former tables of the DCIS.
     * @param dcisClock      the clock.
     * @return one run of the purge.
     */
    @Bean
    public ProfilePurgeJob profilePurgeJob(final AccountLifecycle accounts, final FormerProfilePort formerProfiles,
                                           final Clock dcisClock) {
        return new ProfilePurgeJob(accounts, formerProfiles, dcisClock);
    }

    /**
     * Off with {@code dcis.profile-purge.enabled=false}.
     *
     * @param job        the purge.
     * @param properties the schedule.
     * @return the running schedule; the context closes it at shutdown.
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "dcis.profile-purge", name = "enabled", havingValue = "true",
            matchIfMissing = true)
    public ProfilePurgeSchedule profilePurgeSchedule(final ProfilePurgeJob job,
                                                     final ProfilePurgeProperties properties) {
        return new ProfilePurgeSchedule(job, properties.getCron());
    }
}
