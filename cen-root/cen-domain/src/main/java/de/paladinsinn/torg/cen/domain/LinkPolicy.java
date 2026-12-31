/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

/**
 * The links of the articles to the DCIS and to the Torg Codex (ADR-065). CEN never calls either system: a DCIS link is
 * built from a received source object, and a Torg Codex link is accepted if it lies below the configured base URL.
 */
public final class LinkPolicy {
    private static final int HTTPS_PORT = 443;
    private static final int HTTP_PORT = 80;

    private final URI dcisBase;
    private final URI codexBase;

    /**
     * @param dcisBase  the public base URL of the DCIS, for example {@code https://dcis.example.org}.
     * @param codexBase the public base URL of the Torg Codex, for example {@code https://codex.example.org}.
     * @throws IllegalArgumentException if a base URL is no absolute http or https URL.
     */
    public LinkPolicy(final String dcisBase, final String codexBase) {
        this.dcisBase = base(dcisBase);
        this.codexBase = base(codexBase);
    }

    private static URI base(final String value) {
        URI uri = parse(value);
        if (uri == null || !isHttp(uri) || uri.getHost() == null) {
            throw new IllegalArgumentException("A base URL must be an absolute http or https URL: " + value);
        }
        return uri;
    }

    /**
     * @param source a source object.
     * @return the URL of its page in the DCIS.
     */
    public String dcisUrl(final SourceRef source) {
        String path = switch (source.kind()) {
            case NOTE_TO_OPERATIVES -> "/notes-to-operatives/";
            case MISSION -> "/missions/";
            case DECISION_POINT -> "/history/";
            case REPORT -> "/reports/";
            case BRIEFING -> "/briefings/";
            case OPERATIVE -> "/operative/";
            case DEBRIEF -> "/debriefs/";
        };
        return trimmed(dcisBase.toString()) + path + source.id();
    }

    /**
     * Checks a pasted Torg Codex link: it MUST have the scheme, the host, and the port of the base URL, no user
     * information, and a path below the path of the base URL.
     *
     * @param url the pasted URL; may be {@code null}.
     * @return {@code true} if the link points into the Torg Codex.
     */
    public boolean isCodexLink(final String url) {
        URI uri = parse(url);
        if (uri == null || !isHttp(uri) || uri.getHost() == null || uri.getRawUserInfo() != null) {
            return false;
        }
        String basePath = trimmed(Objects.toString(codexBase.getRawPath(), ""));
        String path = Objects.toString(uri.getRawPath(), "");
        return uri.getScheme().equalsIgnoreCase(codexBase.getScheme())
                && uri.getHost().equalsIgnoreCase(codexBase.getHost())
                && port(uri) == port(codexBase)
                && (path.equals(basePath) || path.startsWith(basePath + "/"));
    }

    private static URI parse(final String value) {
        if (value == null) {
            return null;
        }
        try {
            return new URI(value.strip());
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static boolean isHttp(final URI uri) {
        String scheme = Objects.toString(uri.getScheme(), "").toLowerCase(Locale.ROOT);
        return scheme.equals("http") || scheme.equals("https");
    }

    private static int port(final URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return uri.getScheme().equalsIgnoreCase("https") ? HTTPS_PORT : HTTP_PORT;
    }

    private static String trimmed(final String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
