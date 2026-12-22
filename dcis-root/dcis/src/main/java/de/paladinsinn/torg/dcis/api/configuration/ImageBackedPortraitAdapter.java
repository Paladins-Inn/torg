/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.extern.slf4j.Slf4j;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Removes uploaded portraits from the shared image function when an operative replaces or loses its portrait.
 * External {@code https://} portraits are not ours and are ignored.
 *
 * <p>The image is deleted on behalf of the owner of the operative, never as a privileged user: the shared image
 * function then refuses to delete an image of another user that was entered as portrait, and that image stays. The
 * shared image function knows its users by their user name (ADR-042), so the adapter reads the user name of the user
 * profile that owns the operative (ADR-056). An operative of the organisation, or one whose owner has no profile
 * anymore, deletes no image.</p>
 */
@Slf4j
public class ImageBackedPortraitAdapter implements OperativePortraitPort {
    private final ImageCommand images;
    private final UserProfilePersistencePort profiles;

    /**
     * @param images   the image use cases.
     * @param profiles the persistence of the user profiles.
     */
    public ImageBackedPortraitAdapter(final ImageCommand images, final UserProfilePersistencePort profiles) {
        this.images = Objects.requireNonNull(images, "images");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    @Override
    public void delete(final String url, final UUID owner) {
        ImageUrls.idOf(url).ifPresent(id -> {
            Optional<String> userName = Optional.ofNullable(owner).flatMap(profiles::findById)
                    .map(UserProfile::getUserName);
            if (userName.isEmpty()) {
                log.info("Portrait image not deleted: the operative has no owner. image={}, owner={}", id, owner);
                return;
            }
            log.debug("Deleting uploaded portrait. image={}, owner={}", id, owner);
            try {
                images.delete(id, new ImageCaller(userName.get(), false));
            } catch (ImageAccessDeniedException e) {
                log.info("Portrait image not deleted: it belongs to another user. image={}, owner={}", id, owner);
            }
        });
    }
}
