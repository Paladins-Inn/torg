/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.profiles.CenProfilePurgeHook;
import de.paladinsinn.torg.cen.profiles.ProfilePurgeJob;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the purge of closed user profiles (ADR-064, ADR-065): the purge hook of CEN and the scheduled job
 * ({@code cen.profile-purge.*}).
 */
@Configuration(proxyBeanMethods = false)
public class CenProfilePurgeConfiguration {
    /**
     * @param profiles the user profiles.
     * @param images   the images.
     * @return the hook that {@code torg-security} runs before it deletes a profile.
     */
    @Bean
    public CenProfilePurgeHook cenProfilePurgeHook(final UserProfilePersistencePort profiles,
                                                   final ImageCommand images) {
        return new CenProfilePurgeHook(profiles, images);
    }

    /**
     * On by default, because the data protection concept requires the deletion after the retention.
     *
     * @param accounts the account lifecycle of {@code torg-security}.
     * @return the scheduled job; off with {@code cen.profile-purge.enabled=false}.
     */
    @Bean
    @ConditionalOnProperty(prefix = "cen.profile-purge", name = "enabled", havingValue = "true", matchIfMissing = true)
    public ProfilePurgeJob cenProfilePurgeJob(final AccountLifecycle accounts) {
        return new ProfilePurgeJob(accounts);
    }
}
