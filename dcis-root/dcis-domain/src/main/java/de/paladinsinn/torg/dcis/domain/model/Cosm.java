/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * A cosm of the Possibility Wars, taken over from the Torg Codex (ADR-043). Operatives and factions name it by its slug.
 *
 * @param id            the ID of the cosm in the Torg Codex.
 * @param slug          the slug; never changed.
 * @param name          the name.
 * @param deleted       the time of the deletion, or {@code null}; a deleted cosm stays readable and cannot be chosen.
 * @param codexRevision the revision of the last event of the Torg Codex, or {@code null} if there was none.
 */
public record Cosm(UUID id, String slug, String name, OffsetDateTime deleted, Long codexRevision) {
    /** The slug of the cosm that stands for an unknown one. */
    public static final String UNKNOWN = "unknown";

    /** Validates the identifiers. */
    public Cosm {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(slug, "slug");
        Objects.requireNonNull(name, "name");
    }

    /**
     * @return {@code true} if the cosm has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }
}
