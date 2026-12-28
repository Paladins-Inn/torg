/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the operatives behind the addresses of links (ADR-065). An address counts whatever its scheme and its host are
 * written like, if its path leads to the page of an operative after a browser and the DCIS have read it: escape
 * sequences are decoded, and dot segments are resolved.
 */
public final class OperativeLinks {
    private static final String OPERATIVE = "operative";

    private OperativeLinks() {
    }

    /**
     * @param addresses the addresses of links, as the attribute {@code href} means them.
     * @return the operatives that they lead to.
     */
    public static Set<SourceRef> in(final Collection<String> addresses) {
        Set<SourceRef> found = new LinkedHashSet<>();
        addresses.forEach(address -> operative(address).ifPresent(found::add));
        return found;
    }

    private static Optional<SourceRef> operative(final String address) {
        Iterator<String> segments = segments(address).iterator();
        while (segments.hasNext()) {
            if (segments.next().equalsIgnoreCase(OPERATIVE) && segments.hasNext()) {
                return id(segments.next()).map(id -> new SourceRef(SourceKind.OPERATIVE, id));
            }
        }
        return Optional.empty();
    }

    /** The segments of the path as a browser sends them: it ignores line breaks and reads a backslash as a slash. */
    private static Deque<String> segments(final String address) {
        String path = address.replaceAll("[\\t\\r\\n]", "").replaceFirst("[?#].*", "").replace('\\', '/');
        Deque<String> segments = new ArrayDeque<>();
        for (String raw : path.split("/")) {
            String segment = decoded(raw);
            if (segment.equals("..")) {
                segments.pollLast();
            } else if (!segment.isEmpty() && !segment.equals(".")) {
                segments.addLast(segment);
            }
        }
        return segments;
    }

    private static String decoded(final String segment) {
        try {
            return URLDecoder.decode(segment, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformed) {
            return segment;
        }
    }

    /** The DCIS reads the id the same way, so every spelling that it accepts counts. */
    private static Optional<UUID> id(final String segment) {
        try {
            return Optional.of(UUID.fromString(segment.strip()));
        } catch (IllegalArgumentException noId) {
            return Optional.empty();
        }
    }
}
