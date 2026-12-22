/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * The user profile, the requested roles, or the text of the history entry violate the DCIS rules.
 *
 * @author klenkes74
 * @since 2.0.1
 */
public class InvalidUserProfileException extends InvalidDataException {
    private static final long serialVersionUID = 1L;

    /**
     * @param violations the rule violations as codes.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public InvalidUserProfileException(final List<Violation> violations) {
        super(violations);
    }
}
