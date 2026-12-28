/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The image of a decision point (ADR-042, ADR-062): the id of an image of the shared image function. The web form and
 * the REST API both choose an image that is stored already, by its id or by its address {@code /images/<id>}; the web
 * form also uploads a new one. {@link #choose(String, List)} is the one place that turns the text of a client into the
 * id of a stored image, so a later import of an image from an external address plugs in here.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecisionPointImages {
    /** The address of an uploaded image below the context path, followed by its id. */
    private static final String IMAGES_PATH = "/images/";
    /** The field of the image in the violations. */
    public static final String FIELD = "image";

    private final ImageQuery images;

    /**
     * @param text       the id of a stored image, its address {@code /images/<id>} with or without context path, or
     *                   blank for no image.
     * @param violations the violations of the request; an unknown image adds {@link Violation#IMAGE_URL}.
     * @return the id of the stored image; empty for no image or an unknown one.
     */
    public Optional<UUID> choose(final String text, final List<Violation> violations) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String value = text.strip();
        int images = value.lastIndexOf(IMAGES_PATH);
        String id = images >= 0 ? value.substring(images + IMAGES_PATH.length()) : value;
        // An external address is no image of the image function; importing it is a later extension of this method.
        if (value.contains("://")) {
            violations.add(Violation.of(FIELD, Violation.IMAGE_URL));
            return Optional.empty();
        }
        try {
            UUID image = UUID.fromString(id);
            if (exists(image)) {
                return Optional.of(image);
            }
        } catch (IllegalArgumentException notAnId) {
            log.debug("Image of a decision point is no id of the image function. value={}", value);
        }
        violations.add(Violation.of(FIELD, Violation.IMAGE_URL));
        return Optional.empty();
    }

    /**
     * @param image the id of an image; {@code null} for none.
     * @return {@code true} if the image function stores the image.
     */
    public boolean exists(final UUID image) {
        return image != null && images.findById(image).isPresent();
    }

    /**
     * @param image       the id of the image; {@code null} for none.
     * @param contextPath the context path of the request.
     * @return the address of the image as the browser loads it; {@code null} without an image.
     */
    public static String url(final UUID image, final String contextPath) {
        return image == null ? null : contextPath + ImageUrls.urlOf(image);
    }
}
