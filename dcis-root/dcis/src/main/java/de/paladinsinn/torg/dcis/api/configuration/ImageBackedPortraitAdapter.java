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
import lombok.extern.slf4j.Slf4j;

/**
 * Removes uploaded portraits from the shared image function when an operative replaces or loses its portrait.
 * External {@code https://} portraits are not ours and are ignored.
 *
 * <p>The image is deleted on behalf of the owner of the operative, never as a privileged user: the shared image
 * function then refuses to delete an image of another user that was entered as portrait, and that image stays.</p>
 */
@Slf4j
public class ImageBackedPortraitAdapter implements OperativePortraitPort {
    private final ImageCommand images;

    /**
     * @param images the image use cases.
     */
    public ImageBackedPortraitAdapter(final ImageCommand images) {
        this.images = images;
    }

    @Override
    public void delete(final String url, final String owner) {
        ImageUrls.idOf(url).ifPresent(id -> {
            log.debug("Deleting uploaded portrait. image={}, owner={}", id, owner);
            try {
                images.delete(id, new ImageCaller(owner, false));
            } catch (ImageAccessDeniedException e) {
                log.info("Portrait image not deleted: it belongs to another user. image={}, owner={}", id, owner);
            }
        });
    }
}
