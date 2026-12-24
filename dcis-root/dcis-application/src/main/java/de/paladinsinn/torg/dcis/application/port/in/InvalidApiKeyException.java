/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * The description or the expiry of a new API key violates the rules (ADR-061).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public class InvalidApiKeyException extends InvalidDataException {
    private static final long serialVersionUID = 1L;

    /**
     * @param violations the rule violations as codes.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public InvalidApiKeyException(final List<Violation> violations) {
        super(violations);
    }
}
