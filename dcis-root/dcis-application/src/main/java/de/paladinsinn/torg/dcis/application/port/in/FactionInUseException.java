/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The faction can not be deleted while active operatives belong to it (ADR-043).
 */
public class FactionInUseException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The slug of the faction. */
    private final String slug;
    /** The number of active operatives of the faction. */
    private final long operatives;

    /**
     * @param slug       the slug of the faction.
     * @param operatives the number of active operatives of the faction.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public FactionInUseException(final String slug, final long operatives) {
        super("The faction has active operatives. faction=" + slug + ", operatives=" + operatives);
        this.slug = slug;
        this.operatives = operatives;
    }

    /**
     * @return the slug of the faction.
     */
    public String getSlug() {
        return slug;
    }

    /**
     * @return the number of active operatives of the faction.
     */
    public long getOperatives() {
        return operatives;
    }
}
