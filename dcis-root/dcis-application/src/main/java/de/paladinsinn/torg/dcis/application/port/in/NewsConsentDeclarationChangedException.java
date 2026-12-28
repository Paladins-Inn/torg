/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import lombok.Getter;

import java.util.UUID;

/**
 * The user confirmed another version of the declaration than the present one, so there is no consent (ADR-041): the
 * user has to read the present text.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Getter
public class NewsConsentDeclarationChangedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The present version of the declaration. */
    private final String presentVersion;

    /**
     * @param operative      the id of the operative.
     * @param presentVersion the present version of the declaration.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public NewsConsentDeclarationChangedException(final UUID operative, final String presentVersion) {
        super("The declaration has changed. operative=" + operative + ", presentVersion=" + presentVersion);
        this.presentVersion = presentVersion;
    }
}
