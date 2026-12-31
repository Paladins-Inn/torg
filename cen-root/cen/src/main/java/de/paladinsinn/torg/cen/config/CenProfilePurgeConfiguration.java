/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.application.port.in.ArticleAuthorCommand;
import de.paladinsinn.torg.cen.profiles.AuthorProfileListener;
import de.paladinsinn.torg.cen.profiles.CenProfilePurgeHook;
import de.paladinsinn.torg.cen.profiles.ProfileEditorNames;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the purge hooks of CEN for closed user profiles (ADR-064, ADR-065), the display names of the editors, and the
 * listener of the renamed profiles that keeps the names of the authors (ADR-071). The scheduled job itself comes from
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

    /**
     * @param authors the use case of the authors of the articles.
     * @return the hook and listener that keep the names of the authors (ADR-071).
     */
    @Bean
    public AuthorProfileListener cenAuthorProfileListener(final ArticleAuthorCommand authors) {
        return new AuthorProfileListener(authors);
    }

    /**
     * @param profiles the user profiles of torg-security.
     * @return the display names of the editors.
     */
    @Bean
    public ProfileEditorNames cenEditorNames(final UserProfilePersistencePort profiles) {
        return new ProfileEditorNames(profiles);
    }
}
