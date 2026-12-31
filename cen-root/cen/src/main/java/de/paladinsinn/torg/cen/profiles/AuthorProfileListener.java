/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.cen.application.port.in.ArticleAuthorCommand;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;

import java.util.UUID;

/**
 * Keeps the names of the authors of the articles (ADR-071): a renamed profile renames its author entries in the
 * transaction of the change of the profile, and before the purge of a profile its author entries lose only the reference
 * to the profile. The names stay; they are part of the published articles.
 */
@RequiredArgsConstructor
public class AuthorProfileListener implements UserProfilePurgeHook {
    private final ArticleAuthorCommand authors;

    /**
     * @param event the change of the display name of a profile.
     */
    @EventListener
    public void renamed(final UserProfileRenamed event) {
        authors.profileRenamed(event.profileId(), event.name());
    }

    @Override
    public void beforePurge(final UUID profileId) {
        authors.profilePurged(profileId);
    }
}
