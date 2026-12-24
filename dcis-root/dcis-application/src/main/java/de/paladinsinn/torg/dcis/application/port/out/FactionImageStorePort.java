/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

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
     * @param uploader the user name of the caller, the owner of the stored image.
     * @return the id of the stored image.
     */
    UUID store(byte[] data, String uploader);

    /**
     * @param id the id of an image.
     * @return the stored image; empty if it does not exist.
     */
    Optional<StoredImage> find(UUID id);

    /**
     * Deletes an image as a privileged user; a missing image is ignored.
     *
     * @param id     the id of the image.
     * @param caller the user name of the caller.
     */
    void delete(UUID id, String caller);

    /**
     * An image of the shared image function.
     *
     * @param owner the user name of the user who uploaded the image.
     * @param data  the image.
     */
    record StoredImage(String owner, byte[] data) {
        @Override
        public boolean equals(final Object other) {
            return other instanceof StoredImage that && java.util.Objects.equals(owner, that.owner)
                    && java.util.Arrays.equals(data, that.data);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(owner, java.util.Arrays.hashCode(data));
        }

        @Override
        public String toString() {
            return "StoredImage(owner=" + owner + ", size=" + (data == null ? 0 : data.length) + ")";
        }
    }
}
