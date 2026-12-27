/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import java.util.regex.Pattern;

/**
 * The acting user of an image use case. The owner of an image is the ID of a user profile, never a user name (ADR-042).
 *
 * <p>A caller without an owner ID, for example a login whose profile could not be stored, owns no image: its uploads get
 * the owner {@value #NOBODY}, which no caller ever matches. So two such callers never share an image.</p>
 *
 * <p><strong>Transitional (ADR-042), to be removed in the release after the first one with owner IDs:</strong>
 * {@code legacyName}. During a rolling update, older instances still store the user name of the caller as owner. Until
 * the follow-up migration replaces these values, the current user name of the caller counts as owner as well.</p>
 *
 * @param ownerId    the ID of the user profile of the caller as text, the owner of its uploads; {@code null} or blank
 *                   for a caller without a profile.
 * @param legacyName transitional: the current user name of the caller; {@code null} or blank for none.
 * @param privileged whether the caller holds a privileged role (ORGA/ADMIN) and may delete foreign images.
 */
public record ImageCaller(String ownerId, String legacyName, boolean privileged) {
    /**
     * The owner of an image that nobody owns: uploaded without a user profile, or by a profile that was purged. The
     * brackets are not possible in a user name of Keycloak.
     */
    public static final String NOBODY = "[deleted]";
    private static final Pattern ID = Pattern.compile("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    /**
     * Treats a blank value and {@value #NOBODY} as absent. A user name in the form of an ID counts as absent as well, so
     * nobody owns or releases the images of a profile by choosing its ID as user name.
     */
    public ImageCaller {
        ownerId = valueOrNull(ownerId);
        legacyName = nameOrNull(legacyName);
    }

    /**
     * A caller without a transitional user name.
     *
     * @param ownerId    the ID of the user profile of the caller; {@code null} for none.
     * @param privileged whether the caller holds a privileged role.
     */
    public ImageCaller(final String ownerId, final boolean privileged) {
        this(ownerId, null, privileged);
    }

    /**
     * @return the owner of the images that the caller uploads; {@value #NOBODY} for a caller without a profile.
     */
    public String uploadOwner() {
        return ownerId == null ? NOBODY : ownerId;
    }

    /**
     * @param owner the stored owner of an image.
     * @return whether the caller owns the image; never for a caller without a profile.
     */
    public boolean owns(final String owner) {
        return ownerId != null && (ownerId.equals(owner) || legacyName != null && legacyName.equals(owner));
    }

    /**
     * The caller for the image that it uploaded in the same request. Without a profile, nothing but the request ties the
     * image to the caller, so it acts as privileged; the ID of the image MUST come from the upload, never from the client.
     *
     * @return this caller, or a privileged one if it has no profile.
     */
    public ImageCaller forOwnUpload() {
        return ownerId == null ? new ImageCaller(null, null, true) : this;
    }

    private static String nameOrNull(final String value) {
        String name = valueOrNull(value);
        return name == null || ID.matcher(name).matches() ? null : name;
    }

    private static String valueOrNull(final String value) {
        return value == null || value.isBlank() || NOBODY.equals(value) ? null : value;
    }
}
