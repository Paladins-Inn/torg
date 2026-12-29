/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Conversion between the id of an image of the shared image function (ADR-042) and its canonical public address
 * {@code /images/<uuid>}, with the UUID in lower case.
 */
public final class ImageReference {
    private static final String PREFIX = "/images/";
    private static final Pattern ADDRESS = Pattern.compile(
            "/images/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private ImageReference() {
    }

    /**
     * Returns the public address of an image.
     *
     * @param image the id of the image, or {@code null} for none
     * @return the address, or {@code null} for none
     */
    public static String address(final UUID image) {
        return image == null ? null : PREFIX + image;
    }

    /**
     * Reads the id from a public address.
     *
     * @param address any text, may be {@code null}
     * @return the id if the text is exactly a canonical address, otherwise empty
     */
    public static Optional<UUID> parse(final String address) {
        if (address == null) {
            return Optional.empty();
        }
        var matcher = ADDRESS.matcher(address);
        return matcher.matches() ? Optional.of(UUID.fromString(matcher.group(1))) : Optional.empty();
    }
}
