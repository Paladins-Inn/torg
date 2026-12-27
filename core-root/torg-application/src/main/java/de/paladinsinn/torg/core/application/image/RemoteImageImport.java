/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

/**
 * Downloads an image from another website once (ADR-042), guarded against server-side request forgery. The adapter of
 * {@code torg-content} exists only if the application enables the import ({@code torg.images.remote-import.enabled})
 * and has Apache HttpClient 5 on its class path. The type of the image is not trusted: the caller checks the bytes
 * like an upload, for example with {@link ImageCommand#upload}.
 */
@FunctionalInterface
public interface RemoteImageImport {
    /**
     * @param url the https URL of the image.
     * @return the downloaded bytes, at most the size limit of the image function.
     * @throws RemoteImageImportException if the URL is not allowed, the download fails, or the image is too large.
     */
    byte[] fetch(String url);
}
