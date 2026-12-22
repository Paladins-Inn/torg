/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.Objects;
import java.util.UUID;

/**
 * A user profile as other data objects name it, for example the commander of a briefing: its id, which decides
 * ownership, and its name, which is shown (ADR-056).
 *
 * @param id   the id of the user profile.
 * @param name the name of the user profile; {@code null} if it is unknown.
 */
public record ProfileName(UUID id, String name) {
    /**
     * Validates the reference.
     *
     * @param id   the id of the user profile.
     * @param name the name of the user profile.
     */
    public ProfileName {
        Objects.requireNonNull(id, "id");
    }
}
