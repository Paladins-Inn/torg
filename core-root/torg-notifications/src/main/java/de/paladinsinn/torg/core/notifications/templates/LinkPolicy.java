/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Allows links only with {@code https} to the configured hosts, and {@code mailto} (ADR-055). Without configured hosts
 * every {@code https} host is allowed.
 */
public final class LinkPolicy {
    private final Set<String> hosts;

    /** @param hosts the allowed hosts; empty allows every {@code https} host */
    // Explicit constructor: the hosts are normalised to lower case and copied, which Lombok cannot express.
    public LinkPolicy(Set<String> hosts) {
        this.hosts = hosts.stream().map(host -> host.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
    }

    /** @return whether a link to the URL is allowed */
    public boolean allows(String url) {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException invalid) {
            return false;
        }
        var scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("mailto".equals(scheme)) {
            return true;
        }
        return "https".equals(scheme) && uri.getHost() != null
                && (hosts.isEmpty() || hosts.contains(uri.getHost().toLowerCase(Locale.ROOT)));
    }
}
