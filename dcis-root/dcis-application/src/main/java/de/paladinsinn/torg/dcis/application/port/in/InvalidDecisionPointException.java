/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * The decision point, its rating, a change of an XP balance, or the text of a history entry violates the DCIS rules
 * (ADR-062).
 *
 * @author klenkes74
 * @since 2.1.1
 */
public class InvalidDecisionPointException extends InvalidDataException {
    private static final long serialVersionUID = 1L;

    /**
     * @param violations the rule violations as codes.
     */
    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    public InvalidDecisionPointException(final List<Violation> violations) {
        super(violations);
    }
}
