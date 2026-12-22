/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * A faction already has the slug; a slug is never reused, not even the one of a deleted faction (ADR-043).
 */
public class FactionSlugTakenException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The taken slug. */
    private final String slug;

    /**
     * @param slug the taken slug.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public FactionSlugTakenException(final String slug) {
        super("The slug of the faction is taken. slug=" + slug);
        this.slug = slug;
    }

    /**
     * @return the taken slug.
     */
    public String getSlug() {
        return slug;
    }
}
