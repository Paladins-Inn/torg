/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;

import java.util.Optional;
import java.util.UUID;

/**
 * Driven port: the images of the factions in the shared image function (ADR-042).
 */
public interface FactionImageStorePort {
    /**
     * Stores an image that the use case has already checked against the rules of the image function.
     *
     * @param data     the image.
     * @param uploader the caller, whose user profile owns the stored image.
     * @return the id of the stored image.
     */
    UUID store(byte[] data, OperativeCaller uploader);

    /**
     * @param id     the id of an image.
     * @param caller the caller, to tell whether its user profile uploaded the image.
     * @return the stored image; empty if it does not exist.
     */
    Optional<StoredImage> find(UUID id, OperativeCaller caller);

    /**
     * Deletes an image as a privileged user; a missing image is ignored.
     *
     * @param id     the id of the image.
     * @param caller the caller.
     */
    void delete(UUID id, OperativeCaller caller);

    /**
     * An image of the shared image function.
     *
     * @param own  whether the caller uploaded the image; never for a caller without a user profile.
     * @param data the image.
     */
    record StoredImage(boolean own, byte[] data) {
        @Override
        public boolean equals(final Object other) {
            return other instanceof StoredImage that && own == that.own
                    && java.util.Arrays.equals(data, that.data);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(own, java.util.Arrays.hashCode(data));
        }

        @Override
        public String toString() {
            return "StoredImage(own=" + own + ", size=" + (data == null ? 0 : data.length) + ")";
        }
    }
}
