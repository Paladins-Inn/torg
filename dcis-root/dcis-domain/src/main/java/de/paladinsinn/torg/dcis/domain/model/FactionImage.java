/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * An image of a faction (ADR-042, ADR-043): a copy in the shared image function. An image given as URL of another
 * website is downloaded once when it is saved; the source URL is kept for traceability only and is never linked, so a
 * visitor's browser never contacts the other website.
 *
 * @param imageId   the id of the image in the shared image function; never {@code null}.
 * @param sourceUrl the https URL from which the image was imported; {@code null} for an upload.
 * @param alt       the alternative text of the image; {@code null} if none is given.
 */
public record FactionImage(UUID imageId, String sourceUrl, String alt) {
    /**
     * @param imageId   the id of the image.
     * @param sourceUrl the source URL, may be {@code null}.
     * @param alt       the alternative text, may be {@code null}; a blank text counts as none.
     */
    public FactionImage {
        Objects.requireNonNull(imageId, "imageId");
        alt = alt == null || alt.isBlank() ? null : alt.strip();
    }

    /**
     * @param newAlt the new alternative text, may be {@code null}.
     * @return a copy of this image with the new alternative text.
     */
    public FactionImage withAlt(final String newAlt) {
        return new FactionImage(imageId, sourceUrl, newAlt);
    }
}
