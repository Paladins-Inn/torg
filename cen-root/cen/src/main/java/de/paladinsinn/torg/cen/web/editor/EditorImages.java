/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.InvalidImageException;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.core.application.image.RemoteImageImportException;
import de.paladinsinn.torg.core.content.image.web.ImageFramingForm;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The images of the editing page in the shared image function (ADR-042, ADR-065): a new image comes as file or from the
 * address of another website, which the server downloads once. An image belongs to one article: every editor of the
 * faction of the article MAY frame and remove it, whoever uploaded it. The callers check the scope of the editor first.
 */
@Slf4j
@Component
public class EditorImages {
    /** The name of the file input of a new image. */
    static final String FILE = "newImageFile";
    /** The name of the URL input of a new image. */
    static final String URL = "newImageUrl";
    /** The prefix of the names of the framing inputs of a new image. */
    static final String NEW_FRAMING = "newImageFraming";
    /** The largest difference of two framings that only comes from the rounding of the form (percent, one decimal). */
    private static final double ROUNDING = 0.0006;

    private final ImageCommand command;
    private final ImageQuery query;
    private final RemoteImageImport remote;
    private final ArticleEventPort events;

    /**
     * @param command the write use cases of the images.
     * @param query   the read use case of the images.
     * @param remote  the import from other websites, if it is enabled.
     * @param events  the events of the changes of the articles.
     */
    public EditorImages(final ImageCommand command, final ImageQuery query,
                        final ObjectProvider<RemoteImageImport> remote, final ArticleEventPort events) {
        this.command = Objects.requireNonNull(command, "command");
        this.query = Objects.requireNonNull(query, "query");
        this.remote = remote.getIfAvailable();
        this.events = Objects.requireNonNull(events, "events");
    }

    /**
     * A new image of a form.
     *
     * @param file    the file; {@code null} for none.
     * @param url     the address on another website; empty for none.
     * @param framing the framing; {@code null} for none.
     */
    record NewImage(MultipartFile file, String url, ImageFraming framing) {
        /**
         * @return whether the form holds an image.
         */
        boolean isPresent() {
            return file != null || !url.isEmpty();
        }
    }

    /**
     * @return whether the page offers the address of an image on another website.
     */
    boolean urlImport() {
        return remote != null;
    }

    /**
     * @param request the request.
     * @return the new image of the form.
     */
    static NewImage read(final HttpServletRequest request) {
        MultipartHttpServletRequest multipart =
                WebUtils.getNativeRequest(request, MultipartHttpServletRequest.class);
        MultipartFile file = multipart == null ? null : multipart.getFile(FILE);
        return new NewImage(file == null || file.isEmpty() ? null : file,
                Objects.toString(request.getParameter(URL), "").strip(),
                ImageFramingForm.read(request::getParameter, NEW_FRAMING).orElse(null));
    }

    /**
     * Stores a new image with its framing.
     *
     * @param image the image of the form.
     * @param owner the ID of the user profile of the editor; {@code null} without a profile.
     * @return the id of the stored image.
     * @throws ImageInputException if there is no image, or it is refused.
     */
    UUID store(final NewImage image, final String owner) {
        if (!image.isPresent()) {
            throw new ImageInputException(FieldError.NEW_IMAGE_FILE, "editor.error.image-missing", null);
        }
        ImageCaller caller = new ImageCaller(owner, false);
        String field = image.file() != null ? FieldError.NEW_IMAGE_FILE : FieldError.NEW_IMAGE_URL;
        try {
            byte[] data = image.file() != null ? image.file().getBytes() : fetch(image.url());
            UUID stored = command.upload(data, caller).getId();
            if (image.framing() != null) {
                command.frame(stored, image.framing(), caller.forOwnUpload());
            }
            return stored;
        } catch (InvalidImageException | IOException refused) {
            log.info("Image of an editor refused. reason={}", refused.getMessage());
            throw new ImageInputException(field, "editor.error.image-invalid", refused);
        }
    }

    private byte[] fetch(final String url) {
        if (remote == null) {
            throw new ImageInputException(FieldError.NEW_IMAGE_FILE, "editor.error.image-missing", null);
        }
        try {
            return remote.fetch(url);
        } catch (RemoteImageImportException refused) {
            log.info("Image import of an editor refused. reason={}", refused.getReason());
            throw new ImageInputException(FieldError.NEW_IMAGE_URL, switch (refused.getReason()) {
                case FORBIDDEN -> "editor.error.image-url-forbidden";
                case FAILED -> "editor.error.image-url-failed";
                case TOO_LARGE -> "editor.error.image-invalid";
            }, refused);
        }
    }

    /**
     * Stores the changed framings of the images of an article. The caller checked the scope of the editor. The shared image
     * function knows no article, so this class publishes the change of the article.
     *
     * @param article  the id of the article.
     * @param framings the framings of the form by image, only of images of the article.
     * @param editor   the ID of the user profile of the editor; {@code null} without a profile.
     */
    void frame(final UUID article, final Map<UUID, ImageFraming> framings, final String editor) {
        framings.forEach((image, framing) -> {
            if (isChanged(image, framing)) {
                command.frame(image, framing, new ImageCaller(editor, true));
                events.publish(new ArticleChanged(article, ArticleChanged.Change.SAVED));
            }
        });
    }

    /**
     * @param framings the framings of the form by image.
     * @return whether the form holds a framing that differs from the stored one.
     */
    boolean anyChanged(final Map<UUID, ImageFraming> framings) {
        return framings.entrySet().stream().anyMatch(entry -> isChanged(entry.getKey(), entry.getValue()));
    }

    private boolean isChanged(final UUID image, final ImageFraming framing) {
        ImageFraming stored = framing(image);
        return stored.mode() != framing.mode() || differ(stored.focalX(), framing.focalX())
                || differ(stored.focalY(), framing.focalY()) || differ(stored.cropX(), framing.cropX())
                || differ(stored.cropY(), framing.cropY()) || differ(stored.cropWidth(), framing.cropWidth())
                || differ(stored.cropHeight(), framing.cropHeight());
    }

    private static boolean differ(final Double first, final Double second) {
        return first == null || second == null ? !Objects.equals(first, second)
                : Math.abs(first - second) > ROUNDING;
    }

    /**
     * @param image the id of an image.
     * @return its framing; the centre without one.
     */
    ImageFraming framing(final UUID image) {
        return query.findDetails(image).map(found -> found.getFraming()).orElse(ImageFraming.CENTRE);
    }

    /**
     * Deletes an image that no article has any more. The caller checked the scope of the editor.
     *
     * @param image  the id of the image.
     * @param editor the ID of the user profile of the editor; {@code null} without a profile.
     */
    void delete(final UUID image, final String editor) {
        command.delete(image, new ImageCaller(editor, true));
    }

    /**
     * Deletes the images of deleted articles. A failure for one image never stops the others: the articles are gone already,
     * so the image only stays without an article.
     *
     * @param deleted the ids of the images.
     * @param editor  the ID of the user profile of the editor; {@code null} without a profile.
     */
    void deleteAll(final Collection<UUID> deleted, final String editor) {
        for (UUID image : deleted) {
            try {
                delete(image, editor);
            } catch (RuntimeException failure) {
                log.warn("Image of a deleted article stays. image={}", image, failure);
            }
        }
    }
}
