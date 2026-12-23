/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Derives the JDBC URL of the read-only database from the URL of the primary database (ADR-049). It replaces the suffix
 * {@code -rw} of the first label of each host name, so {@code db-rw}, {@code db-rw.ns}, and {@code db-rw.ns.svc} become
 * {@code db-r} (or {@code db-ro}) with the same domain. Port, database, and every parameter stay unchanged. A URL
 * without such a host, for example {@code localhost} in tests, stays unchanged.
 */
final class ReadOnlyUrls {
    private static final Pattern AUTHORITY = Pattern.compile("^(?<scheme>jdbc:[a-z0-9]+://)(?<hosts>[^/?]*)(?<rest>.*)$", Pattern.DOTALL);
    private static final Pattern HOST = Pattern.compile("^([^.:\\[]+)-rw(?=[.:]|$)");

    private ReadOnlyUrls() {
    }

    /**
     * @param url    the JDBC URL of the primary database.
     * @param target the service that the read-only pool uses.
     * @return the URL of the read-only database; the same URL if no host ends with {@code -rw}.
     */
    static String derive(final String url, final ReadOnlyTarget target) {
        Matcher matcher = AUTHORITY.matcher(url);
        if (!matcher.matches()) {
            return url;
        }
        StringBuilder hosts = new StringBuilder();
        for (String host : matcher.group("hosts").split(",", -1)) {
            if (!hosts.isEmpty()) {
                hosts.append(',');
            }
            hosts.append(HOST.matcher(host).replaceFirst("$1" + target.suffix()));
        }
        return matcher.group("scheme") + hosts + matcher.group("rest");
    }
}
