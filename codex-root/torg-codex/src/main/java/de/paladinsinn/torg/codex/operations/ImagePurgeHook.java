/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * The purge hook of the Torg Codex for the uploaded images (ADR-042, ADR-064): the images belong to the editorial content
 * and stay, and their owner becomes {@value ImageCaller#NOBODY} in the transaction of the purge. A failure rolls the
 * purge of the profile back.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "torg.security", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class ImagePurgeHook implements UserProfilePurgeHook {
    private final ImageCommand images;
    private final UserProfilePersistencePort profiles;

    @Override
    public void beforePurge(final UUID profileId) {
        // Transitional: the user name, which an older instance may have stored after the migration (ADR-042). The caller
        // drops a name in the form of an ID, so the images of another profile stay untouched.
        int named = profiles.findById(profileId)
                .map(profile -> new ImageCaller(profileId.toString(), profile.getUserName(), false).legacyName())
                .map(userName -> images.replaceOwner(userName, ImageCaller.NOBODY)).orElse(0);
        int owned = images.replaceOwner(profileId.toString(), ImageCaller.NOBODY);
        log.info("Images of a user profile released for its purge. profile={}, images={}", profileId, named + owned);
    }
}
