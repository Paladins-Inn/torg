/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.domain.image.Image;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.UUID;

/**
 * Removes uploaded portraits and title images from the shared image function when an operative replaces or loses
 * its portrait, or a mission, a report, or a note to operatives replaces or loses its title image. External
 * {@code https://} images are not ours and are ignored.
 *
 * <p>The image is deleted on behalf of the owner of the operative, never as a privileged user: the shared image
 * function then refuses to delete an image of another user that was entered as portrait, and that image stays. The user
 * profile owns the image (ADR-042, ADR-056). An operative of the organisation, or one whose owner has no profile
 * anymore, deletes no image.</p>
 *
 * <p>Transitional (ADR-042), to be removed with {@code ImageCaller.legacyName}: the adapter also reads the user name of
 * the profile, because older instances store it as owner during a rolling update.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class ImageBackedPortraitAdapter implements OperativePortraitPort {
    @NonNull
    private final ImageCommand images;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final ImageQuery query;

    @Override
    public boolean isUploadedBy(final String url, final UUID owner) {
        Optional<ImageCaller> user = userOf(owner);
        return user.isPresent() && ImageUrls.idOf(url).flatMap(query::findById)
                .filter(image -> user.get().owns(image.getOwner())).isPresent();
    }

    @Override
    public void delete(final String url, final UUID owner) {
        ImageUrls.idOf(url).ifPresent(id -> {
            Optional<ImageCaller> user = userOf(owner);
            if (user.isEmpty()) {
                log.info("Image not deleted: the data object has no owner. image={}, owner={}", id, owner);
                return;
            }
            log.debug("Deleting uploaded image. image={}, owner={}", id, owner);
            try {
                images.delete(id, user.get());
            } catch (ImageAccessDeniedException e) {
                log.info("Image not deleted: it belongs to another user. image={}, owner={}", id, owner);
            }
        });
    }

    @Override
    public void handOver(final String url, final UUID former, final UUID owner) {
        ImageUrls.idOf(url).ifPresent(id -> userOf(former).ifPresent(user -> {
            boolean handedOver = images.handOver(id, user, owner.toString());
            log.debug("Handed an uploaded image over. image={}, former={}, owner={}, changed={}", id, former, owner,
                    handedOver);
        }));
    }

    @Override
    public Optional<String> copy(final String url, final UUID former, final UUID owner) {
        Optional<ImageCaller> user = userOf(former);
        return ImageUrls.idOf(url).flatMap(query::findById)
                .filter(image -> user.isPresent() && user.get().owns(image.getOwner()))
                .map(image -> copyOf(image, new ImageCaller(owner.toString(), false)));
    }

    private String copyOf(final Image image, final ImageCaller owner) {
        UUID copy = images.upload(image.getData(), owner).getId();
        if (image.getFraming() != null) {
            images.frame(copy, image.getFraming(), owner);
        }
        log.debug("Copied an uploaded image. image={}, copy={}, owner={}", image.getId(), copy, owner.ownerId());
        return ImageUrls.urlOf(copy);
    }

    @Override
    public int releaseOwner(final UUID owner) {
        // Transitional: the user name, which an older instance may have stored after the migration (ADR-042). The caller
        // drops a name in the form of an ID, so the images of another profile stay untouched.
        int named = userOf(owner).map(ImageCaller::legacyName)
                .map(userName -> images.replaceOwner(userName, ImageCaller.NOBODY)).orElse(0);
        return named + images.replaceOwner(owner.toString(), ImageCaller.NOBODY);
    }

    /** The unprivileged user of a profile; empty without a profile. */
    private Optional<ImageCaller> userOf(final UUID owner) {
        return Optional.ofNullable(owner).flatMap(profiles::findById)
                .map(profile -> new ImageCaller(owner.toString(), profile.getUserName(), false));
    }
}
