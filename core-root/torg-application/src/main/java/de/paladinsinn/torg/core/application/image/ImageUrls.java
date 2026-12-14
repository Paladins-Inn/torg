/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Conversion between an image id and its public URL {@code /images/<uuid>}. */
public final class ImageUrls {
    private static final String PREFIX = "/images/";
    private static final Pattern URL = Pattern.compile(
            "^/images/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$");

    private ImageUrls() {
    }

    public static String urlOf(UUID id) {
        return PREFIX + id;
    }

    /**
     * @param url any string, may be {@code null}
     * @return the id if the url is exactly {@code /images/<uuid>}; empty otherwise
     */
    public static Optional<UUID> idOf(String url) {
        if (url == null) {
            return Optional.empty();
        }
        var matcher = URL.matcher(url);
        return matcher.matches() ? Optional.of(UUID.fromString(matcher.group(1))) : Optional.empty();
    }
}
