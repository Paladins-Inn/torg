/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * The state of a faction that an event of the Torg Codex carries (ADR-003, ADR-043): what an anonymous reader sees there.
 *
 * @param id          the ID of the faction, the same in both systems.
 * @param revision    the revision, which grows with every change.
 * @param deleted     whether the Torg Codex deleted the faction.
 * @param restricted  whether cosm, system name, and description are hidden.
 * @param slug        the slug.
 * @param name        the name.
 * @param cosm        the slug of the cosm, or {@code null} if hidden.
 * @param systemName  the system name, or {@code null} for none or if hidden.
 * @param description the description without the markup of the Torg Codex, or {@code null} for none or if hidden.
 */
public record CodexFaction(UUID id, long revision, boolean deleted, boolean restricted, String slug, String name,
                           String cosm, String systemName, String description) {
    /** Validates the identifiers. */
    public CodexFaction {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(slug, "slug");
    }
}
