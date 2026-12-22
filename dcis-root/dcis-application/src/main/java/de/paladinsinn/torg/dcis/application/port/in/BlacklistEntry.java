/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Objects;
import java.util.UUID;

/**
 * A profile on the blacklist of a user profile, or a candidate for it (ADR-056). The name is set only if the reader may
 * see the blocked profile; otherwise only the id is known, so the blacklist never reveals a profile the reader may not
 * see.
 *
 * @param id   the id of the blocked profile.
 * @param name the name of the blocked profile; {@code null} if the reader may not see the profile.
 */
public record BlacklistEntry(UUID id, String name) {
    /**
     * Validates the entry.
     *
     * @param id   the id of the blocked profile.
     * @param name the name of the blocked profile, may be {@code null}.
     */
    public BlacklistEntry {
        Objects.requireNonNull(id, "id");
    }
}
