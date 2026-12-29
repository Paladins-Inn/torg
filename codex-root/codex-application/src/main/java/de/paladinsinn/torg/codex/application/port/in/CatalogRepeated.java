/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.Objects;
import java.util.UUID;

/**
 * All factions and cosms are sent again (ADR-003): the payload of the domain event {@value #TYPE}, once for each call.
 *
 * @param entries the number of entries.
 * @param caller  the user profile of the caller.
 */
public record CatalogRepeated(int entries, UUID caller) {
    /** The type of the domain event. */
    public static final String TYPE = "catalog.repeated";

    /**
     * Validates the event.
     */
    public CatalogRepeated {
        Objects.requireNonNull(caller, "caller");
    }
}
