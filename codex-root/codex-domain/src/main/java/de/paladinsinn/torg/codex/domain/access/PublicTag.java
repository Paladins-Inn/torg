/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Tag;

import java.util.Objects;
import java.util.UUID;

/**
 * The part of a tag that may leave the Torg Codex (ADR-003, ADR-035): its identifiers, its name, and its parent. Tags are
 * public reference data; the assignments of a tag to entries are not part of it.
 *
 * @param id     the stable id
 * @param slug   the base of the reader slug
 * @param name   the name
 * @param parent the id of the parent tag, or {@code null} for a root tag
 */
public record PublicTag(UUID id, String slug, String name, UUID parent) implements PublicEntry {

    /**
     * Reduces a tag to its public part.
     *
     * @param tag the complete tag
     * @return the public part
     */
    public static PublicTag of(final Tag tag) {
        Objects.requireNonNull(tag, "tag");
        return new PublicTag(tag.id(), tag.slug(), tag.name(), tag.parent());
    }
}
