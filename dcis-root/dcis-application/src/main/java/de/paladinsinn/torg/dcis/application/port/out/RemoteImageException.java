/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

/**
 * An image could not be downloaded from another website ({@link RemoteImagePort}).
 */
public class RemoteImageException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Why the download failed. */
    public enum Reason {
        /** The URL or a redirect target is no https URL of a public server, or uses a port that is not allowed. */
        FORBIDDEN,
        /** The server cannot be reached, answers too slowly, with an error, or with too many redirects. */
        FAILED,
        /** The image is larger than the size limit of the image function. */
        TOO_LARGE
    }

    /** Why the download failed. */
    private final Reason reason;

    /**
     * @param reason  why the download failed.
     * @param message the English description for the log.
     */
    public RemoteImageException(final Reason reason, final String message) {
        super(message);
        this.reason = reason;
    }

    /**
     * @param reason  why the download failed.
     * @param message the English description for the log.
     * @param cause   the cause.
     */
    public RemoteImageException(final Reason reason, final String message, final Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    /**
     * @return why the download failed.
     */
    public Reason getReason() {
        return reason;
    }
}
