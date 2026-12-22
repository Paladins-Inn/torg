/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * The image field of the forms ({@code fragments/imageField.jte}): the portrait of an operative and the title image of a
 * mission, a report, and a note to operatives. A form sends an external URL, an uploaded file, or the wish to remove the
 * image. An upload goes to the shared image function (ADR-042) and replaces the URL; the image policy of the image
 * function limits type and size. If the form is rejected afterwards, {@link #discard(Image, OperativeCaller)} deletes
 * the uploaded image again, so no orphan stays behind.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImageFields {
    private final ImageCommand images;
    private final MessageLocalizer t;

    /**
     * The image a form chose.
     *
     * @param url      the URL to store; {@code null} for no image.
     * @param uploaded the id of the image uploaded by this request; {@code null} if nothing was uploaded.
     */
    public record Image(String url, UUID uploaded) {
    }

    /**
     * @param url    the submitted URL; blank for none.
     * @param file   the uploaded file, if any.
     * @param remove whether the user removes the image; the URL and the file are ignored then.
     * @param caller the user.
     * @param errors the errors of the form; an invalid upload adds one, and the submitted URL stays.
     * @return the chosen image.
     */
    public Image resolve(final String url, final MultipartFile file, final boolean remove,
                         final OperativeCaller caller, final List<String> errors) {
        if (remove) {
            return new Image(null, null);
        }
        String chosen = PageSupport.blankToNull(url);
        if (file == null || file.isEmpty()) {
            return new Image(chosen, null);
        }
        try {
            UUID uploaded = images.upload(file.getBytes(), imageCaller(caller)).getId();
            log.debug("Image uploaded for a form. image={}, caller={}", uploaded, caller.logId());
            return new Image(ImageUrls.urlOf(uploaded), uploaded);
        } catch (InvalidImageException | IOException invalid) {
            // An unreadable upload is answered like an invalid image: the user chooses the file again.
            log.info("Image upload rejected. reason={}, caller={}", invalid.getMessage(), caller.logId());
            errors.add(t.text("error.image-invalid"));
            return new Image(chosen, null);
        }
    }

    /**
     * Deletes the image uploaded by a rejected form.
     *
     * @param image  the image the form chose.
     * @param caller the user.
     */
    public void discard(final Image image, final OperativeCaller caller) {
        if (image.uploaded() != null) {
            images.delete(image.uploaded(), imageCaller(caller));
            log.debug("Image of a rejected form deleted. image={}, caller={}", image.uploaded(), caller.logId());
        }
    }

    private static ImageCaller imageCaller(final OperativeCaller caller) {
        return new ImageCaller(caller.name(), caller.isPrivileged());
    }
}
