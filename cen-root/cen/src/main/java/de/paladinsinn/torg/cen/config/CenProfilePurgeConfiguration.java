/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.profiles.CenProfilePurgeHook;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the purge hook of CEN for closed user profiles (ADR-064, ADR-065). The scheduled job itself comes from
 * {@code torg-security}; {@code cen.profile-purge.*} configures it.
 */
@Configuration(proxyBeanMethods = false)
public class CenProfilePurgeConfiguration {
    /**
     * @param images the images.
     * @return the hook that {@code torg-security} runs before it deletes a profile.
     */
    @Bean
    public CenProfilePurgeHook cenProfilePurgeHook(final ImageCommand images) {
        return new CenProfilePurgeHook(images);
    }
}
