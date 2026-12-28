/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import java.util.UUID;

/**
 * There is no evidence of a consent with this id (ADR-041), for example after the end of its retention.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public class NewsConsentEvidenceNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id of the evidence.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public NewsConsentEvidenceNotFoundException(final UUID id) {
        super("No evidence of a consent. id=" + id);
    }
}
