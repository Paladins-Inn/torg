/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.Objects;
import java.util.UUID;

/**
 * The present state of a catalog entry is sent again (ADR-003): the payload of the domain event {@value #TYPE}. The entry
 * did not change.
 *
 * @param area  the category of the entry.
 * @param entry the id of the entry.
 */
public record CatalogEntryRepeated(String area, UUID entry) {
    /** The type of the domain event. */
    public static final String TYPE = "catalog-entry.repeated";

    /**
     * Validates the event.
     */
    public CatalogEntryRepeated {
        Objects.requireNonNull(area, "area");
        Objects.requireNonNull(entry, "entry");
    }
}
