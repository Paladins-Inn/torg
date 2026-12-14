/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

/** The caller is neither the owner of the image nor privileged. */
public class ImageAccessDeniedException extends RuntimeException {
    public ImageAccessDeniedException(String message) {
        super(message);
    }
}
