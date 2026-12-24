/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionImagePolicy;

import java.util.Objects;
import java.util.UUID;

/**
 * One change of an image of a faction (ADR-042, ADR-043), built with one of the factory methods.
 *
 * @param kind    the image that changes.
 * @param action  what happens to the image.
 * @param data    the uploaded file for {@link Action#UPLOAD}; {@code null} otherwise.
 * @param url     the https URL for {@link Action#IMPORT}; {@code null} otherwise.
 * @param imageId the uploaded image for {@link Action#ATTACH}; {@code null} otherwise.
 * @param alt     the alternative text of the image; ignored by {@link Action#REMOVE}.
 */
public record FactionImageChange(FactionImageKind kind, Action action, byte[] data, String url, UUID imageId,
                                 String alt) {
    /** What happens to the image. */
    public enum Action {
        /** The image stays; only the alternative text changes. */
        KEEP,
        /** A file is uploaded and stored in the shared image function. */
        UPLOAD,
        /** The server downloads the image from an https URL once and stores a copy. */
        IMPORT,
        /** An image that the caller uploaded to the shared image function before is attached. */
        ATTACH,
        /** The image is removed. */
        REMOVE
    }

    /**
     * @param kind   the image that changes.
     * @param action what happens to the image.
     * @param data   the uploaded file, may be {@code null}.
     * @param url    the URL of an import, may be {@code null}.
     * @param imageId the uploaded image, may be {@code null}.
     * @param alt    the alternative text, may be {@code null}.
     */
    public FactionImageChange {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(action, "action");
        data = data == null ? null : data.clone();
    }

    /**
     * @param kind the image.
     * @param alt  the new alternative text.
     * @return the change that keeps the image and sets its alternative text.
     */
    public static FactionImageChange keep(final FactionImageKind kind, final String alt) {
        return new FactionImageChange(kind, Action.KEEP, null, null, null, alt);
    }

    /**
     * @param kind the image.
     * @param data the uploaded file.
     * @param alt  the alternative text.
     * @return the change that stores an uploaded file.
     */
    public static FactionImageChange upload(final FactionImageKind kind, final byte[] data, final String alt) {
        return new FactionImageChange(kind, Action.UPLOAD, data, null, null, alt);
    }

    /**
     * @param kind the image.
     * @param url  the https URL of the image on another website.
     * @param alt  the alternative text.
     * @return the change that downloads the image once and stores a copy.
     */
    public static FactionImageChange importFrom(final FactionImageKind kind, final String url, final String alt) {
        return new FactionImageChange(kind, Action.IMPORT, null, url, null, alt);
    }

    /**
     * @param kind    the image.
     * @param imageId the image that the caller uploaded to the shared image function.
     * @param alt     the alternative text.
     * @return the change that attaches the uploaded image.
     */
    public static FactionImageChange attach(final FactionImageKind kind, final UUID imageId, final String alt) {
        return new FactionImageChange(kind, Action.ATTACH, null, null, imageId, alt);
    }

    /**
     * @param kind the image.
     * @return the change that removes the image.
     */
    public static FactionImageChange remove(final FactionImageKind kind) {
        return new FactionImageChange(kind, Action.REMOVE, null, null, null, null);
    }

    // A record compares arrays by identity; the data of a change is compared by content, so equal changes are equal.
    @Override
    public boolean equals(final Object other) {
        return other instanceof FactionImageChange that && kind == that.kind && action == that.action
                && java.util.Arrays.equals(data, that.data) && Objects.equals(url, that.url)
                && Objects.equals(imageId, that.imageId) && Objects.equals(alt, that.alt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, action, java.util.Arrays.hashCode(data), url, imageId, alt);
    }

    @Override
    public String toString() {
        return "FactionImageChange(kind=" + kind + ", action=" + action + ", size="
                + (data == null ? 0 : data.length) + ", url=" + FactionImagePolicy.displayed(url) + ", imageId="
                + imageId + ")";
    }
}
