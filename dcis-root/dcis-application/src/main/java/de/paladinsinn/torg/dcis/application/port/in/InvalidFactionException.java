/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.List;

/**
 * The faction or the text of its history entry violates the DCIS rules.
 */
public class InvalidFactionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** The rule violations as English messages. */
    private final List<String> violations;
    /** The rule violations as translatable codes. */
    private final transient List<Violation> violationCodes;

    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    private InvalidFactionException(final List<Violation> codes) {
        this(codes.stream().map(Violation::message).toList(), codes);
    }

    // Explicit constructor: it computes the message and passes it to super(...), which Lombok cannot express.
    private InvalidFactionException(final List<String> violations, final List<Violation> codes) {
        super("Data is invalid. errors=" + violations);
        this.violations = List.copyOf(violations);
        this.violationCodes = List.copyOf(codes);
    }

    /**
     * @param violations the rule violations as codes.
     * @return the exception carrying the codes and their English messages.
     */
    public static InvalidFactionException of(final List<Violation> violations) {
        return new InvalidFactionException(violations);
    }

    /**
     * @return the rule violations as translatable codes.
     */
    public List<Violation> violationCodes() {
        return violationCodes;
    }

    /**
     * @return the rule violations as English messages.
     */
    public List<String> getViolations() {
        return violations;
    }
}
