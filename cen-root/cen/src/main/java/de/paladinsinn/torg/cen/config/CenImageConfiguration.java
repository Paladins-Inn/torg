/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * The owner of the images of CEN (ADR-042, ADR-065): the user profile of the editor.
 */
@Configuration(proxyBeanMethods = false)
public class CenImageConfiguration {
    /**
     * @return the owner of an image uploaded through {@code torg.images.upload-path}; an editor without an active profile
     *         owns nothing.
     */
    @Bean
    public ImageCallerResolver cenImageCallerResolver() {
        return (authentication, privileged) -> new ImageCaller(UserProfileAuthority
                .activeProfileId(authentication.getAuthorities()).map(UUID::toString).orElse(null), privileged);
    }
}
