/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.UUID;

/**
 * Driven port: the stored images of the portraits of operatives and of the title images of missions, reports, and
 * notes to operatives (ADR-042).
 */
public interface OperativePortraitPort {
    /**
     * Deletes the image behind a portrait or title image url; only own uploads ({@code /images/<uuid>}) are deleted,
     * external urls are ignored. An uploaded image is deleted only if it belongs to the given owner, so a foreign
     * image entered as url is never deleted.
     *
     * @param url   the image url.
     * @param owner the id of the user profile on whose behalf the image is deleted: the owner of the operative, the
     *              commander of the report, or the user who changes a mission or a note; {@code null} for a data
     *              object of the organisation, whose uploaded image belongs to nobody and is never deleted.
     */
    void delete(String url, UUID owner);

    /**
     * Tells whether an uploaded image belongs to a user profile, so that a data object attaches only an image of the
     * caller or of the owner of the object (ADR-042).
     *
     * @param url   the image url.
     * @param owner the id of a user profile; {@code null} owns nothing.
     * @return {@code true} if the url is an uploaded image ({@code /images/<uuid>}) that exists and that the user of
     *         the profile uploaded; {@code false} otherwise, also for an external url.
     */
    boolean isUploadedBy(String url, UUID owner);

    /**
     * Removes a user profile from every image that it uploaded, in the transaction of the caller, before the profile is
     * purged (ADR-064). The images stay, and nobody owns them afterwards.
     *
     * @param owner the id of the user profile, which still exists.
     * @return the number of images that lost their owner.
     */
    int releaseOwner(UUID owner);
}
