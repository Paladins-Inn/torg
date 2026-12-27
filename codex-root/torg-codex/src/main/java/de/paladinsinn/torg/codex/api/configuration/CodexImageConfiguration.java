/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;

import java.util.UUID;

/**
 * The owner of the images of the Torg Codex (ADR-042): the user profile of the caller.
 */
@Configuration(proxyBeanMethods = false)
class CodexImageConfiguration {
    @Bean
    ImageCallerResolver codexImageCallerResolver() {
        return CodexImageConfiguration::imageCaller;
    }

    /** The name of the principal is transitional: it owns the images that older instances store in a rolling update. */
    static ImageCaller imageCaller(final Authentication authentication, final boolean privileged) {
        return new ImageCaller(UserProfileAuthority.activeProfileId(authentication.getAuthorities())
                .map(UUID::toString).orElse(null), authentication.getName(), privileged);
    }
}
