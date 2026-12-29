/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.in.EditorialCatalog;
import de.paladinsinn.torg.codex.application.port.in.EditorialCatalogException;
import de.paladinsinn.torg.codex.domain.model.ImageReference;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.content.image.ImageCallerResolver;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The images of a record of the editorial catalog, such as the logo of a faction, in the form of its edit page
 * (ADR-025, ADR-042). A new image is stored in the shared image function; the record then refers to it through the shared
 * rules of {@link EditorialCatalog}, in the same change as its texts. If the record refuses the change, the caller
 * deletes the new images again with {@link #discard(Uploads)}. A replaced image stays stored, because another
 * system may still have to read it from its address.
 */
@Component
@RequiredArgsConstructor
class EditorialImageUploads {
    /** The suffix of the name of the file input of an image field. */
    static final String FILE = "File";
    /** The suffix of the name of the check box that removes the image of a field. */
    static final String REMOVE = "Remove";
    private final ImageCommand images;
    private final ImageCallerResolver callers;

    /**
     * Stores the chosen files and collects the removal marks.
     *
     * @param authentication the editor; may be {@code null} if no file is chosen
     * @param fields         the fields of the record
     * @param files          the file parts of the form by name; an empty part counts as no file
     * @param form           the text parts of the form
     * @return the new values of the images and the images that were stored
     * @throws EditorialCatalogException if a file is no valid image; the images stored before are deleted again
     */
    Uploads collect(final Authentication authentication, final List<EditorialCatalog.Field> fields,
                    final Map<String, MultipartFile> files, final MultiValueMap<String, String> form) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<UUID> stored = new ArrayList<>();
        ImageCaller caller = null;
        try {
            for (var field : fields) {
                if (field.kind() != EditorialCatalog.Kind.IMAGE) {
                    continue;
                }
                MultipartFile file = files.get(field.key() + FILE);
                if (file != null && !file.isEmpty()) {
                    if (caller == null) {
                        caller = callers.resolve(authentication, false);
                    }
                    UUID image = upload(field, file, caller);
                    stored.add(image);
                    values.put(field.key(), ImageReference.address(image));
                } else if (form.containsKey(field.key() + REMOVE)) {
                    values.put(field.key(), null);
                }
            }
        } catch (EditorialCatalogException refused) {
            discard(new Uploads(values, stored, caller));
            throw refused;
        }
        return new Uploads(values, stored, caller);
    }

    /**
     * Deletes the new images again, after the record refused the change.
     *
     * @param uploads the result of {@link #collect}
     */
    void discard(final Uploads uploads) {
        uploads.stored().forEach(image -> images.delete(image, uploads.caller().forOwnUpload()));
    }

    /**
     * @param field   the image field of the record
     * @param address the stored address of the image, as {@code /images/<id>}; {@code null} or empty for none
     * @return the shared image field of the field: no framing and no import from other websites (ADR-042)
     */
    static ImageFieldView view(final EditorialCatalog.Field field, final String address) {
        return ImageFieldView.builder().id("image-" + field.key()).fileName(field.key() + FILE)
                .removeName(field.key() + REMOVE).src(address == null || address.isEmpty() ? null : address)
                .previewClass("torg-image-preview codex-image-preview").build();
    }

    private UUID upload(final EditorialCatalog.Field field, final MultipartFile file, final ImageCaller caller) {
        try {
            return images.upload(file.getBytes(), caller).getId();
        } catch (InvalidImageException refused) {
            throw invalid(field, String.join(" ", refused.violations()));
        } catch (IOException unreadable) {
            throw invalid(field, "The file could not be read. Choose it again.");
        }
    }

    private static EditorialCatalogException invalid(final EditorialCatalog.Field field, final String message) {
        return EditorialCatalogException.invalid(List.of(new EditorialCatalog.Issue(field.key(), "image", message)));
    }

    /**
     * The result of {@link #collect}.
     *
     * @param values the new value of each image that the form changes: the address of the new image, or {@code null} to
     *               remove the image
     * @param stored the new images in the image function
     * @param caller the owner of the new images; {@code null} if none was stored
     */
    record Uploads(Map<String, Object> values, List<UUID> stored, ImageCaller caller) {
        /** No change of an image. */
        static final Uploads NONE = new Uploads(Map.of(), List.of(), null);
    }
}
