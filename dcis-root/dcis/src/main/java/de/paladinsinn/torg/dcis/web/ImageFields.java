/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.image.ImageAccessDeniedException;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.content.image.web.ImageFramingForm;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.support.ImageCallers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * The image field of the forms (the shared fragment {@code torg/images/imageField.jte}, views from
 * {@link ImageFieldViews}): the portrait of an operative and the title image of a mission, a report, and a note to
 * operatives. A form sends an external URL, an uploaded file, or the wish to remove the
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
            UUID uploaded = images.upload(file.getBytes(), ImageCallers.of(caller)).getId();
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
     * Like {@link #resolve(String, MultipartFile, boolean, OperativeCaller, List)}, and stores the framing that the
     * shared image field sent with the inputs {@code <field>Framing*} (ADR-042): for the uploaded image, else for the
     * unchanged stored image {@code /images/<id>}, which the form previews. Another stored image whose address the user
     * typed keeps its own framing. Without framing inputs (no JavaScript) the stored framing stays. A framing of an
     * image of another user is ignored, because the image function refuses it.
     *
     * @param field  the prefix of the input names, for example {@code image} or {@code portrait}.
     * @param before the stored URL of the data object, which the form previews; {@code null} for none.
     * @param url    the submitted URL; blank for none.
     * @param file   the uploaded file, if any.
     * @param remove whether the user removes the image.
     * @param caller the user.
     * @param errors the errors of the form.
     * @return the chosen image.
     */
    public Image resolve(final String field, final String before, final String url, final MultipartFile file,
                         final boolean remove, final OperativeCaller caller, final List<String> errors) {
        Image image = resolve(url, file, remove, caller, errors);
        Optional.ofNullable(image.uploaded())
                .or(() -> image.url() != null && image.url().equals(before) ? ImageUrls.idOf(before) : Optional.empty())
                .ifPresent(target -> frame(field, target, image.uploaded() != null, caller));
        return image;
    }

    /**
     * Stores the framing that the shared image field sent with the inputs {@code <field>Framing*} (ADR-042). Without
     * framing inputs (no JavaScript) the stored framing stays. A framing of an image of another user is ignored, because
     * the image function refuses it.
     *
     * @param field    the prefix of the input names, for example {@code image} or {@code symbol}.
     * @param target   the image: the one that the field previews.
     * @param uploaded whether this request uploaded the image.
     * @param caller   the user.
     */
    public void frame(final String field, final UUID target, final boolean uploaded, final OperativeCaller caller) {
        Optional<ImageFraming> framing = currentParameters()
                .flatMap(parameters -> ImageFramingForm.read(parameters, field + "Framing"));
        if (framing.isEmpty()) {
            return;
        }
        try {
            images.frame(target, framing.get(), uploaded ? ImageCallers.of(caller).forOwnUpload()
                    : ImageCallers.of(caller));
            log.debug("Image framed. image={}, mode={}, caller={}", target, framing.get().mode(), caller.logId());
        } catch (ImageAccessDeniedException foreign) {
            log.info("Framing of a foreign image ignored. image={}, caller={}", target, caller.logId());
        }
    }

    /** @return the parameters of the current request; empty outside a request. */
    private static Optional<Function<String, String>> currentParameters() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? Optional.of(attributes.getRequest()::getParameter) : Optional.empty();
    }

    /**
     * Deletes the image uploaded by a rejected form.
     *
     * @param image  the image the form chose.
     * @param caller the user.
     */
    public void discard(final Image image, final OperativeCaller caller) {
        if (image.uploaded() != null) {
            images.delete(image.uploaded(), ImageCallers.of(caller).forOwnUpload());
            log.debug("Image of a rejected form deleted. image={}, caller={}", image.uploaded(), caller.logId());
        }
    }
}
