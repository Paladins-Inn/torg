/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.model.Tag;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure, deterministic labels of hierarchical tags (ADR-035): the names from the root to the tag, joined by
 * {@value #SEPARATOR}, such as {@code Magic › Fire}. A parent that is unknown ends the path, a cycle is cut at the
 * first repeated tag and paths are limited to {@value #MAX_DEPTH} names, so malformed data never loops.
 */
public final class TagPaths {
    /** Separator between the names of a path. */
    public static final String SEPARATOR = " › ";
    /** Maximum number of names in a path. */
    public static final int MAX_DEPTH = 8;

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private TagPaths() {
    }

    /**
     * Labels of all given tags.
     *
     * @param tags the known tags, typically all tags of the catalog
     * @return the path of every tag, keyed by tag UUID, in the order of {@code tags}
     */
    public static Map<UUID, String> paths(final Collection<Tag> tags) {
        Map<UUID, Tag> byId = new LinkedHashMap<>();
        tags.forEach(tag -> byId.put(tag.id(), tag));
        Map<UUID, String> paths = new LinkedHashMap<>();
        byId.keySet().forEach(id -> paths.put(id, path(byId, id)));
        return paths;
    }

    private static String path(final Map<UUID, Tag> byId, final UUID id) {
        Deque<String> names = new ArrayDeque<>();
        Set<UUID> seen = new HashSet<>();
        Tag current = byId.get(id);
        while (current != null && names.size() < MAX_DEPTH && seen.add(current.id())) {
            names.addFirst(current.name());
            current = current.parent() == null ? null : byId.get(current.parent());
        }
        return String.join(SEPARATOR, names);
    }
}
