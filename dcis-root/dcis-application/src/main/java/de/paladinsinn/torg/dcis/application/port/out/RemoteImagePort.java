/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

/**
 * Driven port: downloads an image from another website once, when a faction image is saved (ADR-042). The adapter
 * guards against server-side request forgery: only https URLs of public servers, every resolved address and every
 * redirect checked, the connection pinned to the checked address, a limit on redirects, short timeouts, and the size
 * limit of the image function. The type of the image is checked afterwards like an upload.
 */
public interface RemoteImagePort {
    /**
     * @param url the https URL of the image.
     * @return the downloaded bytes, at most the size limit of the image function.
     * @throws RemoteImageException if the URL is not allowed, the download fails, or the image is too large.
     */
    byte[] fetch(String url);
}
