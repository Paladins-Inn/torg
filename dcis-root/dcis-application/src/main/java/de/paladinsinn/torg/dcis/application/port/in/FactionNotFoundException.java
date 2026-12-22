/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * The faction does not exist or has been deleted; the same for unknown and deleted factions (ADR-043).
 */
public class FactionNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The id or the slug the request named. */
    private final String reference;

    /**
     * @param id the id of the faction.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public FactionNotFoundException(final UUID id) {
        this(String.valueOf(id));
    }

    /**
     * @param slug the slug of the faction.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public FactionNotFoundException(final String slug) {
        super("Faction not found. faction=" + slug);
        this.reference = slug;
    }

    /**
     * @return the id or the slug the request named.
     */
    public String getReference() {
        return reference;
    }
}
