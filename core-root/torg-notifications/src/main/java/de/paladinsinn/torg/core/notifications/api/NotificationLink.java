/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * A typed link value for a message template. Only {@code https} links with a host are allowed; the templating also
 * checks the host against the configured hosts (ADR-055).
 *
 * @param url the absolute {@code https} URL
 */
public record NotificationLink(String url) {
    public NotificationLink {
        URI uri;
        try {
            uri = new URI(Texts.requireText(url, "url"));
        } catch (URISyntaxException invalid) {
            throw new IllegalArgumentException("url is not a valid URI", invalid);
        }
        if (uri.getScheme() == null || !"https".equals(uri.getScheme().toLowerCase(Locale.ROOT))
                || uri.getHost() == null) {
            throw new IllegalArgumentException("url must be an absolute https URL");
        }
    }

    @Override
    public String toString() {
        return url;
    }
}
