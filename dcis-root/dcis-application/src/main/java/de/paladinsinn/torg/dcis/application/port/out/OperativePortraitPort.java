/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.UUID;

/**
 * Driven port: the stored portrait images.
 */
public interface OperativePortraitPort {
    /**
     * Deletes the image behind a portrait url; only own uploads ({@code /images/<uuid>}) are deleted, external
     * urls are ignored. An uploaded image is deleted only if it belongs to the owner of the operative, so a foreign
     * image entered as portrait is never deleted.
     *
     * @param url   the portrait url.
     * @param owner the id of the user profile that owns the operative; {@code null} for an operative of the
     *              organisation, whose uploaded image belongs to nobody and is never deleted.
     */
    void delete(String url, UUID owner);
}
